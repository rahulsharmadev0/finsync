package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.model.Transaction;
import com.finsync.bankingsystem.gateway.dto.common.PaginatedResponse;
import com.finsync.bankingsystem.gateway.dto.transaction.TransactionSearchRequest;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC-based implementation of custom transaction repository.
 * 
 * Handles complex transaction queries that require dynamic SQL construction,
 * keeping this persistence logic out of the service layer.
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class TransactionJdbcRepository implements TransactionRepositoryCustom {
    
    private final JdbcTemplate jdbcTemplate;
    
    @Override
    public List<Transaction> findByAccount(String accountId, int limit) {
        String sql = """
            SELECT * FROM transaction 
            WHERE sender_account_id = ? OR receiver_account_id = ? 
            ORDER BY created_at DESC 
            LIMIT ?
        """;
        
        log.debug("Finding transactions for account: {} with limit: {}", accountId, limit);
        
        return jdbcTemplate.query(sql, new TransactionRowMapper(), accountId, accountId, limit);
    }
    
    @Override
    public PaginatedResponse<Transaction> searchTransactions(TransactionSearchRequest searchRequest) {
        log.debug("Searching transactions with criteria: {}", searchRequest);
        
        // Build dynamic query
        StringBuilder countSql = new StringBuilder("SELECT COUNT(*) FROM transaction WHERE 1=1");
        StringBuilder sql = new StringBuilder("SELECT * FROM transaction WHERE 1=1");
        List<Object> params = new ArrayList<>();
        
        // Apply filters
        applySearchFilters(sql, countSql, params, searchRequest);
        
        // Get total count
        Long totalRecords = jdbcTemplate.queryForObject(countSql.toString(), Long.class, params.toArray());
        if (totalRecords == null) {
            totalRecords = 0L;
        }
        
        // Calculate total pages
        int totalPages = (int) Math.ceil((double) totalRecords / searchRequest.getSize());
        
        // Add ordering and pagination
        sql.append(" ORDER BY created_at DESC");
        int offset = searchRequest.getPage() * searchRequest.getSize();
        sql.append(" LIMIT ? OFFSET ?");
        params.add(searchRequest.getSize());
        params.add(offset);
        
        log.debug("Executing query: {} with params: {}", sql, params);
        
        // Execute query
        List<Transaction> transactions = jdbcTemplate.query(
                sql.toString(),
                new TransactionRowMapper(),
                params.toArray()
        );
        
        log.debug("Found {} transactions out of {} total", transactions.size(), totalRecords);
        
        // Build paginated response
        return PaginatedResponse.<Transaction>builder()
                .data(transactions)
                .totalRecords(totalRecords)
                .page(searchRequest.getPage())
                .pageSize(searchRequest.getSize())
                .totalPages(totalPages)
                .build();
    }
    
    @Override
    public PaginatedResponse<Transaction> findByAccountWithFilters(
            String accountId,
            Transaction.TransactionType transactionType,
            Transaction.TransactionStatus transactionStatus,
            Transaction.ChannelType channelType,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            LocalDateTime startDate,
            LocalDateTime endDate,
            int page,
            int size) {
        
        log.debug("Finding transactions for account: {} with filters", accountId);
        
        // Build dynamic query
        StringBuilder countSql = new StringBuilder(
                "SELECT COUNT(*) FROM transaction WHERE (sender_account_id = ? OR receiver_account_id = ?)");
        StringBuilder sql = new StringBuilder(
                "SELECT * FROM transaction WHERE (sender_account_id = ? OR receiver_account_id = ?)");
        List<Object> params = new ArrayList<>();
        params.add(accountId);
        params.add(accountId);
        
        // Apply filters
        applyFilters(sql, countSql, params, transactionType, transactionStatus, channelType,
                minAmount, maxAmount, startDate, endDate);
        
        // Get total count
        Long totalRecords = jdbcTemplate.queryForObject(countSql.toString(), Long.class, params.toArray());
        if (totalRecords == null) {
            totalRecords = 0L;
        }
        
        // Calculate total pages
        int totalPages = (int) Math.ceil((double) totalRecords / size);
        
        // Add ordering and pagination
        sql.append(" ORDER BY created_at DESC");
        int offset = page * size;
        sql.append(" LIMIT ? OFFSET ?");
        params.add(size);
        params.add(offset);
        
        log.debug("Executing query: {} with params: {}", sql, params);
        
        // Execute query
        List<Transaction> transactions = jdbcTemplate.query(
                sql.toString(),
                new TransactionRowMapper(),
                params.toArray()
        );
        
        log.debug("Found {} transactions out of {} total for account: {}", 
                transactions.size(), totalRecords, accountId);
        
        // Build paginated response
        return PaginatedResponse.<Transaction>builder()
                .data(transactions)
                .totalRecords(totalRecords)
                .page(page)
                .pageSize(size)
                .totalPages(totalPages)
                .build();
    }
    
    // ========== Private Helper Methods ==========
    
    /**
     * Apply search filters to SQL queries.
     */
    private void applySearchFilters(
            StringBuilder sql,
            StringBuilder countSql,
            List<Object> params,
            TransactionSearchRequest searchRequest) {
        
        // Account ID filter
        if (searchRequest.getAccountId() != null && !searchRequest.getAccountId().isBlank()) {
            sql.append(" AND (sender_account_id = ? OR receiver_account_id = ?)");
            countSql.append(" AND (sender_account_id = ? OR receiver_account_id = ?)");
            params.add(searchRequest.getAccountId());
            params.add(searchRequest.getAccountId());
        }
        
        // Transaction type filter
        if (searchRequest.getTransactionType() != null) {
            sql.append(" AND transaction_type = ?");
            countSql.append(" AND transaction_type = ?");
            params.add(searchRequest.getTransactionType().name());
        }
        
        // Transaction status filter
        if (searchRequest.getTransactionStatus() != null) {
            sql.append(" AND transaction_status = ?");
            countSql.append(" AND transaction_status = ?");
            params.add(searchRequest.getTransactionStatus().name());
        }
        
        // Channel type filter
        if (searchRequest.getChannelType() != null) {
            sql.append(" AND channel_type = ?");
            countSql.append(" AND channel_type = ?");
            params.add(searchRequest.getChannelType().name());
        }
        
        // Currency filter
        if (searchRequest.getCurrency() != null && !searchRequest.getCurrency().isBlank()) {
            sql.append(" AND currency = ?");
            countSql.append(" AND currency = ?");
            params.add(searchRequest.getCurrency());
        }
        
        // Amount range filters
        if (searchRequest.getMinAmount() != null) {
            sql.append(" AND amount >= ?");
            countSql.append(" AND amount >= ?");
            params.add(searchRequest.getMinAmount());
        }
        
        if (searchRequest.getMaxAmount() != null) {
            sql.append(" AND amount <= ?");
            countSql.append(" AND amount <= ?");
            params.add(searchRequest.getMaxAmount());
        }
        
        // Date range filters
        if (searchRequest.getStartDate() != null) {
            sql.append(" AND created_at >= ?");
            countSql.append(" AND created_at >= ?");
            params.add(searchRequest.getStartDate());
        }
        
        if (searchRequest.getEndDate() != null) {
            sql.append(" AND created_at <= ?");
            countSql.append(" AND created_at <= ?");
            params.add(searchRequest.getEndDate());
        }
    }
    
    /**
     * Apply filters for account-specific queries.
     */
    private void applyFilters(
            StringBuilder sql,
            StringBuilder countSql,
            List<Object> params,
            Transaction.TransactionType transactionType,
            Transaction.TransactionStatus transactionStatus,
            Transaction.ChannelType channelType,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            LocalDateTime startDate,
            LocalDateTime endDate) {
        
        // Transaction type filter
        if (transactionType != null) {
            sql.append(" AND transaction_type = ?");
            countSql.append(" AND transaction_type = ?");
            params.add(transactionType.name());
        }
        
        // Transaction status filter
        if (transactionStatus != null) {
            sql.append(" AND transaction_status = ?");
            countSql.append(" AND transaction_status = ?");
            params.add(transactionStatus.name());
        }
        
        // Channel type filter
        if (channelType != null) {
            sql.append(" AND channel_type = ?");
            countSql.append(" AND channel_type = ?");
            params.add(channelType.name());
        }
        
        // Minimum amount filter
        if (minAmount != null) {
            sql.append(" AND amount >= ?");
            countSql.append(" AND amount >= ?");
            params.add(minAmount);
        }
        
        // Maximum amount filter
        if (maxAmount != null) {
            sql.append(" AND amount <= ?");
            countSql.append(" AND amount <= ?");
            params.add(maxAmount);
        }
        
        // Start date filter
        if (startDate != null) {
            sql.append(" AND created_at >= ?");
            countSql.append(" AND created_at >= ?");
            params.add(startDate);
        }
        
        // End date filter
        if (endDate != null) {
            sql.append(" AND created_at <= ?");
            countSql.append(" AND created_at <= ?");
            params.add(endDate);
        }
    }
    
    /**
     * RowMapper for Transaction entity.
     * Maps database ResultSet to Transaction domain object.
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
