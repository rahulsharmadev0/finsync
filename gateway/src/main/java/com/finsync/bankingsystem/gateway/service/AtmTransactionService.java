package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.cardnetwork.grpc.TransactionResponse;
import com.finsync.bankingsystem.gateway.domain.model.*;
import com.finsync.bankingsystem.gateway.domain.model.IdempotencyRecord.IdempotencyRecordStatus;
import com.finsync.bankingsystem.gateway.domain.model.Transaction.ChannelType;
import com.finsync.bankingsystem.gateway.domain.repository.*;
import com.finsync.bankingsystem.gateway.dto.BalanceResponse;
import com.finsync.bankingsystem.gateway.dto.DepositDto.*;
import com.finsync.bankingsystem.gateway.dto.PinChangeDto.*;
import com.finsync.bankingsystem.gateway.dto.TransferDto.*;
import com.finsync.bankingsystem.gateway.dto.WithdrawDto.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * ATM Transaction Service - Implements ATM workflow through Card Network.
 * 
 * This service follows the standard ATM flow as described in ATM_FLOW.md:
 * 1. Card Validation: ATM → Card Network → Issuer Bank
 * 2. Cash Withdrawal: ATM → Card Network → Issuer Bank (debit) → ATM dispenses
 * cash
 * 3. Cash Deposit: ATM counts cash → Card Network → Issuer Bank (credit) → ATM
 * accepts cash
 * 4. Fund Transfer: ATM → Card Network → Sender Bank (debit) → Receiver Bank
 * (credit)
 * 
 * All financial transactions route through the Card Network gRPC service,
 * which handles communication with issuer banks and inter-bank routing.
 * 
 * Key Features:
 * - Card Network integration via gRPC
 * - Idempotency protection (dual-layer: DB + Redis)
 * - Session validation for security
 * - Atomic balance updates with concurrency control
 * - Complete audit trail
 * 
 * @see AtmAuthService for authentication and session management
 * @see CardNetworkClient for Card Network communication
 */
