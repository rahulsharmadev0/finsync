package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.*;
import com.finsync.bankingsystem.gateway.domain.repository.*;
import com.finsync.bankingsystem.gateway.dto.BalanceResponse;
import com.finsync.bankingsystem.gateway.dto.DepositDto.*;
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
 * Handles withdrawals, deposits, transfers with idempotency support.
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

        // Attempt to claim idempotency key atomically (fast cross-node guard)
        IdempotencyRecord placeholder = IdempotencyRecord.builder()
                .idempotencyKey(idempotencyKey)
                .atmId(request.getAtmId())
                .sessionId(session.getSessionId())
                .status("IN_PROGRESS")
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        boolean claimed = idempotencyRepository.claimIfAbsent(placeholder);
        if (!claimed) {
            // Redis indicates key exists. Try Redis first, then fall back to DB.
            Optional<IdempotencyRecord> existingRedis = idempotencyRepository.findByAtmIdAndKey(request.getAtmId(),
                    idempotencyKey);
            if (existingRedis.isPresent()) {
                if ("SUCCESS".equals(existingRedis.get().getStatus())) {
                    log.info("Idempotent request detected (redis), returning cached response");
                    return deserializeResponse(existingRedis.get().getResponse(), WithdrawResponse.class);
                } else {
                    throw new RuntimeException("REQUEST_IN_PROGRESS");
                }
            }

            // Fall back to DB check in case Redis entry is missing but DB has authoritative
            // record.
            Optional<IdempotencyRecord> existingDb = idempotencyJdbcRepository.findByAtmIdAndKey(request.getAtmId(),
                    idempotencyKey);
            if (existingDb.isPresent()) {
                if ("SUCCESS".equals(existingDb.get().getStatus())) {
                    log.info("Idempotent request detected (db), returning cached response");
                    return deserializeResponse(existingDb.get().getResponse(), WithdrawResponse.class);
                } else {
                    throw new RuntimeException("REQUEST_IN_PROGRESS");
                }
            }

            throw new RuntimeException("IDEMPOTENCY_CLAIM_FAILED");
        }

        // We claimed the key in Redis. Persist a placeholder row in the DB within the
        // transaction
        // so the DB becomes the source-of-truth for idempotency. If DB insert fails, we
        // must
        // release the Redis claim so others can proceed.
        boolean inserted = idempotencyJdbcRepository.insertPlaceholder(placeholder);
        if (!inserted) {
            // Another node/process likely inserted the DB record concurrently; release the
            // Redis claim
            idempotencyRepository.delete(request.getAtmId(), idempotencyKey);
            Optional<IdempotencyRecord> existingDb = idempotencyJdbcRepository.findByAtmIdAndKey(request.getAtmId(),
                    idempotencyKey);
            if (existingDb.isPresent()) {
                if ("SUCCESS".equals(existingDb.get().getStatus())) {
                    return deserializeResponse(existingDb.get().getResponse(), WithdrawResponse.class);
                } else {
                    throw new RuntimeException("REQUEST_IN_PROGRESS");
                }
            }
            throw new RuntimeException("IDEMPOTENCY_DB_INSERT_FAILED");
        }

        // Atomically decrement account balance in DB to avoid race conditions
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

        // Attempt to claim idempotency key atomically
        IdempotencyRecord depositPlaceholder = IdempotencyRecord.builder()
                .idempotencyKey(idempotencyKey)
                .atmId(request.getAtmId())
                .sessionId(session.getSessionId())
                .status("IN_PROGRESS")
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        boolean depositClaimed = idempotencyRepository.claimIfAbsent(depositPlaceholder);
        if (!depositClaimed) {
            Optional<IdempotencyRecord> existing = idempotencyRepository.findByAtmIdAndKey(request.getAtmId(),
                    idempotencyKey);
            if (existing.isPresent()) {
                if ("SUCCESS".equals(existing.get().getStatus())) {
                    log.info("Idempotent request detected, returning cached response");
                    return deserializeResponse(existing.get().getResponse(), DepositResponse.class);
                } else {
                    throw new RuntimeException("REQUEST_IN_PROGRESS");
                }
            }
            throw new RuntimeException("IDEMPOTENCY_CLAIM_FAILED");
        }

        // Atomically increment receiver's balance and read balances
        Account account = accountRepository.findById(session.getAccountId())
                .orElseThrow(() -> new RuntimeException("Account not found"));

        BigDecimal balanceAfter = accountJdbcRepository.getBalance(account.getAccountId()).add(request.getAmount());
        // Update receiver (account associated with session)
        accountJdbcRepository.incrementBalance(account.getAccountId(), request.getAmount());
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

        // Attempt to claim idempotency key atomically
        IdempotencyRecord transferPlaceholder = IdempotencyRecord.builder()
                .idempotencyKey(idempotencyKey)
                .atmId(request.getAtmId())
                .sessionId(session.getSessionId())
                .status("IN_PROGRESS")
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        boolean transferClaimed = idempotencyRepository.claimIfAbsent(transferPlaceholder);
        if (!transferClaimed) {
            Optional<IdempotencyRecord> existing = idempotencyRepository.findByAtmIdAndKey(request.getAtmId(),
                    idempotencyKey);
            if (existing.isPresent()) {
                if ("SUCCESS".equals(existing.get().getStatus())) {
                    log.info("Idempotent request detected, returning cached response");
                    return deserializeResponse(existing.get().getResponse(), TransferResponse.class);
                } else {
                    throw new RuntimeException("REQUEST_IN_PROGRESS");
                }
            }
            throw new RuntimeException("IDEMPOTENCY_CLAIM_FAILED");
        }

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
            idempotencyJdbcRepository.markSuccess(atmId, idempotencyKey, txnId, responseJson,
                    LocalDateTime.now().plusHours(24));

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
                            } catch (Exception e) {
                                // Log but do not interrupt; DB remains authoritative.
                                log.error("Failed to publish idempotency record to Redis after commit", e);
                            }
                        }
                    });
        } catch (Exception e) {
            log.error("Error storing idempotency record", e);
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
}
