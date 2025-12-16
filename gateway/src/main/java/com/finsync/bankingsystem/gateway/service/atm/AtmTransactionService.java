package com.finsync.bankingsystem.gateway.service.atm;

import com.finsync.bankingsystem.cardnetwork.grpc.BalanceInquiryResponse;
import com.finsync.bankingsystem.cardnetwork.grpc.TransactionResponse;
import com.finsync.bankingsystem.cardnetwork.grpc.TransactionStatus;
import com.finsync.bankingsystem.gateway.domain.model.*;
import com.finsync.bankingsystem.gateway.domain.model.IdempotencyRecord.IdempotencyRecordStatus;
import com.finsync.bankingsystem.gateway.domain.model.Transaction.ChannelType;
import com.finsync.bankingsystem.gateway.domain.repository.*;
import com.finsync.bankingsystem.gateway.dto.BalanceResponseDto;
import com.finsync.bankingsystem.gateway.exception.AtmException;
import com.finsync.bankingsystem.gateway.service.CardNetworkClient;
import com.finsync.bankingsystem.gateway.service.CardNetworkClient.CardNetworkException;
import com.finsync.bankingsystem.gateway.service.CardService;
import com.finsync.bankingsystem.gateway.service.HsmService;
import com.finsync.bankingsystem.gateway.service.TransactionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

//! TODO: 
//!  - Refactor code: Integrate with HsmModule and use its methods for PIN validation 
//!  - Better and seprate exception handling mechanism
//!  - logs distract code readability

/**
 * ATM Transaction Service:
 * Responsible for handling all ATM-initiated transactions such as withdrawals,
 * deposits, and fund transfers that originate from our ATM network and deligate
 * requests
 * to the Card Network when necessary.
 * 
 * Not in Scope:
 * - Does not handle inbound requests coming from the Card Network.
 */

