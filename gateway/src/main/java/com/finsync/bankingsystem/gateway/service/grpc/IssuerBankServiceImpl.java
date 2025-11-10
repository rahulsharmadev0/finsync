package com.finsync.bankingsystem.gateway.service.grpc;

import com.finsync.bankingsystem.gateway.domain.model.*;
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
 * Gateway acts as gRPC server to receive transaction requests from Card Network.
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
    private final CardRepository cardRepository;
    private final TransactionRepository transactionRepository;
    private final CustomerRepository customerRepository;

    /**
     * Process withdrawal request from Card Network.
     * Card Network routes this request to the issuer bank (this gateway).
     */
    @Override
    @Transactional
    public void processWithdrawal(IssuerWithdrawalRequest request,
                                   StreamObserver<IssuerTransactionResponse> responseObserver) {
        
        log.info("Issuer Bank: Withdrawal request from Card Network - TxnId: {}, Account: {}, Amount: {}", 
            request.getTransactionId(), maskAccountNumber(request.getAccountNumber()), request.getAmount());

        try {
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
                    request.getAmount()
                );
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
                    request.getAmount()
                );
                responseObserver.onNext(response);
                responseObserver.onCompleted();
                return;
            }

            // Atomically decrement balance
            boolean updated = accountJdbcRepository.decrementBalanceIfSufficient(
                account.getAccountId(), BigDecimal.valueOf(request.getAmount())
            );

            if (!updated) {
                IssuerTransactionResponse response = buildErrorResponse(
                    request.getTransactionId(),
                    request.getRequestId(),
                    "INSUFFICIENT_FUNDS",
                    "Insufficient balance",
                    request.getAmount()
                );
                responseObserver.onNext(response);
                responseObserver.onCompleted();
                return;
            }

            // Get balance after transaction
            BigDecimal balanceAfter = accountJdbcRepository.getBalance(account.getAccountId());
            BigDecimal balanceBefore = balanceAfter.add(BigDecimal.valueOf(request.getAmount()));

            // Create transaction record
            Transaction transaction = Transaction.builder()
                .transactionId(request.getTransactionId()) // Use transaction ID from Card Network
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
                    .setAccountHolderName(customer != null ? 
                        customer.getFirstName() + " " + customer.getLastName() : "")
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

        } catch (Exception e) {
            log.error("Issuer Bank: Withdrawal failed - TxnId: {}", request.getTransactionId(), e);
            
            IssuerTransactionResponse response = buildErrorResponse(
                request.getTransactionId(),
                request.getRequestId(),
                "PROCESSING_ERROR",
                "Transaction processing failed: " + e.getMessage(),
                request.getAmount()
            );
            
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
            request.getTransactionId(), maskAccountNumber(request.getAccountNumber()), request.getAmount());

        try {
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
                    request.getAmount()
                );
                responseObserver.onNext(response);
                responseObserver.onCompleted();
                return;
            }

            // Atomically increment balance
            accountJdbcRepository.incrementBalance(
                account.getAccountId(), BigDecimal.valueOf(request.getAmount())
            );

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
                    .setAccountHolderName(customer != null ? 
                        customer.getFirstName() + " " + customer.getLastName() : "")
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

        } catch (Exception e) {
            log.error("Issuer Bank: Deposit failed - TxnId: {}", request.getTransactionId(), e);
            
            IssuerTransactionResponse response = buildErrorResponse(
                request.getTransactionId(),
                request.getRequestId(),
                "PROCESSING_ERROR",
                "Transaction processing failed: " + e.getMessage(),
                request.getAmount()
            );
            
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
            Account recipientAccount = accountRepository.findByAccountNumber(request.getRecipientAccountNumber())
                .orElseThrow(() -> new RuntimeException("Recipient account not found"));

            // Validate account status
            if (recipientAccount.getAccountStatus() != Account.AccountStatus.ACTIVE) {
                IssuerTransactionResponse response = buildErrorResponse(
                    request.getTransactionId(),
                    request.getRequestId(),
                    "ACCOUNT_INACTIVE",
                    "Recipient account is not active",
                    request.getAmount()
                );
                responseObserver.onNext(response);
                responseObserver.onCompleted();
                return;
            }

            // Atomically increment recipient balance
            accountJdbcRepository.incrementBalance(
                recipientAccount.getAccountId(), BigDecimal.valueOf(request.getAmount())
            );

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
                    .setAccountHolderName(customer != null ? 
                        customer.getFirstName() + " " + customer.getLastName() : "")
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

        } catch (Exception e) {
            log.error("Issuer Bank: Fund transfer failed - TxnId: {}", request.getTransactionId(), e);
            
            IssuerTransactionResponse response = buildErrorResponse(
                request.getTransactionId(),
                request.getRequestId(),
                "PROCESSING_ERROR",
                "Transfer processing failed: " + e.getMessage(),
                request.getAmount()
            );
            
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
            Optional<Account> accountOpt = accountRepository.findByAccountNumber(request.getAccountNumber());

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
                .setAccountHolderName(customer != null ? 
                    customer.getFirstName() + " " + customer.getLastName() : "")
                .setAccountType(account.getAccountType().name())
                .setResponseCode(isActive ? "SUCCESS" : "ACCOUNT_INACTIVE")
                .setResponseMessage(isActive ? "Account verified" : "Account exists but not active")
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

    // Helper methods

    private IssuerTransactionResponse buildErrorResponse(String transactionId, String requestId,
                                                         String responseCode, String message,
                                                         double amount) {
        return IssuerTransactionResponse.newBuilder()
            .setSuccess(false)
            .setTransactionId(transactionId)
            .setRequestId(requestId)
            .setResponseCode(responseCode)
            .setResponseMessage(message)
            .setAmount(amount)
            .setBalanceAfter(0.0)
            .setTimestamp(Instant.now().toEpochMilli())
            .build();
    }

    private String maskAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.length() < 4) {
            return "****";
        }
        return "****" + accountNumber.substring(accountNumber.length() - 4);
    }
}
