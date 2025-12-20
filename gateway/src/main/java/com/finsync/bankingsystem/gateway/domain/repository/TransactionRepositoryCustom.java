package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import com.finsync.bankingsystem.gateway.core.dto.PaginatedResponse;
import com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionSearchRequestDto;

import java.util.List;

/**
 * Custom repository interface for complex transaction queries.
 * 
 * This interface defines methods that require dynamic SQL construction
 * or complex query logic that cannot be handled by Spring Data's
 * method name derivation.
 * 
 * Implementation: {@link TransactionJdbcRepository}
 */
public interface TransactionRepositoryCustom {
    
    /**
     * Find transactions by account ID (as sender or receiver).
     * 
     * @param accountId Account ID
     * @param limit Maximum number of transactions to return
     * @return List of transactions
     */
    List<Transaction> findByAccount(String accountId, int limit);
    
    /**
     * Search transactions with multiple filter criteria and pagination.
     * 
     * Supports filtering by:
     * - Account ID (sender or receiver)
     * - Transaction type
     * - Transaction status
     * - Channel type
     * - Currency
     * - Amount range (min/max)
     * - Date range (start/end)
     * 
     * Results are ordered by creation date descending (most recent first).
     * 
     * @param searchRequest Search criteria and pagination parameters
     * @return Paginated transaction results
     */
    PaginatedResponse<Transaction> searchTransactions(TransactionSearchRequestDto searchRequest);
    
    /**
     * Find transactions for a specific account with filters and pagination.
     * 
     * Similar to searchTransactions but specifically for card/account queries.
     * 
     * @param accountId Account ID
     * @param transactionType Filter by transaction type (optional)
     * @param transactionStatus Filter by status (optional)
     * @param channelType Filter by channel (optional)
     * @param minAmount Minimum amount (optional)
     * @param maxAmount Maximum amount (optional)
     * @param startDate Start date (optional)
     * @param endDate End date (optional)
     * @param page Page number (0-based)
     * @param size Page size
     * @return Paginated transaction results
     */
    PaginatedResponse<Transaction> findByAccountWithFilters(
            String accountId,
            Transaction.TransactionType transactionType,
            Transaction.TransactionStatus transactionStatus,
            Transaction.ChannelType channelType,
            java.math.BigDecimal minAmount,
            java.math.BigDecimal maxAmount,
            java.time.LocalDateTime startDate,
            java.time.LocalDateTime endDate,
            int page,
            int size
    );
}