@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class AtmTransactionService {

        private final CardNetworkClient cardNetworkClient;
        private final AtmAuthService atmAuthService;
        private final AccountRepository accountRepository;
        private final AccountJdbcRepository accountJdbcRepository;
        private final CardRepository cardRepository;
        private final TransactionRepository transactionRepository;
        private final AtmRepository atmRepository;
        private final CardService cardService;
        private final IdempotencyRedisRepository idempotencyRepository;
        private final IdempotencyJdbcRepository idempotencyJdbcRepository;
        private final ObjectMapper objectMapper;
        private final TransactionService transactionService;
        private final ExternalAuditEventRepository externalAuditEventRepository;

        private final HsmService hsmService; // HSM-based PIN verification
        private final com.finsync.asyncmail.service.EmailService emailService;
        private final CustomerRepository customerRepository;

        /**
         * Process cash withdrawal with idempotency.
         * NEW FLOW: Validates PIN on every transaction.
         */
        @Transactional
        public com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponseDto withdraw(
                        @Valid com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequestDto request,
                        String idempotencyKey) {
                log.info("Withdraw request: sessionToken={}, atmId={}, amount={}, idempotencyKey={}",
                                request.getSessionToken(), request.getAtmId(), request.getAmount(), idempotencyKey);

                // Validate session WITH PIN (NEW: PIN validated on every transaction)
                AtmSession session = atmAuthService.validateSessionWithPin(
                                request.getSessionToken(),
                                request.getAtmId(),
                                request.getEncryptedPin());

                // Validate ATM
                Atm atm = atmRepository.findById(request.getAtmId())
                                .orElseThrow(() -> AtmException.ATM_OUT_OF_CASH.toException());
                atm.markPersisted(); // Mark as persisted to avoid re-insertion

                if (!Boolean.TRUE.equals(atm.getCashWithdrawalEnabled())) {
                        throw AtmException.SERVICE_UNAVAILABLE.toException("Cash withdrawal not enabled on this ATM");
                }

                if (atm.getCurrentCashBalance().compareTo(request.getAmount()) < 0) {
                        throw AtmException.ATM_OUT_OF_CASH
                                        .toException("ATM does not have sufficient cash for this withdrawal");
                }

                // Check idempotency and execute with proper error handling
                return checkIdempotency(
                                request.getAtmId(),
                                idempotencyKey,
                                session.getSessionId(),
                                com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponseDto.class,
                                () -> executeWithdrawal(request, session, atm, idempotencyKey));
        }

        /**
         * Executes the actual withdrawal transaction initiated from our ATM network.
         *
         * 1️⃣ Same-Bank Withdrawal (On-Us)
         * → The cardholder’s account belongs to our bank.
         * → We are the system of record.
         * → Steps:
         * 1. Validate card PIN via HSM or stored HSM-PIN hash.
         * 2. Verify sufficient available balance.
         * 3. Atomically debit the customer’s account.
         * 4. Update ATM cash balance (cash dispensed).
         * 5. Record transaction as ✅ APPROVED with full before/after snapshots.
         * → No Card Network interaction required.
         *
         * 2️⃣ Inter-Bank Withdrawal (Off-Us via Card Network)
         * → The cardholder’s account belongs to another bank.
         * → The withdrawal is initiated at one of our ATMs, but the account resides
         * elsewhere.
         * → We act only as the acquiring bank (facilitator).
         * → Steps:
         * 1. Create 🕓 PENDING audit entry for the withdrawal request.
         * 2. Send withdrawal authorization request to the Card Network (blocking call).
         * 3. Wait for Card Network response:
         * - ✅ SUCCESS → Record audit event as successful and dispense cash.
         * - ❌ FAILURE → Record audit event as failed, no cash dispensed.
         * 4. No debit/credit occurs in our ledger — issuer bank handles account debit.
         * → The Card Network routes the transaction to the card-issuing bank for
         * authorization and final settlement.
         *
         * 3️⃣ Notes:
         * → This method does NOT handle inbound withdrawal authorizations coming
         * *from* the Card Network (i.e. when we are the card-issuing bank).
         * Those are processed separately in the issuer-side handler.
         * → Here, we handle only withdrawals initiated at our ATM terminals.
         */
        private com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponseDto executeWithdrawal(
                        com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequestDto request,
                        AtmSession session, Atm atm, String idempotencyKey) {

                // Check if this is an external card - route to Card Network
                if (Boolean.TRUE.equals(session.getIsExternalCard())) {
                        log.info("External card withdrawal - routing to Card Network: cardNumber=****{}",
                                        session.getCardNumber()
                                                        .substring(Math.max(0, session.getCardNumber().length() - 4)));

                        try {
                                String requestId = UUID.randomUUID().toString();

                                // Call Card Network for withdrawal
                                TransactionResponse networkResponse = cardNetworkClient.processWithdrawal(
                                                session.getCardNumber(),
                                                request.getEncryptedPin(),
                                                request.getAtmId(),
                                                request.getAmount().doubleValue(),
                                                "INR", // Default currency
                                                requestId);

                                if (networkResponse
                                                .getStatus() != com.finsync.bankingsystem.cardnetwork.grpc.TransactionStatus.APPROVED) {
                                        throw AtmException.TRANSACTION_FAILED.toException(
                                                        "Card network declined: "
                                                                        + networkResponse.getResponseMessage());
                                }

                                // Dispense cash (Update ATM balance)
                                atm.setCurrentCashBalance(atm.getCurrentCashBalance().subtract(request.getAmount()));
                                atmRepository.save(atm);

                                return com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponseDto.builder()
                                                .transactionId(networkResponse.getTransactionId())
                                                .status("APPROVED")
                                                .amount(request.getAmount())
                                                .message("Withdrawal successful")
                                                .balanceAfter(BigDecimal
                                                                .valueOf(networkResponse.getBalance().getValue()))
                                                .build();

                        } catch (CardNetworkException e) {
                                log.error("Card Network withdrawal failed: error={}", e.getMessage());
                                throw AtmException.TRANSACTION_FAILED
                                                .toException("Card network error: " + e.getMessage());
                        }
                }

                // Lookup card in our system for local processing
                Optional<Card> cardOpt = cardRepository.findByCardNumber(session.getCardNumber());

                if (cardOpt.isPresent()) {
                        Card card = cardOpt.get();

                        // Validate PIN using HSM with AAD binding
                        // Note: PIN was already validated in atmAuthService.validateSessionWithPin()
                        // during session creation, but we re-validate here for transaction security
                        boolean isPinValid = hsmService.verifyAtmTransactionPin(
                                        request.getEncryptedPin(),
                                        request.getAtmId(),
                                        card.getEncryptedPin(),
                                        card.getCardNumber(),
                                        card.getKeyVersion());

                        if (!isPinValid) {
                                throw AtmException.INVALID_PIN.toException();
                        }

                        // Perform internal debit (this updates account balance and creates transaction)
                        com.finsync.bankingsystem.gateway.dto.transaction.TransactionResponseDto response = transactionService
                                        .createDebitTransaction(
                                                        card.getAccountId(),
                                                        request.getAmount(),
                                                        "INR",
                                                        ChannelType.ATM,
                                                        request.getAtmId(),
                                                        "Withdrawal via internal processing");

                        // Deduct cash from ATM and persist (ATM dispenses cash)
                        atm.setCurrentCashBalance(atm.getCurrentCashBalance().subtract(request.getAmount()));
                        atmRepository.save(atm);

                        // Persist idempotency success using created txn id and DTO response
                        storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(),
                                        response.getTransactionId(), response);

                        // ASYNC MAIL: Send alert
                        sendTransactionEmail(card.getAccountId(), "WITHDRAWAL", request.getAmount(),
                                        response.getSenderBalanceAfter(), "ATM Withdrawal at " + request.getAtmId());

                        return com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponseDto.builder()
                                        .transactionId(response.getTransactionId())
                                        .status(response.getTransactionStatus().name())
                                        .amount(response.getAmount())
                                        .balanceAfter(response.getSenderBalanceAfter())
                                        .message(response.getRemarks())
                                        .build();
                }

                // Card not found locally — route via Card Network (issuer bank)
                log.info("Card not local, routing via Card Network: card=****{}",
                                session.getCardNumber().substring(Math.max(0, session.getCardNumber().length() - 4)));

                // Step 1: Create PENDING audit entry before calling Card Network
                String transactionId = Transaction.generateTransactionId(Transaction.ChannelType.ATM);
                Transaction pendingAudit = Transaction.builderForChannel(ChannelType.ATM)
                                .transactionId(transactionId)
                                .transactionType(Transaction.TransactionType.WITHDRAWAL)
                                .amount(request.getAmount())
                                .currency("INR")
                                .channelId(request.getAtmId())
                                .transactionStatus(Transaction.TransactionStatus.PENDING)
                                .remarks("Inter-bank withdrawal via Card Network - Awaiting authorization")
                                .build();

                transactionRepository.save(pendingAudit);

                log.info("Created PENDING audit entry: txnId={}", transactionId);

                try {
                        // Step 2: Send withdrawal authorization request to Card Network (blocking call)
                        // TODO: Implement Card Network integration
                        TransactionResponse networkResponse = null;

                        log.info("Card Network returned: success={}, message={}",
                                        networkResponse.getStatus() == TransactionStatus.APPROVED,
                                        networkResponse.getResponseMessage());

                        // Step 3: Process Card Network response
                        if (networkResponse.getStatus() != TransactionStatus.APPROVED) {
                                // ❌ FAILURE → Record audit event as failed, NO cash dispensed
                                log.warn("Card Network declined withdrawal: {}", networkResponse.getResponseMessage());

                                pendingAudit.setTransactionStatus(Transaction.TransactionStatus.FAILED);
                                pendingAudit.setRemarks("Withdrawal declined by Card Network - Network Ref: " +
                                                networkResponse.getTransactionId() + " - Reason: "
                                                + networkResponse.getResponseMessage());
                                pendingAudit.setUpdatedAt(LocalDateTime.now());
                                transactionRepository.save(pendingAudit);

                                log.info("Updated audit to FAILED: txnId={}", transactionId);

                                // Build failure response and store idempotency
                                com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponseDto failureResp = com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponseDto
                                                .builder()
                                                .transactionId(transactionId)
                                                .status("FAILED")
                                                .amount(request.getAmount())
                                                .message("Withdrawal declined: " + networkResponse.getResponseMessage())
                                                .build();

                                storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(),
                                                transactionId, failureResp);

                                throw AtmException.TRANSACTION_FAILED.toException(
                                                "Withdrawal declined: " + networkResponse.getResponseMessage());
                        }

                        // ✅ SUCCESS → Record audit event as successful and dispense cash
                        log.info("Card Network approved withdrawal - NetworkRef: {}",
                                        networkResponse.getTransactionId());

                        // Deduct cash from ATM and persist (cash dispensed)
                        atm.setCurrentCashBalance(atm.getCurrentCashBalance().subtract(request.getAmount()));
                        atmRepository.save(atm);

                        // Update audit transaction to APPROVED
                        pendingAudit.setTransactionStatus(Transaction.TransactionStatus.APPROVED);
                        pendingAudit
                                        .setRemarks("ATM Withdrawal via Card Network - Network Ref: "
                                                        + networkResponse.getTransactionId());
                        pendingAudit.setUpdatedAt(LocalDateTime.now());
                        transactionRepository.save(pendingAudit);

                        log.info("Updated audit to APPROVED and dispensed cash: txnId={}", transactionId);

                        // Build response and store idempotency
                        com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponseDto resp = com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponseDto
                                        .builder()
                                        .transactionId(transactionId)
                                        .status("APPROVED")
                                        .amount(request.getAmount())
                                        .message("Withdrawal successful via Card Network")
                                        .build();

                        storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(),
                                        transactionId, resp);

                        return resp;

                } catch (CardNetworkClient.CardNetworkException e) {
                        log.error("Card Network communication failed for withdrawal", e);

                        // Mark pending audit as FAILED due to network error
                        pendingAudit.setTransactionStatus(Transaction.TransactionStatus.FAILED);
                        pendingAudit.setRemarks("Withdrawal failed - Card Network unavailable: " + e.getMessage());
                        pendingAudit.setUpdatedAt(LocalDateTime.now());
                        transactionRepository.save(pendingAudit);

                        log.info("Updated audit to FAILED due to network error: txnId={}", transactionId);

                        throw AtmException.SERVICE_UNAVAILABLE.toException(
                                        "Card Network unavailable. Please try again later.");
                }

        }

        /**
         * Process cash deposit with idempotency.
         * NEW FLOW: Validates PIN on every transaction.
         */
        @Transactional
        public com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponseDto deposit(
                        @Valid com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequestDto request,
                        String idempotencyKey) {
                log.info("Deposit request: sessionToken={}, atmId={}, amount={}, idempotencyKey={}",
                                request.getSessionToken(), request.getAtmId(), request.getAmount(), idempotencyKey);

                // Validate session WITH PIN (NEW: PIN validated on every transaction)
                AtmSession session = atmAuthService.validateSessionWithPin(
                                request.getSessionToken(),
                                request.getAtmId(),
                                request.getEncryptedPin());

                // Validate ATM
                Atm atm = atmRepository.findById(request.getAtmId())
                                .orElseThrow(() -> AtmException.ATM_OUT_OF_CASH.toException());
                atm.markPersisted(); // Mark as persisted to avoid re-insertion

                if (!Boolean.TRUE.equals(atm.getCashDepositEnabled())) {
                        throw AtmException.ATM_OUT_OF_CASH.toException();
                }

                // Check idempotency and execute with proper error handling
                return checkIdempotency(
                                request.getAtmId(),
                                idempotencyKey,
                                session.getSessionId(),
                                com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponseDto.class,
                                () -> executeDeposit(request, session, atm, idempotencyKey));
        }

    // @formatter:off
    /**
     * Executes the actual deposit transaction initiated from our ATM network.
     * 
     * 1️⃣ Same-Bank Deposit (On-Us)
     *     → The depositor’s card and account belong to our bank.
     *     → We are the system of record.
     *     → Directly credit the customer’s account and mark transaction ✅ APPROVED.
     *     → No Card Network interaction required.
     *
     * 2️⃣ Inter-Bank Deposit (Off-Us via Card Network)
     *     → The depositor’s card belongs to another bank.
     *     → The deposit is initiated at one of our ATMs but the destination account
     *       belongs to a different bank.
     *     → We act only as the acquiring bank (facilitator).
     *     → Steps:
     *         1. Create 🕓 PENDING audit entry for the deposit request.
     *         2. Send deposit request to the Card Network (blocking call).
     *         3. Wait for Card Network response:
     *             - ✅ SUCCESS → Record audit event as successful.
     *             - ❌ FAILURE → Record audit event as failed.
     *         4. No debit/credit operations are performed in our ledger.
     *
     * 3️⃣ Notes:
     *     → This method does NOT handle inbound deposit requests coming
     *       *from* the Card Network (those are processed by a separate handler
     *       when we are the card-issuing bank).
     *     → Here, we only handle deposits *initiated at our ATM*.
     *
     * 💡 Summary:
     *     - On-Us deposits → full ledger update (credit immediately).
     *     - Off-Us deposits → Card Network coordination only, no local ledger impact.
     *     - Ensures clear separation between ATM-originated requests and
     *       inbound network-settlement requests.
     */
     // @formatter:on

        private com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponseDto executeDeposit(
                        com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequestDto request,
                        AtmSession session, Atm atm, String idempotencyKey) {

                // Check if this is an external card - route to Card Network
                if (Boolean.TRUE.equals(session.getIsExternalCard())) {
                        log.info("External card deposit - routing to Card Network: cardNumber=****{}",
                                        session.getCardNumber()
                                                        .substring(Math.max(0, session.getCardNumber().length() - 4)));

                        try {
                                String requestId = UUID.randomUUID().toString();

                                TransactionResponse networkResponse = cardNetworkClient.processDeposit(
                                                session.getCardNumber(),
                                                request.getEncryptedPin(),
                                                request.getAtmId(),
                                                request.getAmount().doubleValue(),
                                                "INR", // Default currency
                                                requestId);

                                if (networkResponse
                                                .getStatus() != com.finsync.bankingsystem.cardnetwork.grpc.TransactionStatus.APPROVED) {
                                        throw AtmException.TRANSACTION_FAILED.toException(
                                                        "Card network declined: "
                                                                        + networkResponse.getResponseMessage());
                                }

                                // Accept cash (Update ATM balance)
                                atm.setCurrentCashBalance(atm.getCurrentCashBalance().add(request.getAmount()));
                                atmRepository.save(atm);

                                return com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponseDto.builder()
                                                .transactionId(networkResponse.getTransactionId())
                                                .status("APPROVED")
                                                .amount(request.getAmount())
                                                .message("Deposit successful")
                                                .balanceAfter(BigDecimal
                                                                .valueOf(networkResponse.getBalance().getValue()))
                                                .build();

                        } catch (CardNetworkException e) {
                                log.error("Card Network deposit failed: error={}", e.getMessage());
                                throw AtmException.TRANSACTION_FAILED
                                                .toException("Card network error: " + e.getMessage());
                        }
                }

                // Lookup card in our system. If present, process internally; otherwise route
                // via Card Network.
                Optional<Card> cardOpt = cardRepository.findByCardNumber(session.getCardNumber());

                if (cardOpt.isPresent()) {
                        Card card = cardOpt.get();

                        // Perform internal credit (this updates account balance and creates
                        // transaction)
                        com.finsync.bankingsystem.gateway.dto.transaction.TransactionResponseDto response = transactionService
                                        .createCreditTransaction(
                                                        card.getAccountId(),
                                                        request.getAmount(),
                                                        "INR",
                                                        ChannelType.ATM,
                                                        request.getAtmId(),
                                                        "Deposit via internal processing");

                        // Increment ATM cash balance (ATM accepts cash)
                        atm.setCurrentCashBalance(atm.getCurrentCashBalance().add(request.getAmount()));
                        atmRepository.save(atm);

                        // Persist idempotency success
                        storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(),
                                        response.getTransactionId(), response);

                        // ASYNC MAIL: Send alert
                        sendTransactionEmail(card.getAccountId(), "DEPOSIT", request.getAmount(),
                                        response.getReceiverBalanceAfter(), "ATM Deposit at " + request.getAtmId());

                        return com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponseDto.builder()
                                        .transactionId(response.getTransactionId())
                                        .status(response.getTransactionStatus().name())
                                        .amount(response.getAmount())
                                        .balanceAfter(response.getReceiverBalanceAfter())
                                        .message(response.getRemarks())
                                        .build();
                }

                // Card not found locally — route via Card Network
                log.info("Card not local, routing deposit via Card Network: card=****{}",
                                session.getCardNumber().substring(Math.max(0, session.getCardNumber().length() - 4)));

                // Step 1: Create PENDING audit entry before calling Card Network
                String transactionId = Transaction.generateTransactionId(Transaction.ChannelType.ATM);
                Transaction pendingAudit = Transaction.builderForChannel(ChannelType.ATM)
                                .transactionId(transactionId)
                                .transactionType(Transaction.TransactionType.DEPOSIT)
                                .amount(request.getAmount())
                                .currency("INR")
                                .channelId(request.getAtmId())
                                .transactionStatus(Transaction.TransactionStatus.PENDING)
                                .remarks("Inter-bank deposit via Card Network - Awaiting authorization")
                                .build();
                transactionRepository.save(pendingAudit);

                log.info("Created PENDING audit entry: txnId={}", transactionId);

                try {
                        // Step 2: Send deposit request to Card Network (blocking call)
                        // TODO: Implement Card Network integration
                        TransactionResponse networkResponse = null;

                        log.info("Card Network returned: success={}, message={}",
                                        networkResponse.getStatus() == TransactionStatus.APPROVED,
                                        networkResponse.getResponseMessage());

                        // Step 3: Process Card Network response
                        if (networkResponse.getStatus() != TransactionStatus.APPROVED) {
                                // ❌ FAILURE → Record audit event as failed, NO cash accepted
                                log.warn("Card Network declined deposit: {}", networkResponse.getResponseMessage());

                                pendingAudit.setTransactionStatus(Transaction.TransactionStatus.FAILED);
                                pendingAudit.setRemarks("Deposit declined by Card Network - Network Ref: " +
                                                networkResponse.getTransactionId() + " - Reason: "
                                                + networkResponse.getResponseMessage());
                                pendingAudit.setUpdatedAt(LocalDateTime.now());
                                transactionRepository.save(pendingAudit);

                                log.info("Updated audit to FAILED: txnId={}", transactionId);

                                // Build failure response and store idempotency
                                com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponseDto failureResp = com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponseDto
                                                .builder()
                                                .transactionId(transactionId)
                                                .status("FAILED")
                                                .amount(request.getAmount())
                                                .message("Deposit declined: " + networkResponse.getResponseMessage())
                                                .build();

                                storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(),
                                                transactionId, failureResp);

                                throw AtmException.TRANSACTION_FAILED.toException(
                                                "Deposit declined: " + networkResponse.getResponseMessage());
                        }

                        // ✅ SUCCESS → Record audit event as successful and accept cash
                        log.info("Card Network approved deposit - NetworkRef: {}", networkResponse.getTransactionId());

                        // Increment ATM cash balance (ATM accepts cash)
                        atm.setCurrentCashBalance(atm.getCurrentCashBalance().add(request.getAmount()));
                        atmRepository.save(atm);

                        // Update audit transaction to APPROVED
                        pendingAudit.setTransactionStatus(Transaction.TransactionStatus.APPROVED);
                        pendingAudit
                                        .setRemarks("ATM Deposit via Card Network - Network Ref: "
                                                        + networkResponse.getTransactionId());
                        pendingAudit.setUpdatedAt(LocalDateTime.now());
                        transactionRepository.save(pendingAudit);

                        log.info("Updated audit to APPROVED and accepted cash: txnId={}", transactionId);

                        // Build response and store idempotency
                        com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponseDto resp = com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponseDto
                                        .builder()
                                        .transactionId(transactionId)
                                        .status("APPROVED")
                                        .amount(request.getAmount())
                                        .message("Deposit successful via Card Network")
                                        .build();

                        storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(),
                                        transactionId, resp);

                        return resp;

                } catch (CardNetworkClient.CardNetworkException e) {
                        log.error("Card Network communication failed for deposit", e);

                        // Mark pending audit as FAILED due to network error
                        pendingAudit.setTransactionStatus(Transaction.TransactionStatus.FAILED);
                        pendingAudit.setRemarks("Deposit failed - Card Network unavailable: " + e.getMessage());
                        pendingAudit.setUpdatedAt(LocalDateTime.now());
                        transactionRepository.save(pendingAudit);

                        log.info("Updated audit to FAILED due to network error: txnId={}", transactionId);

                        throw AtmException.SERVICE_UNAVAILABLE
                                        .toException("Card Network unavailable. Please try again later.", e);
                }
        }

        /**
         * Process fund transfer with idempotency.
         * NEW FLOW: Validates PIN on every transaction.
         */
        @Transactional
        public com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponseDto transfer(
                        @Valid com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequestDto request,
                        String idempotencyKey) {
                log.info("Transfer request: sessionToken={}, atmId={}, toAccount={}, amount={}, idempotencyKey={}",
                                request.getSessionToken(), request.getAtmId(), request.getRecipientAccountNumber(),
                                request.getAmount(), idempotencyKey);

                // Validate session WITH PIN (NEW: PIN validated on every transaction)
                AtmSession session = atmAuthService.validateSessionWithPin(
                                request.getSessionToken(),
                                request.getAtmId(),
                                request.getEncryptedPin());

                // Check idempotency and execute with proper error handling
                return checkIdempotency(
                                request.getAtmId(),
                                idempotencyKey,
                                session.getSessionId(),
                                com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponseDto.class,
                                () -> executeTransfer(request, session, idempotencyKey));
        }

    // @formatter:off
    /*
    Executes the actual transfer logic.  
      1. Same-Bank (Internal Transfer)
        → Both accounts are in our system
        → Perform direct debit/credit and record as APPROVED
      
      2. Inter-Bank (External Transfer via Card Network)
            Inter-Bank Transfer where WE are sender:
                1. We create PENDING transaction + hold funds
                2. Call Card Network (blocking)
                3. Card Network:
                   - Debits OUR account (we handle this ourselves - already done via hold)
                   - Calls RECEIVER bank's credit endpoint
                   - Returns success/failure
                4. On success: We settle our hold (convert to actual debit)
                5. On failure: We release our hold

            Inter-Bank Transfer where WE are receiver:
                1. We create PENDING transaction
                2. Call Card Network (blocking)
                3. Card Network:
                   - Calls SENDER bank's debit endpoint
                   - Credits OUR account (we handle this ourselves - do credit now)
                   - Returns success/failure
                4. On success: We credit our account
                5. On failure: Nothing to rollback
      → If WE are neither:
        • Card Network handles actual debit/credit between banks and ExternalAuditEvent only (facilitation record, no ledger impact)
     */
    // @formatter:on
        private com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponseDto executeTransfer(
                        com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequestDto request,
                        AtmSession session, String idempotencyKey) {

                // Lookup sender card and receiver account
                Optional<Card> senderCardOpt = cardRepository.findByCardNumber(session.getCardNumber());
                Optional<Account> receiverAccountOpt = accountRepository
                                .findByAccountNumber(request.getRecipientAccountNumber());

                boolean weAreSender = senderCardOpt.isPresent();
                boolean weAreReceiver = receiverAccountOpt.isPresent();

                if (weAreSender) {
                        Card senderCard = senderCardOpt.get();

                        // Validate PIN using HSM with AAD binding
                        boolean isPinValid = hsmService.verifyAtmTransactionPin(
                                        request.getEncryptedPin(),
                                        request.getAtmId(),
                                        senderCard.getEncryptedPin(),
                                        senderCard.getCardNumber(),
                                        senderCard.getKeyVersion());

                        if (!isPinValid) {
                                throw new RuntimeException("Invalid PIN!");
                        }
                }

                // Check if this is a same-bank transfer (both sender and receiver are in our
                // bank)
                if (weAreSender && weAreReceiver) {
                        Account senderAccount = accountRepository.findById(senderCardOpt.get().getAccountId())
                                        .orElseThrow(() -> new RuntimeException("Sender account not found"));
                        Account receiverAccount = receiverAccountOpt.get();

                        String senderAccountId = senderAccount.getAccountId();
                        String receiverAccountId = receiverAccount.getAccountId();

                        if (senderAccountId.equals(receiverAccountId)) {
                                throw new RuntimeException("Cannot transfer to the same account");
                        }

                        // Same-bank transfer: WE are the system of record
                        log.info("Processing same-bank transfer (internal): from={}, to={}, amount={}",
                                        senderAccount.getAccountNumber(), receiverAccount.getAccountNumber(),
                                        request.getAmount());

                        // OPTIMIZED: Perform atomic transfer and get all balances in ONE database call
                        AccountJdbcRepository.TransferResult transferResult = accountJdbcRepository.atomicTransfer(
                                        senderAccountId, receiverAccountId, request.getAmount());

                        if (!transferResult.isSuccess()) {
                                throw new RuntimeException(String.format(
                                                "Insufficient available balance: required=%s, available=%s",
                                                request.getAmount(),
                                                transferResult.getSenderBalanceBefore()
                                                                .subtract(accountJdbcRepository
                                                                                .getHoldAmount(senderAccountId))));
                        }

                        Transaction transaction = Transaction.builderForChannel(Transaction.ChannelType.ATM)
                                        .channelId(request.getAtmId())
                                        .senderAccountId(senderAccountId)
                                        .receiverAccountId(receiverAccountId)
                                        .transactionType(Transaction.TransactionType.TRANSFER)
                                        .amount(request.getAmount())
                                        .currency(senderAccount.getCurrency())
                                        .transactionStatus(Transaction.TransactionStatus.APPROVED)
                                        .senderBalanceBefore(transferResult.getSenderBalanceBefore())
                                        .senderBalanceAfter(transferResult.getSenderBalanceAfter())
                                        .receiverBalanceBefore(transferResult.getReceiverBalanceBefore())
                                        .receiverBalanceAfter(transferResult.getReceiverBalanceAfter())
                                        .remarks("ATM Transfer - Same Bank")
                                        .build();

                        transactionRepository.save(transaction);

                        // Build response and store idempotency
                        com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponseDto response = com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponseDto
                                        .builder()
                                        .transactionId(transaction.getTransactionId())
                                        .status(Transaction.TransactionStatus.APPROVED)
                                        .amount(request.getAmount())
                                        .recipientAccountNumber(request.getRecipientAccountNumber())
                                        .balanceAfter(transferResult.getSenderBalanceAfter())
                                        .message("Transfer successful (same bank)")
                                        .build();

                        // ASYNC MAIL: Send alert to Sender
                        sendTransactionEmail(senderAccountId, "TRANSFER_SENT", request.getAmount(),
                                        transferResult.getSenderBalanceAfter(),
                                        "Transfer to " + receiverAccount.getAccountNumber());
                        // ASYNC MAIL: Send alert to Receiver
                        sendTransactionEmail(receiverAccountId, "TRANSFER_RECEIVED", request.getAmount(),
                                        transferResult.getReceiverBalanceAfter(),
                                        "Transfer from " + senderAccount.getAccountNumber());

                        storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(),
                                        transaction.getTransactionId(), response);

                        log.info("Same-bank transfer successful: txnId={}, amount={}, from={}, to={}",
                                        transaction.getTransactionId(), request.getAmount(),
                                        senderAccount.getAccountNumber(),
                                        request.getRecipientAccountNumber());

                        return response;
                }

                // Inter-bank transfer: Card Network is the system of record
                // Validate and parse IFSC code
                IfscCode recipientIfsc = request.getRecipientIfsc();

                log.info(
                                "Processing inter-bank transfer via Card Network: card=****{}, toAccount={}, ifsc={} (Bank: {}, Branch: {}), weAreSender={}, weAreReceiver={}",
                                session.getCardNumber().substring(Math.max(0, session.getCardNumber().length() - 4)),
                                request.getRecipientAccountNumber(),
                                recipientIfsc.getCode(),
                                recipientIfsc.getBankCode(),
                                recipientIfsc.getBranchCode(),
                                weAreSender,
                                weAreReceiver);

                // Step 1: Generate transaction ID upfront (Card Network will use OUR ID)
                // This eliminates the need to update primary key after Card Network response
                String transactionId = Transaction.generateTransactionId(Transaction.ChannelType.ATM);

                Transaction pendingTransaction = null;

                if (weAreSender || weAreReceiver) {
                        log.info("We are {} in this transfer - creating PENDING transaction with ID: {}",
                                        weAreSender ? "sender" : "receiver", transactionId);

                        Transaction.TransactionBuilder pendingTxnBuilder = Transaction
                                        .builderForChannel(Transaction.ChannelType.ATM)
                                        .transactionId(transactionId)
                                        .transactionType(Transaction.TransactionType.TRANSFER)
                                        .amount(request.getAmount())
                                        .currency("INR")
                                        .channelId(request.getAtmId())
                                        .transactionStatus(Transaction.TransactionStatus.PENDING)
                                        .remarks(String.format(
                                                        "Inter-bank %s via Card Network - Bank: %s, Branch: %s - Awaiting Card Network settlement",
                                                        weAreSender ? "debit" : "credit", recipientIfsc.getBankCode(),
                                                        recipientIfsc.getBranchCode()));

                        // Set account ID and capture balance BEFORE Card Network call
                        if (weAreSender) {
                                String senderAccountId = senderCardOpt.get().getAccountId();
                                pendingTxnBuilder.senderAccountId(senderAccountId);

                                // OPTIMIZED: Acquire hold and get all balance info in SINGLE DB operation
                                AccountJdbcRepository.HoldAcquisitionResult holdResult = accountJdbcRepository
                                                .acquireHoldAndGetBalance(senderAccountId, request.getAmount());

                                if (!holdResult.isSuccess()) {
                                        log.warn("Failed to acquire hold for sender account: accountId={}, amount={}, "
                                                        +
                                                        "balance={}, holdAmount={}, availableBalance={}",
                                                        senderAccountId, request.getAmount(),
                                                        holdResult.getBalanceBefore(), holdResult.getHoldAmountBefore(),
                                                        holdResult.getAvailableBalanceBefore());
                                        throw new RuntimeException(String.format(
                                                        "Insufficient available balance for transfer: required=%s, available=%s (balance=%s, holds=%s)",
                                                        request.getAmount(), holdResult.getAvailableBalanceBefore(),
                                                        holdResult.getBalanceBefore(),
                                                        holdResult.getHoldAmountBefore()));
                                }

                                pendingTxnBuilder.senderBalanceBefore(holdResult.getBalanceBefore());
                                log.info("Sender hold acquired successfully: accountId={}, amount={}, " +
                                                "balanceBefore={}, holdBefore={}, availableBefore={}",
                                                senderAccountId, request.getAmount(),
                                                holdResult.getBalanceBefore(), holdResult.getHoldAmountBefore(),
                                                holdResult.getAvailableBalanceBefore());
                        } else if (weAreReceiver) {
                                String receiverAccountId = receiverAccountOpt.get().getAccountId();
                                pendingTxnBuilder.receiverAccountId(receiverAccountId);
                                BigDecimal balanceBefore = accountJdbcRepository.getBalance(receiverAccountId);
                                pendingTxnBuilder.receiverBalanceBefore(balanceBefore);
                                log.info("Receiver account balance before Card Network call: accountId={}, balance={}",
                                                receiverAccountId, balanceBefore);
                        }

                        pendingTransaction = pendingTxnBuilder.build();
                        transactionRepository.save(pendingTransaction);

                        log.info("Created PENDING transaction: txnId={}, weAreSender={}, weAreReceiver={}",
                                        transactionId, weAreSender, weAreReceiver);
                }

                try {
                        // Step 2: Call Card Network (BLOCKING call) with OUR transaction ID
                        // Card Network will use our pre-generated ID, eliminating the need for primary
                        // key updates
                        // Card Network handles the OTHER side of the operation:
                        // - If we're sender: Card Network credits the receiver bank
                        // - If we're receiver: Card Network debits the sender bank
                        // We handle OUR side after the call returns (settle hold for sender, credit for
                        // receiver)
                        log.info(
                                        "Calling Card Network processFundTransfer with txnId={} (blocking call - Card Network handles other bank's operation)...",
                                        transactionId);

                        // TODO: Call Card Network
                        TransactionResponse networkResponse = null;

                        log.info("Card Network returned: success={}, txnId={}, message={}",
                                        networkResponse.getStatus() == TransactionStatus.APPROVED,
                                        networkResponse.getTransactionId(),
                                        networkResponse.getResponseMessage());

                        // Step 3: Process response based on whether we're involved
                        String localTxnId = transactionId; // Use our transaction ID
                        long startTime = System.currentTimeMillis();

                        if (weAreSender || weAreReceiver) {
                                // Step 3a: We're involved - update PENDING transaction with final status
                                // Card Network used OUR transaction ID, so no need to update primary key!

                                if (pendingTransaction == null) {
                                        throw new IllegalStateException(
                                                        "PENDING transaction should exist for involved parties");
                                }

                                Transaction.TransactionStatus finalStatus = (networkResponse
                                                .getStatus() == TransactionStatus.APPROVED)
                                                                ? Transaction.TransactionStatus.APPROVED
                                                                : Transaction.TransactionStatus.FAILED;

                                // Update status only - transaction ID remains stable!
                                pendingTransaction.setTransactionStatus(finalStatus);
                                pendingTransaction.setUpdatedAt(LocalDateTime.now());

                                // Capture balance AFTER Card Network call (settlement has happened)
                                BigDecimal balanceAfter = null;
                                if (networkResponse.getStatus() == TransactionStatus.APPROVED) {
                                        if (weAreSender) {
                                                String senderAccountId = pendingTransaction.getSenderAccountId();

                                                // Finalize hold - convert to actual debit
                                                if (!accountJdbcRepository.settleHoldAmount(senderAccountId,
                                                                request.getAmount())) {
                                                        // CRITICAL: Settlement failed after Card Network approval -
                                                        // requires
                                                        // reconciliation
                                                        log.error(
                                                                        "CRITICAL: Failed to settle hold after Card Network approval! accountId={}, amount={}, "
                                                                                        +
                                                                                        "txnId={} - Manual reconciliation required",
                                                                        senderAccountId, request.getAmount(),
                                                                        transactionId);
                                                        // Mark for manual review
                                                        pendingTransaction.setTransactionStatus(
                                                                        Transaction.TransactionStatus.FLAGGED);
                                                        pendingTransaction.setRemarks(
                                                                        "FLAGGED: Hold settlement failed after network approval - reconciliation required");
                                                } else {
                                                        balanceAfter = accountJdbcRepository
                                                                        .getBalance(senderAccountId);
                                                        pendingTransaction.setSenderBalanceAfter(balanceAfter);
                                                        log.info("Sender account balance AFTER Card Network settlement: accountId={}, balance={}",
                                                                        senderAccountId, balanceAfter);
                                                }
                                        } else if (weAreReceiver) {
                                                String receiverAccountId = pendingTransaction.getReceiverAccountId();
                                                accountJdbcRepository.incrementBalance(receiverAccountId,
                                                                request.getAmount());

                                                balanceAfter = accountJdbcRepository.getBalance(receiverAccountId);
                                                pendingTransaction.setReceiverBalanceAfter(balanceAfter);
                                                log.info("Receiver account balance AFTER Card Network settlement: accountId={}, balance={}",
                                                                receiverAccountId, balanceAfter);
                                        }
                                        pendingTransaction.setRemarks(String.format(
                                                        "Inter-bank %s via Card Network - Bank: %s, Branch: %s - Settlement completed",
                                                        weAreSender ? "debit" : "credit", recipientIfsc.getBankCode(),
                                                        recipientIfsc.getBranchCode()));
                                } else {
                                        if (weAreSender) {
                                                String senderAccountId = pendingTransaction.getSenderAccountId();
                                                accountJdbcRepository.decrementHoldAmount(senderAccountId,
                                                                request.getAmount()); // release hold

                                                log.info("Released hold amount for sender due to decline: accountId={}",
                                                                senderAccountId);
                                        }
                                        pendingTransaction
                                                        .setRemarks("Transfer declined by Card Network: "
                                                                        + networkResponse.getResponseMessage());
                                        balanceAfter = weAreSender ? pendingTransaction.getSenderBalanceBefore()
                                                        : pendingTransaction.getReceiverBalanceBefore();
                                }

                                transactionRepository.save(pendingTransaction);

                                log.info("Updated transaction from PENDING to {}: txnId={}, balanceAfter={}",
                                                finalStatus, transactionId, balanceAfter);

                                // Build response
                                com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponseDto resp = com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponseDto
                                                .builder()
                                                .transactionId(transactionId)
                                                .status(finalStatus)
                                                .amount(request.getAmount())
                                                .recipientAccountNumber(request.getRecipientAccountNumber())
                                                .balanceAfter(balanceAfter)
                                                .message((networkResponse.getStatus() == TransactionStatus.APPROVED)
                                                                ? "Transfer successful - Settlement completed via Card Network"
                                                                : "Transfer declined by Card Network")
                                                .build();

                                storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(),
                                                transactionId, resp);

                                return resp;

                        } else {
                                // We are neither sender nor receiver - this is pure ATM facilitation service
                                // Create external audit event (no financial transaction for us)
                                log.info("We are neither sender nor receiver - creating external audit event for ATM service");

                                try {
                                        ExternalAuditEvent auditEvent = ExternalAuditEvent.builder()
                                                        .eventId(localTxnId)
                                                        .channelType(ExternalAuditEvent.ChannelType.ATM)
                                                        .channelId(request.getAtmId())
                                                        .operationType(ExternalAuditEvent.OperationType.TRANSFER)
                                                        .externalReferenceId(networkResponse.getTransactionId())
                                                        .requestPayload(buildTransferRequestPayload(request,
                                                                        recipientIfsc))
                                                        .responsePayload(objectMapper
                                                                        .writeValueAsString(networkResponse))
                                                        .status(ExternalAuditEvent.EventStatus.SUCCESS)
                                                        .relatedAccountId(null) // Neither party is our customer
                                                        .remarks(String.format(
                                                                        "ATM facilitation service - Inter-bank transfer - Bank: %s, Branch: %s",
                                                                        recipientIfsc.getBankCode(),
                                                                        recipientIfsc.getBranchCode()))
                                                        .processingTimeMs(System.currentTimeMillis() - startTime)
                                                        .createdAt(LocalDateTime.now())
                                                        .build();

                                        externalAuditEventRepository.save(auditEvent);
                                } catch (Exception e) {
                                        log.error("Failed to save external audit event", e);
                                        // Don't fail the transaction, just log
                                }

                                // Build response
                                com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponseDto resp = com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponseDto
                                                .builder()
                                                .transactionId(localTxnId)
                                                .status(Transaction.TransactionStatus.APPROVED)
                                                .amount(request.getAmount())
                                                .recipientAccountNumber(request.getRecipientAccountNumber())
                                                .message("Transfer successful via Card Network")
                                                .build();

                                storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(),
                                                localTxnId, resp);

                                return resp;
                        }

                } catch (CardNetworkClient.CardNetworkException e) {
                        log.error("Card Network communication failed for transfer", e);

                        // CRITICAL: Release hold if we acquired one for the sender
                        if (weAreSender && pendingTransaction != null) {
                                String senderAccountId = pendingTransaction.getSenderAccountId();
                                accountJdbcRepository.decrementHoldAmount(senderAccountId, request.getAmount());
                                log.warn("Released hold due to Card Network failure: accountId={}, amount={}",
                                                senderAccountId, request.getAmount());

                                // Mark pending transaction as FAILED
                                pendingTransaction.setTransactionStatus(Transaction.TransactionStatus.FAILED);
                                pendingTransaction.setRemarks(
                                                "Transfer failed - Card Network unavailable: " + e.getMessage());
                                pendingTransaction.setUpdatedAt(LocalDateTime.now());
                                transactionRepository.save(pendingTransaction);
                        }

                        throw new RuntimeException("Card Network unavailable. Please try again later.", e);
                } catch (Exception e) {
                        log.error("Unexpected error during transfer", e);

                        // CRITICAL: Release hold if we acquired one for the sender
                        if (weAreSender && pendingTransaction != null) {
                                String senderAccountId = pendingTransaction.getSenderAccountId();
                                accountJdbcRepository.decrementHoldAmount(senderAccountId, request.getAmount());
                                log.warn("Released hold due to unexpected error: accountId={}, amount={}",
                                                senderAccountId, request.getAmount());

                                // Mark pending transaction as FAILED
                                pendingTransaction.setTransactionStatus(Transaction.TransactionStatus.FAILED);
                                pendingTransaction.setRemarks("Transfer failed - Unexpected error: " + e.getMessage());
                                pendingTransaction.setUpdatedAt(LocalDateTime.now());
                                transactionRepository.save(pendingTransaction);
                        }

                        throw new RuntimeException("Transfer processing failed: " + e.getMessage(), e);
                }
        }

        /**
         * Get account balance.
         * NEW FLOW: Requires PIN validation for balance inquiry (enhanced security).
         */
        @Transactional
        public BalanceResponseDto getBalance(String sessionToken, String atmId, String encryptedPin) {
                log.info("Balance inquiry request: sessionToken={}, atmId={}", sessionToken, atmId);

                // Validate session WITH PIN (NEW: PIN required for balance inquiry)
                AtmSession session = atmAuthService.validateSessionWithPin(sessionToken, atmId, encryptedPin);

                // Check if this is an external card - route to Card Network
                if (session.getIsExternalCard()) {
                        log.info("External card balance inquiry - routing to Card Network: cardNumber=****{}, issuerBank={}",
                                        session.getCardNumber()
                                                        .substring(Math.max(0, session.getCardNumber().length() - 4)),
                                        session.getIssuerBankId());

                        try {
                                String requestId = UUID.randomUUID().toString();

                                // Call Card Network for balance inquiry
                                BalanceInquiryResponse networkResponse = cardNetworkClient.processBalanceInquiry(
                                                session.getCardNumber(),
                                                encryptedPin,
                                                atmId,
                                                requestId);

                                if (!networkResponse.getSuccess()) {
                                        throw AtmException.TRANSACTION_FAILED.toException(
                                                        "Card network error: " + networkResponse.getResponseMessage());
                                }

                                // Map Card Network response to our DTO
                                return BalanceResponseDto.builder()
                                                .accountNumber(networkResponse.getAccountNumber())
                                                .accountType(networkResponse.getAccountType())
                                                .balance(BigDecimal
                                                                .valueOf(networkResponse.getTotalBalance().getValue()))
                                                .holdAmount(BigDecimal
                                                                .valueOf(networkResponse.getHoldAmount().getValue()))
                                                .availableBalance(BigDecimal.valueOf(
                                                                networkResponse.getAvailableBalance().getValue()))
                                                .currency(networkResponse.getAvailableBalance().getCurrency())
                                                .build();

                        } catch (CardNetworkException e) {
                                log.error("Card Network balance inquiry failed: sessionToken={}, error={}",
                                                sessionToken, e.getMessage(), e);
                                throw AtmException.TRANSACTION_FAILED.toException(
                                                "Unable to retrieve balance: " + e.getMessage());
                        }
                }

                // Local card - use existing implementation
                log.info("Local card balance inquiry - processing internally: accountId={}",
                                resolveAccountId(session));

                // Get account
                Account account = accountRepository.findById(resolveAccountId(session))
                                .orElseThrow(() -> new RuntimeException("Account not found"));

                BigDecimal availableBalance = account.getBalance().subtract(account.getHoldAmount());

                return BalanceResponseDto.builder()
                                .accountNumber(account.getAccountNumber())
                                .accountType(account.getAccountType().name())
                                .balance(account.getBalance())
                                .holdAmount(account.getHoldAmount())
                                .availableBalance(availableBalance)
                                .currency(account.getCurrency())
                                .build();
        }

        // Helper methods

        private void storeIdempotencyRecord(String atmId, String idempotencyKey,
                        String sessionId, String txnId, Object response) {
                try {
                        String responseJson = objectMapper.writeValueAsString(response);

                        // Update DB record to SUCCESS inside the current transaction. This makes DB the
                        // authoritative store for idempotency and prevents replay if the app crashes
                        // after commit.
                        boolean updated = idempotencyJdbcRepository.markSuccess(atmId, idempotencyKey, txnId,
                                        responseJson,
                                        LocalDateTime.now().plusHours(24));

                        if (!updated) {
                                log.warn(
                                                "Failed to mark idempotency record as SUCCESS - record may have been modified: atmId={}, key={}",
                                                atmId, idempotencyKey);
                                // This shouldn't happen in normal flow, but log for debugging
                        }

                        // Prepare a Redis record and publish it after the transaction successfully
                        // commits.
                        IdempotencyRecord record = IdempotencyRecord.builder()
                                        .idempotencyKey(idempotencyKey)
                                        .atmId(atmId)
                                        .sessionId(sessionId)
                                        .transactionId(txnId)
                                        .status(IdempotencyRecord.IdempotencyRecordStatus.COMPLETED)
                                        .response(responseJson)
                                        .createdAt(LocalDateTime.now())
                                        .expiresAt(LocalDateTime.now().plusHours(24))
                                        .build();

                        // Register a callback to publish the finalized idempotency record to Redis only
                        // after DB commit.
                        org.springframework.transaction.support.TransactionSynchronizationManager
                                        .registerSynchronization(
                                                        new org.springframework.transaction.support.TransactionSynchronization() {
                                                                @Override
                                                                public void afterCommit() {
                                                                        try {
                                                                                idempotencyRepository.save(record);
                                                                                log.debug("Idempotency record published to Redis after commit: atmId={}, key={}",
                                                                                                atmId, idempotencyKey);
                                                                        } catch (Exception e) {
                                                                                // Log but do not interrupt; DB remains
                                                                                // authoritative.
                                                                                log.error("Failed to publish idempotency record to Redis after commit",
                                                                                                e);
                                                                        }
                                                                }
                                                        });
                } catch (Exception e) {
                        log.error("Error storing idempotency record", e);
                        // Don't throw - this is a best-effort cache update
                }
        }

        private <T> T deserializeResponse(String json, Class<T> clazz) {
                try {
                        return objectMapper.readValue(json, clazz);
                } catch (Exception e) {
                        log.error("Error deserializing response", e);
                        throw new RuntimeException("Failed to deserialize cached response");
                }
        }

        /**
         * Resolve the accountId for the given session by looking up the card.
         * Sessions intentionally do not carry accountId to reduce payload; this method
         * derives it on-demand.
         */
        private String resolveAccountId(AtmSession session) {
                if (session == null || session.getCardNumber() == null) {
                        throw new RuntimeException("Invalid session: missing card information");
                }
                return cardRepository.findByCardNumber(session.getCardNumber())
                                .map(Card::getAccountId)
                                .orElseThrow(() -> new RuntimeException("Card not found for session"));
        }

        /**
         * Handle transaction failure by marking idempotency record as failed and
         * cleaning up Redis.
         * This allows the client to retry the request if needed.
         */
        private void handleTransactionFailure(String atmId, String idempotencyKey, Exception exception) {
                try {
                        String errorMessage = exception.getMessage();
                        // Mark as failed in DB (this happens within the same transaction, so it will
                        // rollback too)
                        // But we do it for tracking purposes in case of partial commits
                        idempotencyJdbcRepository.markFailed(atmId, idempotencyKey, errorMessage);

                        // Cleanup Redis to allow retry
                        idempotencyRepository.delete(atmId, idempotencyKey);

                        log.info("Idempotency record marked as failed and cleaned up: atmId={}, key={}, error={}",
                                        atmId, idempotencyKey, errorMessage);
                } catch (Exception e) {
                        log.error("Failed to cleanup idempotency record after transaction failure", e);
                }
        }

        /**
         * Build JSON request payload for external audit event.
         */
        private String buildTransferRequestPayload(
                        com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequestDto request,
                        IfscCode recipientIfsc) {
                try {
                        return objectMapper.writeValueAsString(java.util.Map.of(
                                        "recipientAccountNumber", request.getRecipientAccountNumber(),
                                        "recipientBankIfsc", recipientIfsc.getCode(),
                                        "recipientBankCode", recipientIfsc.getBankCode(),
                                        "recipientBranchCode", recipientIfsc.getBranchCode(),
                                        "amount", request.getAmount(),
                                        "currency", request.getCurrency() != null ? request.getCurrency() : "INR",
                                        "atmId", request.getAtmId()));
                } catch (Exception e) {
                        log.warn("Failed to serialize request payload", e);
                        return String.format("{\"recipientAccount\":\"%s\",\"ifsc\":\"%s\",\"amount\":%s}",
                                        request.getRecipientAccountNumber(), recipientIfsc.getCode(),
                                        request.getAmount());
                }
        }

        // TODO: work on this method for Internal & External Card, External Card
        // requires route to Card Network
        /**
         * Change ATM PIN for authenticated user.
         * NEW FLOW: Validates current PIN and uses encrypted PINs.
         * 
         * Business Rules:
         * - User must have active ATM session
         * - Old PIN must be verified
         * - New PIN must be different from old PIN
         * - PIN must be 4 digits
         * - Failed attempts are tracked (max 3 attempts before card block)
         * 
         * @param request PIN change request
         * @return PIN change response
         */
        @Transactional
        public com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeResponseDto changePIN(
                        @Valid com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeRequestDto request) {
                log.info("PIN change request: sessionToken={}, atmId={}",
                                request.getSessionToken(), request.getAtmId());

                // Validate session WITH old PIN (verifies old PIN is correct)
                AtmSession session = atmAuthService.validateSessionWithPin(
                                request.getSessionToken(),
                                request.getAtmId(),
                                request.getEncryptedOldPin());

                // Validate ATM supports PIN change
                Atm atm = atmRepository.findById(request.getAtmId())
                                .orElseThrow(() -> new RuntimeException("ATM not found!"));
                atm.markPersisted(); // Mark as persisted to avoid re-insertion

                if (!Boolean.TRUE.equals(atm.getPinChangeEnabled())) {
                        throw new RuntimeException("PIN change not enabled on this ATM");
                }

                // Get card number from session
                String cardNumber = session.getCardNumber();

                // Delegate to CardService for PIN change logic (using encrypted PINs)
                cardService.changePin(cardNumber, request.getEncryptedOldPin(), request.getEncryptedNewPin(),
                                request.getAtmId());

                log.info("PIN changed successfully for card: XXXX-XXXX-XXXX-{}",
                                cardNumber.substring(cardNumber.length() - 4));

                return com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeResponseDto.builder()
                                .status("SUCCESS")
                                .message("PIN changed successfully")
                                .build();
        }

        // ========== Centralized Idempotency Management ==========

        /**
         * Centralized idempotency check and transaction execution.
         * Eliminates code duplication across withdraw, deposit, and transfer
         * operations.
         * 
         * @param atmId               ATM identifier
         * @param idempotencyKey      Unique idempotency key for this transaction
         * @param sessionId           Session identifier
         * @param responseClass       Response type class for deserialization
         * @param transactionExecutor Function that executes the actual transaction
         * @return Transaction response
         * @param <T> Response type
         */
        private <T> T checkIdempotency(
                        String atmId,
                        String idempotencyKey,
                        String sessionId,
                        Class<T> responseClass,
                        java.util.function.Supplier<T> transactionExecutor) {

                // Step 1: Try to create DB placeholder first (DB is source of truth)
                IdempotencyRecord placeholder = IdempotencyRecord.builder()
                                .idempotencyKey(idempotencyKey)
                                .atmId(atmId)
                                .sessionId(sessionId)
                                .status(IdempotencyRecordStatus.IN_PROGRESS)
                                .createdAt(LocalDateTime.now())
                                .expiresAt(LocalDateTime.now().plusHours(24))
                                .build();

                boolean inserted = idempotencyJdbcRepository.insertPlaceholder(placeholder);
                if (!inserted) {
                        // Database insert failed - another transaction already has this key
                        // Use row-level lock to safely read the existing record
                        Optional<IdempotencyRecord> existingDb = idempotencyJdbcRepository.findByAtmIdAndKeyForUpdate(
                                        atmId, idempotencyKey);

                        if (existingDb.isPresent()) {
                                IdempotencyRecord existing = existingDb.get();
                                switch (existing.getStatus()) {
                                        case COMPLETED -> {
                                                log.info("Idempotent request detected (DB), returning cached response");
                                                return deserializeResponse(existing.getResponse(), responseClass);
                                        }
                                        case IN_PROGRESS -> {
                                                log.warn("Concurrent request detected for idempotency key: {}",
                                                                idempotencyKey);
                                                throw AtmException.TRANSACTION_FAILED
                                                                .toException("Concurrent request in progress");
                                        }
                                        case FAILED -> {
                                                log.info("Previous request failed, allowing retry for key: {}",
                                                                idempotencyKey);
                                                idempotencyJdbcRepository.deleteByAtmIdAndKey(atmId, idempotencyKey);
                                                throw AtmException.TRANSACTION_FAILED
                                                                .toException("Previous request failed");
                                        }
                                        default ->
                                                throw AtmException.ATM_ERROR.toException("Unknown idempotency status");
                                }
                        }
                        throw AtmException.ATM_ERROR.toException("Idempotency check failed");
                }

                // Step 2: Optimistically cache in Redis for faster subsequent checks
                // Redis failure is non-critical since DB is authoritative
                try {
                        idempotencyRepository.claimIfAbsent(placeholder);
                } catch (Exception e) {
                        log.warn("Failed to cache idempotency in Redis, continuing with DB-only: {}", e.getMessage());
                }

                // Step 3: Execute transaction with proper error handling and cleanup
                try {
                        return transactionExecutor.get();
                } catch (Exception e) {
                        // Mark as failed in DB and cleanup Redis on error
                        handleTransactionFailure(atmId, idempotencyKey, e);
                        throw e;
                }
        }

        private void sendTransactionEmail(String accountId, String type, BigDecimal amount, BigDecimal balance,
                        String details) {
                try {
                        accountRepository.findById(accountId).ifPresent(account -> {
                                customerRepository.findById(account.getCustomerId()).ifPresent(customer -> {
                                        if (customer.getEmail() != null && !customer.getEmail().isBlank()) {
                                                emailService.sendTransactionAlert(
                                                                customer.getEmail(),
                                                                type,
                                                                amount + " INR",
                                                                balance + " INR",
                                                                details);
                                        }
                                });
                        });
                } catch (Exception e) {
                        log.error("Failed to send transaction email alert: {}", e.getMessage());
                        // Swallow exception - don't fail transaction because email failed
                }
        }
}
