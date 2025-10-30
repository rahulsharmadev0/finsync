package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.*;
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
 * Service for ATM transaction operations.
 * Handles withdrawals, deposits, transfers, balance inquiries, and PIN changes with idempotency support.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AtmTransactionService {

    private final AccountRepository accountRepository;
    private final AccountJdbcRepository accountJdbcRepository;
    private final TransactionRepository transactionRepository;
    private final AtmRepository atmRepository;
    private final AtmAuthService atmAuthService;
    private final CardService cardService;
    private final IdempotencyRedisRepository idempotencyRepository;
    private final IdempotencyJdbcRepository idempotencyJdbcRepository;
    private final ObjectMapper objectMapper;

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
                .status("IN_PROGRESS")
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
                if ("SUCCESS".equals(existing.getStatus())) {
                    log.info("Idempotent request detected (DB), returning cached response");
                    return deserializeResponse(existing.getResponse(), WithdrawResponse.class);
                } else if ("IN_PROGRESS".equals(existing.getStatus())) {
                    // Another transaction is processing this request
                    log.warn("Concurrent request detected for idempotency key: {}", idempotencyKey);
                    throw new RuntimeException("REQUEST_IN_PROGRESS");
                } else if ("FAILED".equals(existing.getStatus())) {
                    // Previous attempt failed - allow retry by deleting the record
                    log.info("Previous request failed, allowing retry for key: {}", idempotencyKey);
                    idempotencyJdbcRepository.deleteByAtmIdAndKey(request.getAtmId(), idempotencyKey);
                    throw new RuntimeException("PREVIOUS_REQUEST_FAILED_RETRY");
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
     * Execute the actual withdrawal logic (extracted for better error handling)
     */
    private WithdrawResponse executeWithdrawal(WithdrawRequest request, AtmSession session, Atm atm, String idempotencyKey) {
        boolean updated = accountJdbcRepository.decrementBalanceIfSufficient(session.getAccountId(),
                request.getAmount());
        if (!updated) {
            throw new RuntimeException("Insufficient balance or concurrent modification");
        }

        // Retrieve balances after update
        BigDecimal balanceAfter = accountJdbcRepository.getBalance(session.getAccountId());
        BigDecimal balanceBefore = balanceAfter.add(request.getAmount());

        // Load account (for metadata like currency)
        Account account = accountRepository.findById(session.getAccountId())
                .orElseThrow(() -> new RuntimeException("Account not found"));

        // Update ATM cash balance
        atm.setCurrentCashBalance(atm.getCurrentCashBalance().subtract(request.getAmount()));
        atmRepository.save(atm);

        // Create transaction record
        String txnId = "TXN-" + UUID.randomUUID().toString();
        Transaction transaction = Transaction.builder()
                .transactionId(txnId)
                .senderAccountId(account.getAccountId())
                .transactionType(Transaction.TransactionType.WITHDRAWAL)
                .amount(request.getAmount())
                .currency(account.getCurrency())
                .channelType(Transaction.ChannelType.ATM)
                .channelId(request.getAtmId())
                .transactionStatus(Transaction.TransactionStatus.APPROVED)
                .senderBalanceBefore(balanceBefore)
                .senderBalanceAfter(balanceAfter)
                .remarks("ATM Withdrawal at " + request.getAtmId())
                .createdAt(LocalDateTime.now())
                .build();

        transactionRepository.save(transaction);

        // Build response
        WithdrawResponse response = WithdrawResponse.builder()
                .transactionId(txnId)
                .status("APPROVED")
                .amount(request.getAmount())
                .balanceAfter(balanceAfter)
                .message("Withdrawal successful")
                .build();

        // Persist final idempotency state in DB (atomic with this transaction) and
        // publish to Redis after commit.
        storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(), txnId, response);

        log.info("Withdrawal successful: txnId={}, amount={}", txnId, request.getAmount());
        return response;
    }

    /**
     * Process cash deposit with idempotency.
     */
    @Transactional
    public DepositResponse deposit(DepositRequest request, String idempotencyKey) {
        log.info("Deposit request: sessionToken={}, atmId={}, amount={}, idempotencyKey={}",
                request.getSessionToken(), request.getAtmId(), request.getAmount(), idempotencyKey);

        // Validate session
        AtmSession session = atmAuthService.validateSession(request.getSessionToken(), request.getAtmId());

        // Validate ATM
        Atm atm = atmRepository.findById(request.getAtmId())
                .orElseThrow(() -> new RuntimeException("ATM not found"));

        if (!Boolean.TRUE.equals(atm.getCashDepositEnabled())) {
            throw new RuntimeException("Cash deposit not enabled on this ATM");
        }

        // Step 1: Try to create DB placeholder first (DB is source of truth)
        IdempotencyRecord depositPlaceholder = IdempotencyRecord.builder()
                .idempotencyKey(idempotencyKey)
                .atmId(request.getAtmId())
                .sessionId(session.getSessionId())
                .status("IN_PROGRESS")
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
                if ("SUCCESS".equals(existing.getStatus())) {
                    log.info("Idempotent deposit request detected (DB), returning cached response");
                    return deserializeResponse(existing.getResponse(), DepositResponse.class);
                } else if ("IN_PROGRESS".equals(existing.getStatus())) {
                    log.warn("Concurrent deposit request detected for key: {}", idempotencyKey);
                    throw new RuntimeException("REQUEST_IN_PROGRESS");
                } else if ("FAILED".equals(existing.getStatus())) {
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
     * Execute the actual deposit logic
     */
    private DepositResponse executeDeposit(DepositRequest request, AtmSession session, Atm atm, String idempotencyKey) {
        // Load account first
        Account account = accountRepository.findById(session.getAccountId())
                .orElseThrow(() -> new RuntimeException("Account not found"));

        // Atomically increment balance
        accountJdbcRepository.incrementBalance(account.getAccountId(), request.getAmount());
        
        // Read balances after update
        BigDecimal balanceAfter = accountJdbcRepository.getBalance(account.getAccountId());
        BigDecimal balanceBefore = balanceAfter.subtract(request.getAmount());

        // Update ATM cash balance
        atm.setCurrentCashBalance(atm.getCurrentCashBalance().add(request.getAmount()));
        atmRepository.save(atm);

        // Create transaction record
        String txnId = "TXN-" + UUID.randomUUID().toString();
        Transaction transaction = Transaction.builder()
                .transactionId(txnId)
                .receiverAccountId(account.getAccountId())
                .transactionType(Transaction.TransactionType.DEPOSIT)
                .amount(request.getAmount())
                .currency(account.getCurrency())
                .channelType(Transaction.ChannelType.ATM)
                .channelId(request.getAtmId())
                .transactionStatus(Transaction.TransactionStatus.APPROVED)
                .receiverBalanceBefore(balanceBefore)
                .receiverBalanceAfter(balanceAfter)
                .remarks("ATM Deposit at " + request.getAtmId())
                .createdAt(LocalDateTime.now())
                .build();

        transactionRepository.save(transaction);

        // Build response
        DepositResponse response = DepositResponse.builder()
                .transactionId(txnId)
                .status("APPROVED")
                .amount(request.getAmount())
                .balanceAfter(balanceAfter)
                .message("Deposit successful")
                .build();

        // Store idempotency record
        storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(), txnId, response);

        log.info("Deposit successful: txnId={}, amount={}", txnId, request.getAmount());
        return response;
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
                .status("IN_PROGRESS")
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
                if ("SUCCESS".equals(existing.getStatus())) {
                    log.info("Idempotent transfer request detected (DB), returning cached response");
                    return deserializeResponse(existing.getResponse(), TransferResponse.class);
                } else if ("IN_PROGRESS".equals(existing.getStatus())) {
                    log.warn("Concurrent transfer request detected for key: {}", idempotencyKey);
                    throw new RuntimeException("REQUEST_IN_PROGRESS");
                } else if ("FAILED".equals(existing.getStatus())) {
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
     * Execute the actual transfer logic
     */
    private TransferResponse executeTransfer(TransferRequest request, AtmSession session, String idempotencyKey) {
        // Get sender account and receiver account
        Account senderAccount = accountRepository.findById(session.getAccountId())
                .orElseThrow(() -> new RuntimeException("Sender account not found"));

        Account receiverAccount = accountRepository.findByAccountNumber(request.getToAccountNumber())
                .orElseThrow(() -> new RuntimeException("Receiver account not found"));

        if (senderAccount.getAccountId().equals(receiverAccount.getAccountId())) {
            throw new RuntimeException("Cannot transfer to the same account");
        }

        // Atomically decrement sender
        boolean senderUpdated = accountJdbcRepository.decrementBalanceIfSufficient(senderAccount.getAccountId(),
                request.getAmount());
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

        // Create transaction record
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
                .remarks(request.getRemarks() != null ? request.getRemarks() : "ATM Transfer")
                .createdAt(LocalDateTime.now())
                .build();

        transactionRepository.save(transaction);

        // Build response
        TransferResponse response = TransferResponse.builder()
                .transactionId(txnId)
                .status("APPROVED")
                .amount(request.getAmount())
                .toAccountNumber(request.getToAccountNumber())
                .balanceAfter(senderBalanceAfter)
                .message("Transfer successful")
                .build();

        // Store idempotency record
        storeIdempotencyRecord(request.getAtmId(), idempotencyKey, session.getSessionId(), txnId, response);

        log.info("Transfer successful: txnId={}, amount={}, from={}, to={}",
                txnId, request.getAmount(), senderAccount.getAccountNumber(), request.getToAccountNumber());

        return response;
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
        Account account = accountRepository.findById(session.getAccountId())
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
                log.warn("Failed to mark idempotency record as SUCCESS - record may have been modified: atmId={}, key={}", 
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
                    .status("SUCCESS")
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
     * Handle transaction failure by marking idempotency record as failed and cleaning up Redis.
     * This allows the client to retry the request if needed.
     */
    private void handleTransactionFailure(String atmId, String idempotencyKey, Exception exception) {
        try {
            String errorMessage = exception.getMessage();
            // Mark as failed in DB (this happens within the same transaction, so it will rollback too)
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
