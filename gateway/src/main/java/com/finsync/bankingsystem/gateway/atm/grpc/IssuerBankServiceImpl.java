package com.finsync.bankingsystem.gateway.atm.grpc;

import com.finsync.bankingsystem.gateway.domain.entity.*;
import com.finsync.bankingsystem.gateway.domain.repository.*;
import com.finsync.bankingsystem.gateway.grpc.*;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * gRPC Service Implementation for Issuer Bank operations.
 * Gateway acts as gRPC server to receive transaction requests from Card
 * Network.
 * 
 * This service handles:
 * - Withdrawal requests routed from Card Network
 * - Deposit requests routed from Card Network
 * - Fund transfer requests routed from Card Network
 * - Account verification
 * - Balance inquiry
 */
@Slf4j
@GrpcService
@RequiredArgsConstructor
public class IssuerBankServiceImpl extends IssuerBankServiceGrpc.IssuerBankServiceImplBase {

        private final AccountRepository accountRepository;
        private final AccountJdbcRepository accountJdbcRepository;
        private final TransactionRepository transactionRepository;
        private final CustomerRepository customerRepository;
        private final CardRepository cardRepository;
        private final com.finsync.bankingsystem.gateway.integration.mail.MailClient mailClient;
        private final com.finsync.bankingsystem.gateway.integration.pdf.PdfClient pdfClient;