@Slf4j
@Service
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

    /**
     * Process cash withdrawal with idempotency.
     */
    @Transactional
    public WithdrawResponse withdraw(WithdrawRequest request, String idempotencyKey) {
        log.info("Withdraw request: sessionToken={}, atmId={}, amount={}, idempotencyKey={}",
                request.getSessionToken(), request.getAtmId(), request.getAmount(), idempotencyKey);

        // Validate session
        AtmSession session = atmAuthService.validateSession(request.getSessionToken(), request.getAtmId());

        // Validate ATM
        Atm atm = atmRepository.findById(request.getAtmId())
                .orElseThrow(() -> new RuntimeException("ATM not found"));
        atm.markPersisted(); // Mark as persisted to avoid re-insertion

        if (!Boolean.TRUE.equals(atm.getCashWithdrawalEnabled())) {
            throw new RuntimeException("Cash withdrawal not enabled on this ATM");
        }

        if (atm.getCurrentCashBalance().compareTo(request.getAmount()) < 0) {
            throw new RuntimeException("Insufficient cash in ATM");
        }

        // Step 1: Try to create DB placeholder first (DB is source of truth)
        // This provides the strongest guarantee against race conditions
        IdempotencyRecord placeholder = IdempotencyRecord.builder()
                .idempotencyKey(idempotencyKey)
                .atmId(request.getAtmId())
                .sessionId(session.getSessionId())
                .status(IdempotencyRecordStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        boolean inserted = idempotencyJdbcRepository.insertPlaceholder(placeholder);
        if (!inserted) {
            // Database insert failed - another transaction already has this key
            // Use row-level lock to safely read the existing record
            Optional<IdempotencyRecord> existingDb = idempotencyJdbcRepository.findByAtmIdAndKeyForUpdate(
                    request.getAtmId(), idempotencyKey);

            if (existingDb.isPresent()) {
                IdempotencyRecord existing = existingDb.get();
                switch (existing.getStatus()) {
                    case COMPLETED -> {
                        log.info("Idempotent request detected (DB), returning cached response");
                        return deserializeResponse(existing.getResponse(), WithdrawResponse.class);
                    }
                    case IN_PROGRESS -> {
                        log.warn("Concurrent request detected for idempotency key: {}", idempotencyKey);
                        throw new RuntimeException("REQUEST_IN_PROGRESS");
                    }
                    case FAILED -> {
                        log.info("Previous request failed, allowing retry for key: {}", idempotencyKey);
                        idempotencyJdbcRepository.deleteByAtmIdAndKey(request.getAtmId(), idempotencyKey);
                        throw new RuntimeException("PREVIOUS_REQUEST_FAILED_RETRY");
                    }
                    default -> throw new RuntimeException("IDEMPOTENCY_DB_UNEXPECTED_STATE");
                }
            }
            throw new RuntimeException("IDEMPOTENCY_DB_INSERT_FAILED");
        }

        // Step 2: Optimistically cache in Redis for faster subsequent checks
        // Redis failure is non-critical since DB is authoritative
        try {
            idempotencyRepository.claimIfAbsent(placeholder);
        } catch (Exception e) {
            log.warn("Failed to cache idempotency in Redis, continuing with DB-only: {}", e.getMessage());
        }

        // Execute transaction with proper error handling and cleanup
        try {
            return executeWithdrawal(request, session, atm, idempotencyKey);
        } catch (Exception e) {
            // Mark as failed in DB and cleanup Redis on error
            handleTransactionFailure(request.getAtmId(), idempotencyKey, e);
            throw e;
        }
    }

    /**
     * Execute the actual withdrawal logic through Card Network.
     * 
     * Flow: ATM → Card Network → Issuer Bank → Approval → ATM dispenses cash
     */
    private WithdrawResponse executeWithdrawal(WithdrawRequest request, AtmSession session, Atm atm,
            String idempotencyKey) {

        // Lookup card in our system. If present, we can process internally; otherwise
        // route via Card Network.
        Optional<Card> cardOpt = cardRepository.findByCardNumber(session.getCardNumber());

        if (cardOpt.isPresent()) {
            Card card = cardOpt.get();

            // Validate HSM PIN reference (in production, this would be an HSM call)
            if (!card.getHsmPin().equals(request.getHsmPin()))
                throw new RuntimeException("Invalid PIN!");

            // Perform internal debit (this updates account balance and creates transaction)
            com.finsync.bankingsystem.gateway.dto.transaction.TransactionResponse response = transactionService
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

            return WithdrawResponse.builder()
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

        try {
            TransactionResponse networkResponse = cardNetworkClient.processWithdrawal(
                    session.getCardNumber(),
                    request.getHsmPin(), // Encrypted PIN for HSM validation
                    request.getAmount().doubleValue(),
                    request.getAtmId(),
                    "INR");

            // Process based on Card Network response
            if (!networkResponse.getSuccess()) {
                log.warn("Card Network declined withdrawal: {}", networkResponse.getResponseMessage());
                throw new RuntimeException("Withdrawal declined: " + networkResponse.getResponseMessage());
            }

            log.info("Card Network approved withdrawal, creating local audit record - NetworkRef: {}",
                    networkResponse.getTransactionId());

            // Deduct cash from ATM and persist
            atm.setCurrentCashBalance(atm.getCurrentCashBalance().subtract(request.getAmount()));
            atmRepository.save(atm);

            // Create a local audit transaction (no senderAccountId since issuer is
            // external)
            String localTxnId = "TXN-" + UUID.randomUUID().toString();
            Transaction auditTxn = Transaction.builder()
                    .transactionId(localTxnId)
                    .transactionType(Transaction.TransactionType.WITHDRAWAL)
                    .amount(request.getAmount())
                    .currency("INR")
                    .channelType(Transaction.ChannelType.ATM)
                    .channelId(request.getAtmId())
                    .transactionStatus(Transaction.TransactionStatus.APPROVED)
                    .remarks("ATM Withdrawal via Card Network - Network Ref: " + networkResponse.getTransactionId())
                    .createdAt(LocalDateTime.now())
                    .build();

            transactionRepository.save(auditTxn);

            // Build response and store idempotency
            WithdrawResponse resp = WithdrawResponse.builder()
                    .transactionId(localTxnId)
                    .status("APPROVED")
                    .amount(request.getAmount())
                    .message("Withdrawal successful via Card Network")
                    .build();

            storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(), localTxnId, resp);

            return resp;

        } catch (CardNetworkClient.CardNetworkException e) {
            log.error("Card Network communication failed for withdrawal", e);
            throw new RuntimeException("Card Network unavailable. Please try again later.", e);
        }

    }

    /**
     * Process cash deposit with idempotency.
     */
    @Transactional
    public DepositResponse deposit(com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest request,
            String idempotencyKey) {
        log.info("Deposit request: sessionToken={}, atmId={}, amount={}, idempotencyKey={}",
                request.getSessionToken(), request.getAtmId(), request.getAmount(), idempotencyKey);

        // Validate session
        AtmSession session = atmAuthService.validateSession(request.getSessionToken(), request.getAtmId());

        // Validate ATM
        Atm atm = atmRepository.findById(request.getAtmId())
                .orElseThrow(() -> new RuntimeException("ATM not found"));
        atm.markPersisted(); // Mark as persisted to avoid re-insertion

        if (!Boolean.TRUE.equals(atm.getCashDepositEnabled())) {
            throw new RuntimeException("Cash deposit not enabled on this ATM");
        }

        // Step 1: Try to create DB placeholder first (DB is source of truth)
        IdempotencyRecord depositPlaceholder = IdempotencyRecord.builder()
                .idempotencyKey(idempotencyKey)
                .atmId(request.getAtmId())
                .sessionId(session.getSessionId())
                .status(IdempotencyRecord.IdempotencyRecordStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        boolean inserted = idempotencyJdbcRepository.insertPlaceholder(depositPlaceholder);
        if (!inserted) {
            // Database insert failed - check for existing record with row lock
            Optional<IdempotencyRecord> existingDb = idempotencyJdbcRepository.findByAtmIdAndKeyForUpdate(
                    request.getAtmId(), idempotencyKey);

            if (existingDb.isPresent()) {
                IdempotencyRecord existing = existingDb.get();
                if (existing.getStatus() == IdempotencyRecord.IdempotencyRecordStatus.COMPLETED) {
                    log.info("Idempotent deposit request detected (DB), returning cached response");
                    return deserializeResponse(existing.getResponse(), DepositResponse.class);
                } else if (existing.getStatus() == IdempotencyRecord.IdempotencyRecordStatus.IN_PROGRESS) {
                    log.warn("Concurrent deposit request detected for key: {}", idempotencyKey);
                    throw new RuntimeException("REQUEST_IN_PROGRESS");
                } else if (existing.getStatus() == IdempotencyRecord.IdempotencyRecordStatus.FAILED) {
                    log.info("Previous deposit failed, allowing retry for key: {}", idempotencyKey);
                    idempotencyJdbcRepository.deleteByAtmIdAndKey(request.getAtmId(), idempotencyKey);
                    throw new RuntimeException("PREVIOUS_REQUEST_FAILED_RETRY");
                }
            }
            throw new RuntimeException("IDEMPOTENCY_DB_INSERT_FAILED");
        }

        // Step 2: Optimistically cache in Redis
        try {
            idempotencyRepository.claimIfAbsent(depositPlaceholder);
        } catch (Exception e) {
            log.warn("Failed to cache deposit idempotency in Redis: {}", e.getMessage());
        }

        // Execute transaction with proper error handling
        try {
            return executeDeposit(request, session, atm, idempotencyKey);
        } catch (Exception e) {
            handleTransactionFailure(request.getAtmId(), idempotencyKey, e);
            throw e;
        }
    }

    /**
     * Execute the actual deposit logic.
     * 
     * Flow: ATM counts cash → Internal credit OR Card Network → Issuer Bank → Approval → ATM accepts cash
     */
    private DepositResponse executeDeposit(com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest request,
            AtmSession session, Atm atm, String idempotencyKey) {
        
        // Lookup card in our system. If present, process internally; otherwise route via Card Network.
        Optional<Card> cardOpt = cardRepository.findByCardNumber(session.getCardNumber());

        if (cardOpt.isPresent()) {
            Card card = cardOpt.get();

            // Perform internal credit (this updates account balance and creates transaction)
            com.finsync.bankingsystem.gateway.dto.transaction.TransactionResponse response = transactionService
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

            return DepositResponse.builder()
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

        try {
            TransactionResponse networkResponse = cardNetworkClient.processDeposit(
                    session.getCardNumber(),
                    "", // HSM PIN not needed for deposits in most cases
                    request.getAmount().doubleValue(),
                    request.getAtmId(),
                    "INR");

            if (!networkResponse.getSuccess()) {
                log.warn("Card Network declined deposit: {}", networkResponse.getResponseMessage());
                throw new RuntimeException("Deposit declined: " + networkResponse.getResponseMessage());
            }

            log.info("Card Network approved deposit, creating local audit record - NetworkRef: {}",
                    networkResponse.getTransactionId());

            // Increment ATM cash balance
            atm.setCurrentCashBalance(atm.getCurrentCashBalance().add(request.getAmount()));
            atmRepository.save(atm);

            // Create local audit transaction (no receiverAccountId since issuer is external)
            String localTxnId = "TXN-" + UUID.randomUUID().toString();
            Transaction auditTxn = Transaction.builder()
                    .transactionId(localTxnId)
                    .transactionType(Transaction.TransactionType.DEPOSIT)
                    .amount(request.getAmount())
                    .currency("INR")
                    .channelType(Transaction.ChannelType.ATM)
                    .channelId(request.getAtmId())
                    .transactionStatus(Transaction.TransactionStatus.APPROVED)
                    .remarks("ATM Deposit via Card Network - Network Ref: " + networkResponse.getTransactionId())
                    .createdAt(LocalDateTime.now())
                    .build();

            transactionRepository.save(auditTxn);

            // Build response and store idempotency
            DepositResponse resp = DepositResponse.builder()
                    .transactionId(localTxnId)
                    .status("APPROVED")
                    .amount(request.getAmount())
                    .message("Deposit successful via Card Network")
                    .build();

            storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(), localTxnId, resp);

            return resp;

        } catch (CardNetworkClient.CardNetworkException e) {
            log.error("Card Network communication failed for deposit", e);
            throw new RuntimeException("Card Network unavailable. Please try again later.", e);
        }
    }

    /**
     * Process fund transfer with idempotency.
     */
    @Transactional
    public TransferResponse transfer(TransferRequest request, String idempotencyKey) {
        log.info("Transfer request: sessionToken={}, atmId={}, toAccount={}, amount={}, idempotencyKey={}",
                request.getSessionToken(), request.getAtmId(), request.getToAccountNumber(),
                request.getAmount(), idempotencyKey);

        // Validate session
        AtmSession session = atmAuthService.validateSession(request.getSessionToken(), request.getAtmId());

        // Step 1: Try to create DB placeholder first (DB is source of truth)
        IdempotencyRecord transferPlaceholder = IdempotencyRecord.builder()
                .idempotencyKey(idempotencyKey)
                .atmId(request.getAtmId())
                .sessionId(session.getSessionId())
                .status(IdempotencyRecord.IdempotencyRecordStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        boolean inserted = idempotencyJdbcRepository.insertPlaceholder(transferPlaceholder);
        if (!inserted) {
            // Database insert failed - check for existing record with row lock
            Optional<IdempotencyRecord> existingDb = idempotencyJdbcRepository.findByAtmIdAndKeyForUpdate(
                    request.getAtmId(), idempotencyKey);

            if (existingDb.isPresent()) {
                IdempotencyRecord existing = existingDb.get();
                if (existing.getStatus() == IdempotencyRecord.IdempotencyRecordStatus.COMPLETED) {
                    log.info("Idempotent transfer request detected (DB), returning cached response");
                    return deserializeResponse(existing.getResponse(), TransferResponse.class);
                } else if (existing.getStatus() == IdempotencyRecord.IdempotencyRecordStatus.IN_PROGRESS) {
                    log.warn("Concurrent transfer request detected for key: {}", idempotencyKey);
                    throw new RuntimeException("REQUEST_IN_PROGRESS");
                } else if (existing.getStatus() == IdempotencyRecord.IdempotencyRecordStatus.FAILED) {
                    log.info("Previous transfer failed, allowing retry for key: {}", idempotencyKey);
                    idempotencyJdbcRepository.deleteByAtmIdAndKey(request.getAtmId(), idempotencyKey);
                    throw new RuntimeException("PREVIOUS_REQUEST_FAILED_RETRY");
                }
            }
            throw new RuntimeException("IDEMPOTENCY_DB_INSERT_FAILED");
        }

        // Step 2: Optimistically cache in Redis
        try {
            idempotencyRepository.claimIfAbsent(transferPlaceholder);
        } catch (Exception e) {
            log.warn("Failed to cache transfer idempotency in Redis: {}", e.getMessage());
        }

        // Execute transaction with proper error handling
        try {
            return executeTransfer(request, session, idempotencyKey);
        } catch (Exception e) {
            handleTransactionFailure(request.getAtmId(), idempotencyKey, e);
            throw e;
        }
    }

    /**
     * Execute the actual transfer logic.
     * 
     * Flow: 
     * - Same bank (both accounts in our system): Direct internal transfer (no Card Network)
     * - Inter-bank: ATM → Card Network → Sender Bank (debit) → Receiver Bank (credit)
     * 
     * Card Network is responsible for calling debit on sender bank and credit on receiver bank.
     */
    //TODO: SELF Refactor this method to reduce complexity and improve readability
    private TransferResponse executeTransfer(TransferRequest request, AtmSession session, String idempotencyKey) {
        
        // Lookup sender card and receiver account
        Optional<Card> senderCardOpt = cardRepository.findByCardNumber(session.getCardNumber());
        Optional<Account> receiverAccountOpt = accountRepository.findByAccountNumber(request.getToAccountNumber());

        // Check if this is a same-bank transfer (both sender and receiver are in our bank)
        if (senderCardOpt.isPresent() && receiverAccountOpt.isPresent()) {
            Card senderCard = senderCardOpt.get();
            Account senderAccount = accountRepository.findById(senderCard.getAccountId())
                    .orElseThrow(() -> new RuntimeException("Sender account not found"));
            Account receiverAccount = receiverAccountOpt.get();

            if (senderAccount.getAccountId().equals(receiverAccount.getAccountId())) {
                throw new RuntimeException("Cannot transfer to the same account");
            }

            // Same-bank transfer: process internally without Card Network
            log.info("Processing same-bank transfer (internal): from={}, to={}, amount={}",
                    senderAccount.getAccountNumber(), receiverAccount.getAccountNumber(), request.getAmount());

            // Atomically decrement sender
            boolean senderUpdated = accountJdbcRepository.decrementBalanceIfSufficient(
                    senderAccount.getAccountId(), request.getAmount());
            if (!senderUpdated) {
                throw new RuntimeException("Insufficient balance or concurrent modification");
            }

            // Atomically increment receiver
            accountJdbcRepository.incrementBalance(receiverAccount.getAccountId(), request.getAmount());

            // Read balances after updates
            BigDecimal senderBalanceAfter = accountJdbcRepository.getBalance(senderAccount.getAccountId());
            BigDecimal senderBalanceBefore = senderBalanceAfter.add(request.getAmount());
            BigDecimal receiverBalanceAfter = accountJdbcRepository.getBalance(receiverAccount.getAccountId());
            BigDecimal receiverBalanceBefore = receiverBalanceAfter.subtract(request.getAmount());

            // Create transaction record with both account details
            String txnId = "TXN-" + UUID.randomUUID().toString();
            Transaction transaction = Transaction.builder()
                    .transactionId(txnId)
                    .senderAccountId(senderAccount.getAccountId())
                    .receiverAccountId(receiverAccount.getAccountId())
                    .transactionType(Transaction.TransactionType.TRANSFER)
                    .amount(request.getAmount())
                    .currency(senderAccount.getCurrency())
                    .channelType(Transaction.ChannelType.ATM)
                    .channelId(request.getAtmId())
                    .transactionStatus(Transaction.TransactionStatus.APPROVED)
                    .senderBalanceBefore(senderBalanceBefore)
                    .senderBalanceAfter(senderBalanceAfter)
                    .receiverBalanceBefore(receiverBalanceBefore)
                    .receiverBalanceAfter(receiverBalanceAfter)
                    .remarks(request.getRemarks() != null ? request.getRemarks() : "ATM Transfer - Internal")
                    .createdAt(LocalDateTime.now())
                    .build();

            transactionRepository.save(transaction);

            // Build response and store idempotency
            TransferResponse response = TransferResponse.builder()
                    .transactionId(txnId)
                    .status("APPROVED")
                    .amount(request.getAmount())
                    .toAccountNumber(request.getToAccountNumber())
                    .balanceAfter(senderBalanceAfter)
                    .message("Transfer successful (same bank)")
                    .build();

            storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(), txnId, response);

            log.info("Same-bank transfer successful: txnId={}, amount={}, from={}, to={}",
                    txnId, request.getAmount(), senderAccount.getAccountNumber(), request.getToAccountNumber());

            return response;
        }

        // Inter-bank transfer: route via Card Network
        // Card Network will handle debit from sender bank and credit to receiver bank
        log.info("Processing inter-bank transfer via Card Network: card=****{}, toAccount={}",
                session.getCardNumber().substring(Math.max(0, session.getCardNumber().length() - 4)),
                request.getToAccountNumber());

        // Determine recipient bank ID (for inter-bank transfers)
        // In production, lookup from routing table based on account number
        String recipientBankId = "BANK001";

        try {
            TransactionResponse networkResponse = cardNetworkClient.processFundTransfer(
                    session.getCardNumber(),
                    "", // HSM PIN - Card Network will validate
                    request.getToAccountNumber(),
                    recipientBankId,
                    request.getAmount().doubleValue(),
                    "INR",
                    request.getAtmId(),
                    request.getRemarks() != null ? request.getRemarks() : "ATM Transfer");

            if (!networkResponse.getSuccess()) {
                log.warn("Card Network declined transfer: {}", networkResponse.getResponseMessage());
                throw new RuntimeException("Transfer declined: " + networkResponse.getResponseMessage());
            }

            log.info("Card Network approved inter-bank transfer - NetworkRef: {}",
                    networkResponse.getTransactionId());

            // Create local audit transaction 
            // Note: Card Network handles actual debit/credit, we just record the event
            String localTxnId = "TXN-" + UUID.randomUUID().toString();
            Transaction.TransactionBuilder auditTxnBuilder = Transaction.builder()
                    .transactionId(localTxnId)
                    .transactionType(Transaction.TransactionType.TRANSFER)
                    .amount(request.getAmount())
                    .currency("INR")
                    .channelType(Transaction.ChannelType.ATM)
                    .channelId(request.getAtmId())
                    .transactionStatus(Transaction.TransactionStatus.APPROVED)
                    .remarks((request.getRemarks() != null ? request.getRemarks() : "ATM Transfer")
                            + " via Card Network - Network Ref: " + networkResponse.getTransactionId())
                    .createdAt(LocalDateTime.now());

            // If receiver is in our bank, record receiverAccountId
            if (receiverAccountOpt.isPresent()) {
                auditTxnBuilder.receiverAccountId(receiverAccountOpt.get().getAccountId());
            }

            // If sender is in our bank (card found locally), record senderAccountId
            if (senderCardOpt.isPresent()) {
                String senderAccountId = senderCardOpt.get().getAccountId();
                auditTxnBuilder.senderAccountId(senderAccountId);
            }

            transactionRepository.save(auditTxnBuilder.build());

            // Build response and store idempotency
            TransferResponse resp = TransferResponse.builder()
                    .transactionId(localTxnId)
                    .status("APPROVED")
                    .amount(request.getAmount())
                    .toAccountNumber(request.getToAccountNumber())
                    .message("Transfer successful via Card Network")
                    .build();

            storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(), localTxnId, resp);

            return resp;

        } catch (CardNetworkClient.CardNetworkException e) {
            log.error("Card Network communication failed for transfer", e);
            throw new RuntimeException("Card Network unavailable. Please try again later.", e);
        }
    }

    /**
     * Get account balance.
     */
    @Transactional(readOnly = true)
    public BalanceResponse getBalance(String sessionToken, String atmId) {
        log.info("Balance inquiry request: sessionToken={}, atmId={}", sessionToken, atmId);

        // Validate session
        AtmSession session = atmAuthService.validateSession(sessionToken, atmId);

        // Get account
        Account account = accountRepository.findById(resolveAccountId(session))
                .orElseThrow(() -> new RuntimeException("Account not found"));

        BigDecimal availableBalance = account.getBalance().subtract(account.getHoldAmount());

        return BalanceResponse.builder()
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
            boolean updated = idempotencyJdbcRepository.markSuccess(atmId, idempotencyKey, txnId, responseJson,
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
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            try {
                                idempotencyRepository.save(record);
                                log.debug("Idempotency record published to Redis after commit: atmId={}, key={}",
                                        atmId, idempotencyKey);
                            } catch (Exception e) {
                                // Log but do not interrupt; DB remains authoritative.
                                log.error("Failed to publish idempotency record to Redis after commit", e);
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
     * Change ATM PIN for authenticated user.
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
    public PinChangeResponse changePIN(PinChangeRequest request) {
        log.info("PIN change request: sessionToken={}, atmId={}",
                request.getSessionToken(), request.getAtmId());

        // Validate session
        AtmSession session = atmAuthService.validateSession(request.getSessionToken(), request.getAtmId());

        // Validate ATM supports PIN change
        Atm atm = atmRepository.findById(request.getAtmId())
                .orElseThrow(() -> new RuntimeException("ATM not found"));
        atm.markPersisted(); // Mark as persisted to avoid re-insertion

        if (!Boolean.TRUE.equals(atm.getPinChangeEnabled())) {
            throw new RuntimeException("PIN change not enabled on this ATM");
        }

        // Get card number from session
        String cardNumber = session.getCardNumber();

        // Delegate to CardService for PIN change logic
        cardService.changePin(cardNumber, request.getOldPin(), request.getNewPin());

        log.info("PIN changed successfully for card: XXXX-XXXX-XXXX-{}",
                cardNumber.substring(cardNumber.length() - 4));

        return PinChangeResponse.builder()
                .status("SUCCESS")
                .message("PIN changed successfully")
                .build();
    }
}
