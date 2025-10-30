package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.Transaction;
import com.finsync.bankingsystem.gateway.domain.repository.TransactionRepository;
import com.finsync.bankingsystem.gateway.dto.transaction.TransactionResponse;
import com.finsync.bankingsystem.gateway.dto.transaction.TransactionSearchRequest;
import com.finsync.bankingsystem.gateway.dto.transaction.TransactionStatusResponse;
import com.finsync.bankingsystem.gateway.exception.TransactionException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for transaction operations.
 * Handles transaction retrieval, search, and status checks.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {
    
    private final TransactionRepository transactionRepository;
    private final JdbcTemplate jdbcTemplate;
    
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
        
        // Get transactions where account is sender or receiver
        List<Transaction> transactions = findTransactionsByAccount(accountId, 50);
        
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
     * Search transactions with multiple filters.
     * 
     * @param searchRequest Search criteria
     * @return List of matching transactions
     * @throws TransactionException if search criteria is invalid
     */
    @Transactional(readOnly = true)
    public List<TransactionResponse> searchTransactions(TransactionSearchRequest searchRequest) {
        log.info("Searching transactions with criteria: {}", searchRequest);
        
        // Validate search criteria
        validateSearchRequest(searchRequest);
        
        // Build dynamic query
        StringBuilder sql = new StringBuilder("SELECT * FROM transaction WHERE 1=1");
        List<Object> params = new ArrayList<>();
        
        // Apply filters
        if (searchRequest.getAccountId() != null && !searchRequest.getAccountId().isBlank()) {
            sql.append(" AND (sender_account_id = ? OR receiver_account_id = ?)");
            params.add(searchRequest.getAccountId());
            params.add(searchRequest.getAccountId());
        }
        
        if (searchRequest.getTransactionType() != null) {
            sql.append(" AND transaction_type = ?");
            params.add(searchRequest.getTransactionType().name());
        }
        
        if (searchRequest.getTransactionStatus() != null) {
            sql.append(" AND transaction_status = ?");
            params.add(searchRequest.getTransactionStatus().name());
        }
        
        if (searchRequest.getChannelType() != null) {
            sql.append(" AND channel_type = ?");
            params.add(searchRequest.getChannelType().name());
        }
        
        if (searchRequest.getCurrency() != null && !searchRequest.getCurrency().isBlank()) {
            sql.append(" AND currency = ?");
            params.add(searchRequest.getCurrency());
        }
        
        if (searchRequest.getMinAmount() != null) {
            sql.append(" AND amount >= ?");
            params.add(searchRequest.getMinAmount());
        }
        
        if (searchRequest.getMaxAmount() != null) {
            sql.append(" AND amount <= ?");
            params.add(searchRequest.getMaxAmount());
        }
        
        if (searchRequest.getStartDate() != null) {
            sql.append(" AND created_at >= ?");
            params.add(searchRequest.getStartDate());
        }
        
        if (searchRequest.getEndDate() != null) {
            sql.append(" AND created_at <= ?");
            params.add(searchRequest.getEndDate());
        }
        
        // Add ordering and pagination
        sql.append(" ORDER BY created_at DESC");
        
        int offset = searchRequest.getPage() * searchRequest.getSize();
        sql.append(" LIMIT ? OFFSET ?");
        params.add(searchRequest.getSize());
        params.add(offset);
        
        log.debug("Executing search query: {} with params: {}", sql, params);
        
        try {
            List<Transaction> transactions = jdbcTemplate.query(
                    sql.toString(),
                    new TransactionRowMapper(),
                    params.toArray()
            );
            
            log.info("Found {} transactions matching search criteria", transactions.size());
            
            return transactions.stream()
                    .map(TransactionResponse::fromEntity)
                    .toList();
                    
        } catch (Exception e) {
            log.error("Error executing transaction search query", e);
            throw new RuntimeException(TransactionException.SEARCH_QUERY_FAILED.getMessage(), e);
        }
    }
    
    /**
     * Find transactions by account (sender or receiver).
     */
    private List<Transaction> findTransactionsByAccount(String accountId, int limit) {
        String sql = """
            SELECT * FROM transaction 
            WHERE sender_account_id = ? OR receiver_account_id = ? 
            ORDER BY created_at DESC 
            LIMIT ?
        """;
        
        return jdbcTemplate.query(sql, new TransactionRowMapper(), accountId, accountId, limit);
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
     * RowMapper for Transaction entity.
     */
    private static class TransactionRowMapper implements RowMapper<Transaction> {
        @Override
        public Transaction mapRow(ResultSet rs, int rowNum) throws SQLException {
            return Transaction.builder()
                    .transactionId(rs.getString("transaction_id"))
                    .senderAccountId(rs.getString("sender_account_id"))
                    .receiverAccountId(rs.getString("receiver_account_id"))
                    .transactionType(Transaction.TransactionType.valueOf(rs.getString("transaction_type")))
                    .amount(rs.getBigDecimal("amount"))
                    .currency(rs.getString("currency"))
                    .channelType(Transaction.ChannelType.valueOf(rs.getString("channel_type")))
                    .channelId(rs.getString("channel_id"))
                    .transactionStatus(Transaction.TransactionStatus.valueOf(rs.getString("transaction_status")))
                    .geoLocation(rs.getString("geo_location"))
                    .ipAddress(rs.getString("ip_address"))
                    .deviceId(rs.getString("device_id"))
                    .senderBalanceBefore(getBigDecimalOrNull(rs, "sender_balance_before"))
                    .senderBalanceAfter(getBigDecimalOrNull(rs, "sender_balance_after"))
                    .receiverBalanceBefore(getBigDecimalOrNull(rs, "receiver_balance_before"))
                    .receiverBalanceAfter(getBigDecimalOrNull(rs, "receiver_balance_after"))
                    .remarks(rs.getString("remarks"))
                    .createdAt(rs.getTimestamp("created_at").toLocalDateTime())
                    .updatedAt(rs.getTimestamp("updated_at") != null ? 
                            rs.getTimestamp("updated_at").toLocalDateTime() : null)
                    .build();
        }
        
        private static BigDecimal getBigDecimalOrNull(ResultSet rs, String columnName) throws SQLException {
            BigDecimal value = rs.getBigDecimal(columnName);
            return rs.wasNull() ? null : value;
        }
    }
}
