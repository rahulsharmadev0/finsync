package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.*;
import com.finsync.bankingsystem.gateway.domain.repository.*;
import com.finsync.bankingsystem.gateway.dto.BalanceResponse;
import com.finsync.bankingsystem.gateway.dto.DepositDto.*;
import com.finsync.bankingsystem.gateway.dto.TransferDto.*;
import com.finsync.bankingsystem.gateway.dto.WithdrawDto.*;
import com.finsync.bankingsystem.gateway.repository.IdempotencyRepository;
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
    private final TransactionRepository transactionRepository;
    private final AtmRepository atmRepository;
    private final AtmAuthService atmAuthService;
    private final IdempotencyRepository idempotencyRepository;
    private final ObjectMapper objectMapper;
    
    /**
     * Process cash withdrawal with idempotency.
     */
    @Transactional
    public WithdrawResponse withdraw(WithdrawRequest request, String idempotencyKey) {
        log.info("Withdraw request: sessionToken={}, atmId={}, amount={}, idempotencyKey={}", 
            request.getSessionToken(), request.getAtmId(), request.getAmount(), idempotencyKey);
        
        // Check idempotency
        Optional<IdempotencyRecord> existingRecord = idempotencyRepository
            .findByAtmIdAndKey(request.getAtmId(), idempotencyKey);
        
        if (existingRecord.isPresent()) {
            log.info("Idempotent request detected, returning cached response");
            return deserializeResponse(existingRecord.get().getResponse(), WithdrawResponse.class);
        }
        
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
        
        // Get account
        Account account = accountRepository.findById(session.getAccountId())
            .orElseThrow(() -> new RuntimeException("Account not found"));
        
        // Check sufficient balance
        BigDecimal availableBalance = account.getBalance().subtract(account.getHoldAmount());
        if (availableBalance.compareTo(request.getAmount()) < 0) {
            throw new RuntimeException("Insufficient balance");
        }
        
        // Calculate balances
        BigDecimal balanceBefore = account.getBalance();
        BigDecimal balanceAfter = balanceBefore.subtract(request.getAmount());
        
        // Update account balance
        account.setBalance(balanceAfter);
        account.setUpdatedAt(LocalDateTime.now());
        accountRepository.save(account);
        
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
        
        // Store idempotency record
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
        
        // Check idempotency
        Optional<IdempotencyRecord> existingRecord = idempotencyRepository
            .findByAtmIdAndKey(request.getAtmId(), idempotencyKey);
        
        if (existingRecord.isPresent()) {
            log.info("Idempotent request detected, returning cached response");
            return deserializeResponse(existingRecord.get().getResponse(), DepositResponse.class);
        }
        
        // Validate session
        AtmSession session = atmAuthService.validateSession(request.getSessionToken(), request.getAtmId());
        
        // Validate ATM
        Atm atm = atmRepository.findById(request.getAtmId())
            .orElseThrow(() -> new RuntimeException("ATM not found"));
        
        if (!Boolean.TRUE.equals(atm.getCashDepositEnabled())) {
            throw new RuntimeException("Cash deposit not enabled on this ATM");
        }
        
        // Get account
        Account account = accountRepository.findById(session.getAccountId())
            .orElseThrow(() -> new RuntimeException("Account not found"));
        
        // Calculate balances
        BigDecimal balanceBefore = account.getBalance();
        BigDecimal balanceAfter = balanceBefore.add(request.getAmount());
        
        // Update account balance
        account.setBalance(balanceAfter);
        account.setUpdatedAt(LocalDateTime.now());
        accountRepository.save(account);
        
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
        
        // Check idempotency
        Optional<IdempotencyRecord> existingRecord = idempotencyRepository
            .findByAtmIdAndKey(request.getAtmId(), idempotencyKey);
        
        if (existingRecord.isPresent()) {
            log.info("Idempotent request detected, returning cached response");
            return deserializeResponse(existingRecord.get().getResponse(), TransferResponse.class);
        }
        
        // Validate session
        AtmSession session = atmAuthService.validateSession(request.getSessionToken(), request.getAtmId());
        
        // Get sender account
        Account senderAccount = accountRepository.findById(session.getAccountId())
            .orElseThrow(() -> new RuntimeException("Sender account not found"));
        
        // Get receiver account
        Account receiverAccount = accountRepository.findByAccountNumber(request.getToAccountNumber())
            .orElseThrow(() -> new RuntimeException("Receiver account not found"));
        
        // Check if trying to transfer to same account
        if (senderAccount.getAccountId().equals(receiverAccount.getAccountId())) {
            throw new RuntimeException("Cannot transfer to the same account");
        }
        
        // Check sufficient balance
        BigDecimal availableBalance = senderAccount.getBalance().subtract(senderAccount.getHoldAmount());
        if (availableBalance.compareTo(request.getAmount()) < 0) {
            throw new RuntimeException("Insufficient balance");
        }
        
        // Calculate balances
        BigDecimal senderBalanceBefore = senderAccount.getBalance();
        BigDecimal senderBalanceAfter = senderBalanceBefore.subtract(request.getAmount());
        BigDecimal receiverBalanceBefore = receiverAccount.getBalance();
        BigDecimal receiverBalanceAfter = receiverBalanceBefore.add(request.getAmount());
        
        // Update sender account
        senderAccount.setBalance(senderBalanceAfter);
        senderAccount.setUpdatedAt(LocalDateTime.now());
        accountRepository.save(senderAccount);
        
        // Update receiver account
        receiverAccount.setBalance(receiverBalanceAfter);
        receiverAccount.setUpdatedAt(LocalDateTime.now());
        accountRepository.save(receiverAccount);
        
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
            IdempotencyRecord record = IdempotencyRecord.builder()
                .idempotencyKey(idempotencyKey)
                .atmId(atmId)
                .sessionId(sessionId)
                .transactionId(txnId)
                .status("SUCCESS")
                .response(objectMapper.writeValueAsString(response))
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();
            
            idempotencyRepository.save(record);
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