        /**
         * Process withdrawal request from Card Network.
         * Card Network routes this request to the issuer bank (this gateway).
         */
        @Override
        @Transactional
        public void processWithdrawal(IssuerWithdrawalRequest request,
                        StreamObserver<IssuerTransactionResponse> responseObserver) {

                log.info("Issuer Bank: Withdrawal request from Card Network - TxnId: {}, Account: {}, Amount: {}",
                                request.getTransactionId(), maskAccountNumber(request.getAccountNumber()),
                                request.getAmount());

                try {
                        // Idempotency check: If transaction already exists, return previous result
                        if (transactionRepository.existsById(request.getTransactionId())) {
                                log.warn("Issuer Bank: Duplicate withdrawal request - TxnId: {}",
                                                request.getTransactionId());
                                Transaction existingTxn = transactionRepository.findById(request.getTransactionId())
                                                .get();

                                IssuerTransactionResponse response = IssuerTransactionResponse.newBuilder()
                                                .setSuccess(existingTxn
                                                                .getTransactionStatus() == Transaction.TransactionStatus.APPROVED)
                                                .setTransactionId(existingTxn.getTransactionId())
                                                .setResponseCode(existingTxn
                                                                .getTransactionStatus() == Transaction.TransactionStatus.APPROVED
                                                                                ? "SUCCESS"
                                                                                : "FAILED")
                                                .setResponseMessage("Transaction already processed")
                                                .setAmount(existingTxn.getAmount().doubleValue())
                                                .setBalanceAfter(existingTxn.getSenderBalanceAfter().doubleValue())
                                                .setTimestamp(existingTxn.getCreatedAt()
                                                                .atZone(java.time.ZoneId.systemDefault()).toInstant()
                                                                .toEpochMilli())
                                                .setRequestId(request.getRequestId())
                                                .build();
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        // Find account by account number
                        Account account = accountRepository.findByAccountNumber(request.getAccountNumber())
                                        .orElseThrow(() -> new RuntimeException("Account not found"));

                        // Validate account status
                        if (account.getAccountStatus() != Account.AccountStatus.ACTIVE) {
                                IssuerTransactionResponse response = buildErrorResponse(
                                                request.getTransactionId(),
                                                request.getRequestId(),
                                                "ACCOUNT_INACTIVE",
                                                "Account is not active",
                                                request.getAmount());
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        // Validate currency
                        if (!account.getCurrency().equals(request.getCurrency())) {
                                IssuerTransactionResponse response = buildErrorResponse(
                                                request.getTransactionId(),
                                                request.getRequestId(),
                                                "CURRENCY_MISMATCH",
                                                "Currency mismatch",
                                                request.getAmount());
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        // Atomically decrement balance
                        boolean updated = accountJdbcRepository.decrementBalanceIfSufficient(
                                        account.getAccountId(), BigDecimal.valueOf(request.getAmount()));

                        if (!updated) {
                                IssuerTransactionResponse response = buildErrorResponse(
                                                request.getTransactionId(),
                                                request.getRequestId(),
                                                "INSUFFICIENT_FUNDS",
                                                "Insufficient balance",
                                                request.getAmount());
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        // Get balance after transaction
                        BigDecimal balanceAfter = accountJdbcRepository.getBalance(account.getAccountId());
                        BigDecimal balanceBefore = balanceAfter.add(BigDecimal.valueOf(request.getAmount()));

                        // Create transaction record
                        Transaction transaction = Transaction.builder()
                                        .transactionId(request.getTransactionId()) // Use transaction ID from Card
                                                                                   // Network
                                        .senderAccountId(account.getAccountId())
                                        .transactionType(Transaction.TransactionType.WITHDRAWAL)
                                        .amount(BigDecimal.valueOf(request.getAmount()))
                                        .currency(request.getCurrency())
                                        .channelType(Transaction.ChannelType.CARD_NETWORK)
                                        .channelId(request.getSenderBankId())
                                        .transactionStatus(Transaction.TransactionStatus.APPROVED)
                                        .senderBalanceBefore(balanceBefore)
                                        .senderBalanceAfter(balanceAfter)
                                        .remarks("Withdrawal via Card Network from ATM " + request.getAtmId())
                                        .createdAt(LocalDateTime.now())
                                        .build();

                        transactionRepository.save(transaction);

                        // Get customer details
                        Customer customer = customerRepository.findById(account.getCustomerId())
                                        .orElse(null);

                        // Build success response
                        IssuerTransactionResponse response = IssuerTransactionResponse.newBuilder()
                                        .setSuccess(true)
                                        .setTransactionId(request.getTransactionId())
                                        .setResponseCode("SUCCESS")
                                        .setResponseMessage("Withdrawal approved")
                                        .setAmount(request.getAmount())
                                        .setBalanceAfter(balanceAfter.doubleValue())
                                        .setTimestamp(Instant.now().toEpochMilli())
                                        .setRequestId(request.getRequestId())
                                        .setDetails(IssuerTransactionDetails.newBuilder()
                                                        .setAccountNumber(account.getAccountNumber())
                                                        .setAccountHolderName(
                                                                        customer != null ? customer.getFirstName() + " "
                                                                                        + customer.getLastName() : "")
                                                        .setBankName("FinSync Bank")
                                                        .setBankId("BANK001")
                                                        .setTransactionType("WITHDRAWAL")
                                                        .setReferenceNumber(request.getTransactionId())
                                                        .build())
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Issuer Bank: Withdrawal approved - TxnId: {}, Balance: {}",
                                        request.getTransactionId(), balanceAfter);

                        // Send Email Alert
                        if (customer != null && customer.getEmail() != null) {
                                mailClient.sendTransactionAlert(
                                                customer.getEmail(),
                                                "WITHDRAWAL",
                                                String.valueOf(request.getAmount()),
                                                String.valueOf(balanceAfter),
                                                account.getAccountNumber().substring(
                                                                Math.max(0, account.getAccountNumber().length() - 4)),
                                                "Withdrawal via Card Network from ATM " + request.getAtmId(),
                                                LocalDateTime.now().toString(),
                                                "DEBIT");
                        }

                } catch (Exception e) {
                        log.error("Issuer Bank: Withdrawal failed - TxnId: {}", request.getTransactionId(), e);

                        IssuerTransactionResponse response = buildErrorResponse(
                                        request.getTransactionId(),
                                        request.getRequestId(),
                                        "PROCESSING_ERROR",
                                        "Transaction processing failed: " + e.getMessage(),
                                        request.getAmount());

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();
                }
        }

        /**
         * Process deposit request from Card Network.
         */
        @Override
        @Transactional
        public void processDeposit(IssuerDepositRequest request,
                        StreamObserver<IssuerTransactionResponse> responseObserver) {

                log.info("Issuer Bank: Deposit request from Card Network - TxnId: {}, Account: {}, Amount: {}",
                                request.getTransactionId(), maskAccountNumber(request.getAccountNumber()),
                                request.getAmount());

                try {
                        // Idempotency check
                        if (transactionRepository.existsById(request.getTransactionId())) {
                                log.warn("Issuer Bank: Duplicate deposit request - TxnId: {}",
                                                request.getTransactionId());
                                Transaction existingTxn = transactionRepository.findById(request.getTransactionId())
                                                .get();

                                IssuerTransactionResponse response = IssuerTransactionResponse.newBuilder()
                                                .setSuccess(existingTxn
                                                                .getTransactionStatus() == Transaction.TransactionStatus.APPROVED)
                                                .setTransactionId(existingTxn.getTransactionId())
                                                .setResponseCode(existingTxn
                                                                .getTransactionStatus() == Transaction.TransactionStatus.APPROVED
                                                                                ? "SUCCESS"
                                                                                : "FAILED")
                                                .setResponseMessage("Transaction already processed")
                                                .setAmount(existingTxn.getAmount().doubleValue())
                                                .setBalanceAfter(existingTxn.getReceiverBalanceAfter().doubleValue())
                                                .setTimestamp(existingTxn.getCreatedAt()
                                                                .atZone(java.time.ZoneId.systemDefault()).toInstant()
                                                                .toEpochMilli())
                                                .setRequestId(request.getRequestId())
                                                .build();
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        // Find account
                        Account account = accountRepository.findByAccountNumber(request.getAccountNumber())
                                        .orElseThrow(() -> new RuntimeException("Account not found"));

                        // Validate account status
                        if (account.getAccountStatus() != Account.AccountStatus.ACTIVE) {
                                IssuerTransactionResponse response = buildErrorResponse(
                                                request.getTransactionId(),
                                                request.getRequestId(),
                                                "ACCOUNT_INACTIVE",
                                                "Account is not active",
                                                request.getAmount());
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        // Atomically increment balance
                        accountJdbcRepository.incrementBalance(
                                        account.getAccountId(), BigDecimal.valueOf(request.getAmount()));

                        // Get balance after transaction
                        BigDecimal balanceAfter = accountJdbcRepository.getBalance(account.getAccountId());
                        BigDecimal balanceBefore = balanceAfter.subtract(BigDecimal.valueOf(request.getAmount()));

                        // Create transaction record
                        Transaction transaction = Transaction.builder()
                                        .transactionId(request.getTransactionId())
                                        .receiverAccountId(account.getAccountId())
                                        .transactionType(Transaction.TransactionType.DEPOSIT)
                                        .amount(BigDecimal.valueOf(request.getAmount()))
                                        .currency(request.getCurrency())
                                        .channelType(Transaction.ChannelType.CARD_NETWORK)
                                        .channelId(request.getSenderBankId())
                                        .transactionStatus(Transaction.TransactionStatus.APPROVED)
                                        .receiverBalanceBefore(balanceBefore)
                                        .receiverBalanceAfter(balanceAfter)
                                        .remarks("Deposit via Card Network at ATM " + request.getAtmId())
                                        .createdAt(LocalDateTime.now())
                                        .build();

                        transactionRepository.save(transaction);

                        // Get customer details
                        Customer customer = customerRepository.findById(account.getCustomerId())
                                        .orElse(null);

                        // Build success response
                        IssuerTransactionResponse response = IssuerTransactionResponse.newBuilder()
                                        .setSuccess(true)
                                        .setTransactionId(request.getTransactionId())
                                        .setResponseCode("SUCCESS")
                                        .setResponseMessage("Deposit accepted")
                                        .setAmount(request.getAmount())
                                        .setBalanceAfter(balanceAfter.doubleValue())
                                        .setTimestamp(Instant.now().toEpochMilli())
                                        .setRequestId(request.getRequestId())
                                        .setDetails(IssuerTransactionDetails.newBuilder()
                                                        .setAccountNumber(account.getAccountNumber())
                                                        .setAccountHolderName(
                                                                        customer != null ? customer.getFirstName() + " "
                                                                                        + customer.getLastName() : "")
                                                        .setBankName("FinSync Bank")
                                                        .setBankId("BANK001")
                                                        .setTransactionType("DEPOSIT")
                                                        .setReferenceNumber(request.getTransactionId())
                                                        .build())
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Issuer Bank: Deposit accepted - TxnId: {}, Balance: {}",
                                        request.getTransactionId(), balanceAfter);

                        // Send Email Alert
                        if (customer != null && customer.getEmail() != null) {
                                mailClient.sendTransactionAlert(
                                                customer.getEmail(),
                                                "DEPOSIT",
                                                String.valueOf(request.getAmount()),
                                                String.valueOf(balanceAfter),
                                                account.getAccountNumber().substring(
                                                                Math.max(0, account.getAccountNumber().length() - 4)),
                                                "Deposit via Card Network at ATM " + request.getAtmId(),
                                                LocalDateTime.now().toString(),
                                                "CREDIT");
                        }

                } catch (Exception e) {
                        log.error("Issuer Bank: Deposit failed - TxnId: {}", request.getTransactionId(), e);

                        IssuerTransactionResponse response = buildErrorResponse(
                                        request.getTransactionId(),
                                        request.getRequestId(),
                                        "PROCESSING_ERROR",
                                        "Transaction processing failed: " + e.getMessage(),
                                        request.getAmount());

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();
                }
        }

        /**
         * Process fund transfer request from Card Network.
         * This handles incoming transfers from other banks.
         */
        @Override
        @Transactional
        public void processFundTransfer(IssuerFundTransferRequest request,
                        StreamObserver<IssuerTransactionResponse> responseObserver) {

                log.info("Issuer Bank: Fund transfer request from Card Network - TxnId: {}, To Account: {}, Amount: {}",
                                request.getTransactionId(), maskAccountNumber(request.getRecipientAccountNumber()),
                                request.getAmount());

                try {
                        // Find recipient account (in this bank)
                        Account recipientAccount = accountRepository
                                        .findByAccountNumber(request.getRecipientAccountNumber())
                                        .orElseThrow(() -> new RuntimeException("Recipient account not found"));

                        // Validate account status
                        if (recipientAccount.getAccountStatus() != Account.AccountStatus.ACTIVE) {
                                IssuerTransactionResponse response = buildErrorResponse(
                                                request.getTransactionId(),
                                                request.getRequestId(),
                                                "ACCOUNT_INACTIVE",
                                                "Recipient account is not active",
                                                request.getAmount());
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        // Atomically increment recipient balance
                        accountJdbcRepository.incrementBalance(
                                        recipientAccount.getAccountId(), BigDecimal.valueOf(request.getAmount()));

                        // Get balance after transaction
                        BigDecimal balanceAfter = accountJdbcRepository.getBalance(recipientAccount.getAccountId());
                        BigDecimal balanceBefore = balanceAfter.subtract(BigDecimal.valueOf(request.getAmount()));

                        // Create transaction record
                        Transaction transaction = Transaction.builder()
                                        .transactionId(request.getTransactionId())
                                        .receiverAccountId(recipientAccount.getAccountId())
                                        .transactionType(Transaction.TransactionType.TRANSFER)
                                        .amount(BigDecimal.valueOf(request.getAmount()))
                                        .currency(request.getCurrency())
                                        .channelType(Transaction.ChannelType.CARD_NETWORK)
                                        .channelId(request.getSenderBankId())
                                        .transactionStatus(Transaction.TransactionStatus.APPROVED)
                                        .receiverBalanceBefore(balanceBefore)
                                        .receiverBalanceAfter(balanceAfter)
                                        .remarks(request.getRemarks() + " | From: " + request.getSenderName() +
                                                        " (" + request.getSenderAccountNumber() + ")")
                                        .createdAt(LocalDateTime.now())
                                        .build();

                        transactionRepository.save(transaction);

                        // Get customer details
                        Customer customer = customerRepository.findById(recipientAccount.getCustomerId())
                                        .orElse(null);

                        // Build success response
                        IssuerTransactionResponse response = IssuerTransactionResponse.newBuilder()
                                        .setSuccess(true)
                                        .setTransactionId(request.getTransactionId())
                                        .setResponseCode("SUCCESS")
                                        .setResponseMessage("Fund transfer successful")
                                        .setAmount(request.getAmount())
                                        .setBalanceAfter(balanceAfter.doubleValue())
                                        .setTimestamp(Instant.now().toEpochMilli())
                                        .setRequestId(request.getRequestId())
                                        .setDetails(IssuerTransactionDetails.newBuilder()
                                                        .setAccountNumber(recipientAccount.getAccountNumber())
                                                        .setAccountHolderName(
                                                                        customer != null ? customer.getFirstName() + " "
                                                                                        + customer.getLastName() : "")
                                                        .setBankName("FinSync Bank")
                                                        .setBankId("BANK001")
                                                        .setTransactionType("FUND_TRANSFER")
                                                        .setReferenceNumber(request.getTransactionId())
                                                        .build())
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Issuer Bank: Fund transfer successful - TxnId: {}, Balance: {}",
                                        request.getTransactionId(), balanceAfter);

                        // Send Email Alert
                        if (customer != null && customer.getEmail() != null) {
                                mailClient.sendTransactionAlert(
                                                customer.getEmail(),
                                                "TRANSFER",
                                                String.valueOf(request.getAmount()),
                                                String.valueOf(balanceAfter),
                                                recipientAccount.getAccountNumber().substring(Math.max(0,
                                                                recipientAccount.getAccountNumber().length() - 4)),
                                                "Fund transfer received | Ref: " + request.getTransactionId(),
                                                LocalDateTime.now().toString(),
                                                "CREDIT");
                        }

                } catch (Exception e) {
                        log.error("Issuer Bank: Fund transfer failed - TxnId: {}", request.getTransactionId(), e);

                        IssuerTransactionResponse response = buildErrorResponse(
                                        request.getTransactionId(),
                                        request.getRequestId(),
                                        "PROCESSING_ERROR",
                                        "Transfer processing failed: " + e.getMessage(),
                                        request.getAmount());

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();
                }
        }

        /**
         * Verify account exists and is active.
         * Used by Card Network before routing transactions.
         */
        @Override
        public void verifyAccount(AccountVerificationRequest request,
                        StreamObserver<AccountVerificationResponse> responseObserver) {

                log.info("Issuer Bank: Account verification request - Account: {}, IFSC: {}",
                                maskAccountNumber(request.getAccountNumber()), request.getIfscCode());

                try {
                        Optional<Account> accountOpt = accountRepository
                                        .findByAccountNumber(request.getAccountNumber());

                        if (accountOpt.isEmpty()) {
                                AccountVerificationResponse response = AccountVerificationResponse.newBuilder()
                                                .setAccountExists(false)
                                                .setIsActive(false)
                                                .setResponseCode("ACCOUNT_NOT_FOUND")
                                                .setResponseMessage("Account not found")
                                                .setRequestId(request.getRequestId())
                                                .build();

                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        Account account = accountOpt.get();
                        Customer customer = customerRepository.findById(account.getCustomerId())
                                        .orElse(null);

                        boolean isActive = account.getAccountStatus() == Account.AccountStatus.ACTIVE;

                        AccountVerificationResponse response = AccountVerificationResponse.newBuilder()
                                        .setAccountExists(true)
                                        .setIsActive(isActive)
                                        .setAccountHolderName(
                                                        customer != null ? customer.getFirstName() + " "
                                                                        + customer.getLastName() : "")
                                        .setAccountType(account.getAccountType().name())
                                        .setResponseCode(isActive ? "SUCCESS" : "ACCOUNT_INACTIVE")
                                        .setResponseMessage(
                                                        isActive ? "Account verified" : "Account exists but not active")
                                        .setRequestId(request.getRequestId())
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Issuer Bank: Account verification complete - Account: {}, Active: {}",
                                        maskAccountNumber(request.getAccountNumber()), isActive);

                } catch (Exception e) {
                        log.error("Issuer Bank: Account verification failed", e);
                        responseObserver.onError(e);
                }
        }

        /**
         * Check account balance.
         * Used for balance inquiry via Card Network.
         */
        @Override
        public void checkBalance(BalanceInquiryRequest request,
                        StreamObserver<BalanceInquiryResponse> responseObserver) {

                log.info("Issuer Bank: Balance inquiry request - Account: {}",
                                maskAccountNumber(request.getAccountNumber()));

                try {
                        Account account = accountRepository.findByAccountNumber(request.getAccountNumber())
                                        .orElseThrow(() -> new RuntimeException("Account not found"));

                        if (account.getAccountStatus() != Account.AccountStatus.ACTIVE) {
                                BalanceInquiryResponse response = BalanceInquiryResponse.newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("ACCOUNT_INACTIVE")
                                                .setResponseMessage("Account is not active")
                                                .setRequestId(request.getRequestId())
                                                .build();

                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        BigDecimal totalBalance = account.getBalance();
                        BigDecimal holdAmount = account.getHoldAmount();
                        BigDecimal availableBalance = totalBalance.subtract(holdAmount);

                        BalanceInquiryResponse response = BalanceInquiryResponse.newBuilder()
                                        .setSuccess(true)
                                        .setAvailableBalance(availableBalance.doubleValue())
                                        .setTotalBalance(totalBalance.doubleValue())
                                        .setHoldAmount(holdAmount.doubleValue())
                                        .setCurrency(account.getCurrency())
                                        .setResponseCode("SUCCESS")
                                        .setResponseMessage("Balance inquiry successful")
                                        .setRequestId(request.getRequestId())
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Issuer Bank: Balance inquiry complete - Account: {}, Available: {}",
                                        maskAccountNumber(request.getAccountNumber()), availableBalance);

                } catch (Exception e) {
                        log.error("Issuer Bank: Balance inquiry failed", e);

                        BalanceInquiryResponse response = BalanceInquiryResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode("ERROR")
                                        .setResponseMessage("Balance inquiry failed: " + e.getMessage())
                                        .setRequestId(request.getRequestId())
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();
                }
        }

        // Add CardRepository field here, assuming it's a class member
        // private final CardRepository cardRepository; // Assuming it's injected

        /**
         * Process initial authentication from Card Network.
         * This handles cross-bank ATM sessions where card is from this bank but ATM is
         * from another bank.
         */
        @Override
        public void processInitAuth(IssuerInitAuthRequest request,
                        StreamObserver<IssuerInitAuthResponse> responseObserver) {

                log.info("Issuer Bank: InitAuth request from Card Network - RequestID: {}, Card: ****, ATM: {}",
                                request.getRequestId(), request.getAtmId());

                try {
                        // 1. Find card by card number
                        Optional<Card> cardOpt = cardRepository.findByCardNumber(request.getCardNumber());

                        if (cardOpt.isEmpty()) {
                                IssuerInitAuthResponse response = IssuerInitAuthResponse.newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("CARD_NOT_FOUND")
                                                .setResponseMessage("Card not found")
                                                .setRequestId(request.getRequestId())
                                                .build();
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                log.warn("Issuer Bank: InitAuth failed - Card not found");
                                return;
                        }

                        Card card = cardOpt.get();

                        // 2. Validate card status
                        if (card.getCardStatus() != Card.CardStatus.ACTIVE) {
                                IssuerInitAuthResponse response = IssuerInitAuthResponse.newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("CARD_" + card.getCardStatus().name())
                                                .setResponseMessage(
                                                                "Card is " + card.getCardStatus().name().toLowerCase())
                                                .setRequestId(request.getRequestId())
                                                .build();
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                log.warn("Issuer Bank: InitAuth failed - Card status: {}", card.getCardStatus());
                                return;
                        }

                        // 3. Validate card expiry (convert LocalDate to MM/yyyy format)
                        String cardExpiryDate = String.format("%02d/%04d",
                                        card.getExpiryAt().getMonthValue(),
                                        card.getExpiryAt().getYear());
                        if (!cardExpiryDate.equals(request.getExpiryDate())) {
                                IssuerInitAuthResponse response = IssuerInitAuthResponse.newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("INVALID_EXPIRY")
                                                .setResponseMessage("Card expiry date mismatch")
                                                .setRequestId(request.getRequestId())
                                                .build();
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                log.warn("Issuer Bank: InitAuth failed - Expiry date mismatch");
                                return;
                        }

                        // 4. Validate CVV hash
                        if (!card.getCvvHash().equals(request.getCvvHash())) {
                                IssuerInitAuthResponse response = IssuerInitAuthResponse.newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("INVALID_CVV")
                                                .setResponseMessage("Invalid CVV")
                                                .setRequestId(request.getRequestId())
                                                .build();
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                log.warn("Issuer Bank: InitAuth failed - Invalid CVV");
                                return;
                        }

                        // 5. Get associated account (using accountId from Card)
                        Optional<Account> accountOpt = accountRepository.findById(card.getAccountId());

                        if (accountOpt.isEmpty()) {
                                IssuerInitAuthResponse response = IssuerInitAuthResponse.newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("ACCOUNT_NOT_FOUND")
                                                .setResponseMessage("Associated account not found")
                                                .setRequestId(request.getRequestId())
                                                .build();
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                log.error("Issuer Bank: InitAuth failed - Account not found for card");
                                return;
                        }

                        Account account = accountOpt.get();

                        // 6. Validate account status
                        if (account.getAccountStatus() != Account.AccountStatus.ACTIVE) {
                                IssuerInitAuthResponse response = IssuerInitAuthResponse.newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("ACCOUNT_INACTIVE")
                                                .setResponseMessage("Account is not active")
                                                .setRequestId(request.getRequestId())
                                                .build();
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                log.warn("Issuer Bank: InitAuth failed - Account inactive");
                                return;
                        }

                        // 7. Get customer details
                        Customer customer = customerRepository.findById(account.getCustomerId())
                                        .orElse(null);

                        // 8. Build success response with card and account details
                        String cardHolderName = customer != null
                                        ? customer.getFirstName() + " " + customer.getLastName()
                                        : "";

                        String maskedCardNumber = "****" + card.getCardNumber().substring(
                                        Math.max(0, card.getCardNumber().length() - 4));

                        IssuerInitAuthResponse response = IssuerInitAuthResponse.newBuilder()
                                        .setSuccess(true)
                                        .setResponseCode("SUCCESS")
                                        .setResponseMessage("Authentication successful")
                                        .setCardHolderName(cardHolderName)
                                        .setAccountType(account.getAccountType().name())
                                        .setAccountNumber(account.getAccountNumber())
                                        .setCardType(card.getCardType().name())
                                        .setCardStatus(card.getCardStatus().name())
                                        .setMaskedCardNumber(maskedCardNumber)
                                        .setExpiryDate(cardExpiryDate) // Use formatted expiry date
                                        .setBankId("BANK001") // TODO: Get from configuration
                                        .setBankName("FinSync Bank") // TODO: Get from configuration
                                        .setRequestId(request.getRequestId())
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Issuer Bank: InitAuth successful - RequestID: {}, Account: ****{}",
                                        request.getRequestId(),
                                        account.getAccountNumber().substring(
                                                        Math.max(0, account.getAccountNumber().length() - 4)));

                } catch (Exception e) {
                        log.error("Issuer Bank: InitAuth failed - RequestID: {}", request.getRequestId(), e);

                        IssuerInitAuthResponse response = IssuerInitAuthResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode("PROCESSING_ERROR")
                                        .setResponseMessage("Authentication processing failed: " + e.getMessage())
                                        .setRequestId(request.getRequestId())
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();
                }
        }

        // Helper methods

        private IssuerTransactionResponse buildErrorResponse(String transactionId, String requestId,
                        String responseCode, String message,
                        double amount) {
                return IssuerTransactionResponse.newBuilder()
                                .setSuccess(false)
                                .setResponseCode(responseCode)
                                .setResponseMessage(message)
                                .setAmount(amount)
                                .setBalanceAfter(0.0)
                                .setTimestamp(Instant.now().toEpochMilli())
                                .build();
        }

        /**
         * Get mini statement history.
         */
        @Override
        public void getMiniStatement(MiniStatementRequest request,
                        StreamObserver<MiniStatementResponse> responseObserver) {

                log.info("Issuer Bank: Mini Statement request - Card: ****{}",
                                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));

                try {
                        // 1. Find card by card number
                        Optional<Card> cardOpt = cardRepository.findByCardNumber(request.getCardNumber());

                        if (cardOpt.isEmpty()) {
                                MiniStatementResponse response = MiniStatementResponse.newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("CARD_NOT_FOUND")
                                                .setResponseMessage("Card not found")
                                                .setRequestId(request.getRequestId())
                                                .build();
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        Card card = cardOpt.get();

                        // 2. Validate card status
                        if (card.getCardStatus() != Card.CardStatus.ACTIVE) {
                                MiniStatementResponse response = MiniStatementResponse.newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("CARD_" + card.getCardStatus().name())
                                                .setResponseMessage(
                                                                "Card is " + card.getCardStatus().name().toLowerCase())
                                                .setRequestId(request.getRequestId())
                                                .build();
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        // 3. Find associated account
                        Optional<Account> accountOpt = accountRepository.findById(card.getAccountId());
                        if (accountOpt.isEmpty()) {
                                MiniStatementResponse response = MiniStatementResponse.newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("ACCOUNT_NOT_FOUND")
                                                .setResponseMessage("Associated account not found")
                                                .setRequestId(request.getRequestId())
                                                .build();
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        Account account = accountOpt.get();
                        String accountId = account.getAccountId();
                        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);

                        // 4. Fetch recent transactions
                        java.util.List<Transaction> transactions = transactionRepository
                                        .findByAccountIdAndDateRange(accountId, thirtyDaysAgo);

                        // 5. Build response
                        java.util.List<MiniStatementTransaction> protoTransactions = transactions.stream()
                                        .map(txn -> {
                                                boolean isCredit = txn.getReceiverAccountId() != null
                                                                && txn.getReceiverAccountId().equals(accountId);
                                                String type = isCredit ? "CR" : "DR";
                                                double balance = isCredit ? txn.getReceiverBalanceAfter().doubleValue()
                                                                : txn.getSenderBalanceAfter().doubleValue();

                                                // Handle case where balance might be null for old records, though
                                                // schema enforces not null usually
                                                if (txn.getReceiverBalanceAfter() == null && isCredit)
                                                        balance = 0.0;
                                                if (txn.getSenderBalanceAfter() == null && !isCredit)
                                                        balance = 0.0;

                                                return MiniStatementTransaction.newBuilder()
                                                                .setDate(txn.getCreatedAt().toLocalDate().toString())
                                                                .setNarration(txn.getRemarks() != null
                                                                                ? txn.getRemarks()
                                                                                : txn.getTransactionType().name())
                                                                .setReferenceNumber(txn.getTransactionId())
                                                                .setTransactionType(type)
                                                                .setAmount(txn.getAmount().doubleValue())
                                                                .setBalance(balance)
                                                                .build();
                                        })
                                        .collect(java.util.stream.Collectors.toList());

                        MiniStatementResponse response = MiniStatementResponse.newBuilder()
                                        .setSuccess(true)
                                        .setResponseCode("SUCCESS")
                                        .setResponseMessage("Mini statement retrieved")
                                        .setRequestId(request.getRequestId())
                                        .addAllTransactions(protoTransactions)
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Issuer Bank: Mini Statement sent - Count: {}", protoTransactions.size());

                        // Send Mini Statement Email
                        try {
                                log.info("Issuer Bank: Attempting to send mini statement email for Account: {}",
                                                account.getAccountNumber());
                                Customer customer = customerRepository.findById(account.getCustomerId()).orElse(null);

                                if (customer == null) {
                                        log.warn("Issuer Bank: Customer not found for Account: {}",
                                                        account.getAccountNumber());
                                } else if (customer.getEmail() == null) {
                                        log.warn("Issuer Bank: Customer email is null for Customer: {}",
                                                        customer.getCustomerId());
                                } else {
                                        log.info("Issuer Bank: Found customer with email: {}", customer.getEmail());

                                        // Convert to DTOs for PdfClient
                                        java.util.List<com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.TransactionItemDto> dtos = transactions
                                                        .stream()
                                                        .map(txn -> {
                                                                boolean isCredit = txn.getReceiverAccountId() != null
                                                                                && txn.getReceiverAccountId()
                                                                                                .equals(accountId);
                                                                String type = isCredit ? "CR" : "DR";
                                                                java.math.BigDecimal balance;
                                                                if (isCredit) {
                                                                        balance = txn.getReceiverBalanceAfter() != null
                                                                                        ? txn.getReceiverBalanceAfter()
                                                                                        : java.math.BigDecimal.ZERO;
                                                                } else {
                                                                        balance = txn.getSenderBalanceAfter() != null
                                                                                        ? txn.getSenderBalanceAfter()
                                                                                        : java.math.BigDecimal.ZERO;
                                                                }

                                                                return com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.TransactionItemDto
                                                                                .builder()
                                                                                .date(txn.getCreatedAt().toLocalDate()
                                                                                                .toString())
                                                                                .narration(txn.getRemarks() != null
                                                                                                ? txn.getRemarks()
                                                                                                : txn.getTransactionType()
                                                                                                                .name())
                                                                                .referenceNumber(txn.getTransactionId())
                                                                                .transactionType(type)
                                                                                .amount(txn.getAmount())
                                                                                .balance(balance)
                                                                                .build();
                                                        })
                                                        .collect(java.util.stream.Collectors.toList());

                                        log.info("Issuer Bank: Converted {} transactions to DTOs. Calling PdfClient...",
                                                        dtos.size());

                                        byte[] pdf = pdfClient.generateMiniStatementPdf(
                                                        account.getAccountNumber(),
                                                        customer.getFirstName() + " " + customer.getLastName(),
                                                        account.getAccountType().name(),
                                                        "FinSync Branch",
                                                        account.getIfscCode(),
                                                        dtos,
                                                        30);

                                        log.info("Issuer Bank: PDF Generated. Sending email...");

                                        mailClient.sendAccountStatement(
                                                        customer.getEmail(),
                                                        pdf,
                                                        "Last 30 Days");

                                        log.info("Issuer Bank: Email request sent to MailClient.");
                                }
                        } catch (Exception e) {
                                log.error("Issuer Bank: Failed to send mini statement email", e);
                                // Don't fail the gRPC response if email fails
                        }

                } catch (Exception e) {
                        log.error("Issuer Bank: Mini Statement failed", e);

                        MiniStatementResponse response = MiniStatementResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode("PROCESSING_ERROR")
                                        .setResponseMessage("Processing failed: " + e.getMessage())
                                        .setRequestId(request.getRequestId())
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();
                }
        }

        private String maskAccountNumber(String accountNumber) {
                if (accountNumber == null || accountNumber.length() < 4) {
                        return "****";
                }
                return "****" + accountNumber.substring(accountNumber.length() - 4);
        }
}
