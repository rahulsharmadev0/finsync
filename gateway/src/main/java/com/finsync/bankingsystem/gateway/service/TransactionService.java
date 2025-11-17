package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.Transaction;
import com.finsync.bankingsystem.gateway.domain.repository.TransactionRepository;
import com.finsync.bankingsystem.gateway.domain.utils.DataModelValidator;
import com.finsync.bankingsystem.gateway.dto.transaction.TransactionResponse;
import com.finsync.bankingsystem.gateway.dto.transaction.TransactionSearchRequest;
import com.finsync.bankingsystem.gateway.dto.transaction.TransactionStatusResponse;
import com.finsync.bankingsystem.gateway.exception.TransactionException;

import com.rahulsharmadev.validatorsuite.core.ValidationResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.time.LocalDateTime;
import java.util.UUID;

import com.finsync.bankingsystem.gateway.domain.repository.AccountJdbcRepository;
import com.finsync.bankingsystem.gateway.domain.repository.AccountRepository;
import com.finsync.bankingsystem.gateway.domain.model.Account;
import com.finsync.bankingsystem.gateway.domain.model.Transaction;

/**
 * Service for transaction operations.
 * Handles transaction retrieval, search, and status checks.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {
    
    private final TransactionRepository transactionRepository;
    private final com.finsync.bankingsystem.gateway.domain.repository.TransactionRepositoryCustom transactionRepositoryCustom;
    private final AccountJdbcRepository accountJdbcRepository;
    private final AccountRepository accountRepository;
    



    /**
     * Get transaction by ID.
     * 
     * @param transactionId Transaction ID
     * @return Transaction details
     * @throws TransactionException if transaction not found
     */
    @Transactional(readOnly = true)
    public TransactionResponse getTransactionById(String transactionId) {
        log.info("Fetching transaction: {}", transactionId);
        
        if (transactionId == null || transactionId.isBlank()) {
            throw new RuntimeException(TransactionException.INVALID_TRANSACTION_ID.getMessage());
        }
        
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new RuntimeException(TransactionException.TRANSACTION_NOT_FOUND.getMessage()));
        
        log.info("Transaction found: {} with status: {}", transactionId, transaction.getTransactionStatus());
        
        return TransactionResponse.fromEntity(transaction);
    }
    
    /**
     * Get transaction status by ID.
     * 
     * @param transactionId Transaction ID
     * @return Transaction status details
     * @throws TransactionException if transaction not found
     */
    @Transactional(readOnly = true)
    public TransactionStatusResponse getTransactionStatus(String transactionId) {
        log.info("Fetching transaction status: {}", transactionId);
        
        if (transactionId == null || transactionId.isBlank()) {
            throw new RuntimeException(TransactionException.INVALID_TRANSACTION_ID.getMessage());
        }
        
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new RuntimeException(TransactionException.TRANSACTION_NOT_FOUND.getMessage()));
        
        log.info("Transaction status: {} is {}", transactionId, transaction.getTransactionStatus());
        
        return TransactionStatusResponse.fromEntity(transaction);
    }
    
    /**
     * Get transaction history for an account.
     * Returns the last 50 transactions by default.
     * 
     * @param accountId Account ID
     * @return List of transactions
     */
    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactionHistory(String accountId) {
        log.info("Fetching transaction history for account: {}", accountId);
        
        if (accountId == null || accountId.isBlank()) {
            throw new RuntimeException("Account ID is required");
        }
        
        // Delegate to custom repository for data access
        List<Transaction> transactions = transactionRepositoryCustom.findByAccount(accountId, 50);
        
        if (transactions.isEmpty()) {
            log.warn("No transactions found for account: {}", accountId);
        } else {
            log.info("Found {} transactions for account: {}", transactions.size(), accountId);
        }
        
        return transactions.stream()
                .map(TransactionResponse::fromEntity)
                .toList();
    }
    
    /**
     * Search transactions with multiple filters and pagination.
     * 
     * @param searchRequest Search criteria
     * @return Paginated response with matching transactions
     * @throws TransactionException if search criteria is invalid
     */
    @Transactional(readOnly = true)
    public com.finsync.bankingsystem.gateway.dto.common.PaginatedResponse<TransactionResponse> searchTransactions(
            TransactionSearchRequest searchRequest) {
        log.info("Searching transactions with criteria: {}", searchRequest);
        
        // Validate search criteria
        validateSearchRequest(searchRequest);
        
        // Delegate to custom repository for complex query
        com.finsync.bankingsystem.gateway.dto.common.PaginatedResponse<Transaction> paginatedResult = 
                transactionRepositoryCustom.searchTransactions(searchRequest);
        
        // Convert to DTOs
        List<TransactionResponse> responses = paginatedResult.getData().stream()
                .map(TransactionResponse::fromEntity)
                .toList();
        
        log.info("Found {} transactions out of {} total matching search criteria", 
                responses.size(), paginatedResult.getTotalRecords());
        
        // Return strongly-typed paginated response
        return com.finsync.bankingsystem.gateway.dto.common.PaginatedResponse.<TransactionResponse>builder()
                .data(responses)
                .totalRecords(paginatedResult.getTotalRecords())
                .page(paginatedResult.getPage())
                .pageSize(paginatedResult.getPageSize())
                .totalPages(paginatedResult.getTotalPages())
                .build();
    }
    
    /**
     * Validate search request parameters.
     */
    private void validateSearchRequest(TransactionSearchRequest request) {
        // Validate page size
        if (request.getSize() != null && (request.getSize() < 1 || request.getSize() > 100)) {
            throw new RuntimeException(TransactionException.INVALID_PAGE_SIZE.getMessage());
        }
        
        // Validate page number
        if (request.getPage() != null && request.getPage() < 0) {
            throw new RuntimeException(TransactionException.INVALID_PAGE_NUMBER.getMessage());
        }
        
        // Validate date range
        if (request.getStartDate() != null && request.getEndDate() != null) {
            if (request.getStartDate().isAfter(request.getEndDate())) {
                throw new RuntimeException(TransactionException.INVALID_DATE_RANGE.getMessage());
            }
            
            // Check if date range exceeds 1 year
            long daysBetween = ChronoUnit.DAYS.between(request.getStartDate(), request.getEndDate());
            if (daysBetween > 365) {
                throw new RuntimeException(TransactionException.DATE_RANGE_TOO_LARGE.getMessage());
            }
        }
        
        // Validate amount range
        if (request.getMinAmount() != null && request.getMaxAmount() != null) {
            if (request.getMinAmount().compareTo(request.getMaxAmount()) > 0) {
                throw new RuntimeException(TransactionException.INVALID_AMOUNT_RANGE.getMessage());
            }
        }
    }

    /**
     * Create and persist a debit transaction (withdrawal-like) and update account balance atomically.
     * Returns the created TransactionResponse.
     */
    @Transactional
    public TransactionResponse createDebitTransaction(String accountId, BigDecimal amount, String currency,
            Transaction.ChannelType channelType, String channelId, String remarks) {
        log.info("Creating debit transaction: accountId={}, amount={}, channel={}, channelId={}", accountId, amount, channelType, channelId);

        if (accountId == null || accountId.isBlank()) {
            throw new RuntimeException("Account ID is required for debit");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("Amount must be positive");
        }

        // Atomically decrement balance
        boolean updated = accountJdbcRepository.decrementBalanceIfSufficient(accountId, amount);
        if (!updated) {
            throw new RuntimeException("Insufficient balance");
        }

        // Read balances
        BigDecimal balanceAfter = accountJdbcRepository.getBalance(accountId);
        BigDecimal balanceBefore = balanceAfter.add(amount);

        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new RuntimeException("Account not found"));

        // Build transaction entity
        String txnId = "TXN-" + UUID.randomUUID().toString();
        Transaction txn = Transaction.builder()
                .transactionId(txnId)
                .senderAccountId(accountId)
                .transactionType(Transaction.TransactionType.DEBIT)
                .amount(amount)
                .currency(currency != null ? currency : account.getCurrency())
                .channelType(channelType)
                .channelId(channelId)
                .transactionStatus(Transaction.TransactionStatus.APPROVED)
                .senderBalanceBefore(balanceBefore)
                .senderBalanceAfter(balanceAfter)
                .remarks(remarks)
                .createdAt(LocalDateTime.now())
                .build();

        transactionRepository.save(txn);

        return TransactionResponse.fromEntity(txn);
    }

    /**
     * Create and persist a credit transaction (deposit-like) and update account balance atomically.
     */
    @Transactional
    public TransactionResponse createCreditTransaction(String accountId, BigDecimal amount, String currency,
            Transaction.ChannelType channelType, String channelId, String remarks) {
        log.info("Creating credit transaction: accountId={}, amount={}, channel={}, channelId={}", accountId, amount, channelType, channelId);

        if (accountId == null || accountId.isBlank()) {
            throw new RuntimeException("Account ID is required for credit");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("Amount must be positive");
        }

        // Atomically increment balance
        accountJdbcRepository.incrementBalance(accountId, amount);

        BigDecimal balanceAfter = accountJdbcRepository.getBalance(accountId);
        BigDecimal balanceBefore = balanceAfter.subtract(amount);

        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new RuntimeException("Account not found"));

        String txnId = "TXN-" + UUID.randomUUID().toString();
        Transaction txn = Transaction.builder()
                .transactionId(txnId)
                .receiverAccountId(accountId)
                .transactionType(Transaction.TransactionType.CREDIT)
                .amount(amount)
                .currency(currency != null ? currency : account.getCurrency())
                .channelType(channelType)
                .channelId(channelId)
                .transactionStatus(Transaction.TransactionStatus.APPROVED)
                .receiverBalanceBefore(balanceBefore)
                .receiverBalanceAfter(balanceAfter)
                .remarks(remarks)
                .createdAt(LocalDateTime.now())
                .build();

        transactionRepository.save(txn);

        return TransactionResponse.fromEntity(txn);
    }
    
}
