package com.finsync.bsync_atm.domain.dao;

import com.finsync.bsync_atm.domain.enums.TransactionType;
import com.finsync.bsync_atm.domain.model.CassetteTransaction;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.util.List;

/**
 * Data Access Object for Cassette Transactions.
 * Singleton-scoped (stateless, thread-safe).
 * 
 * Provides append-only logging for cassette transactions.
 * No UPDATE or DELETE operations (immutable audit log).
 */
@Repository
public class CassetteTransactionDao {

    private JdbcTemplate jdbcTemplate;

    /** No-arg constructor for Spring XML bean instantiation */
    public CassetteTransactionDao() {
    }

    @Autowired
    public CassetteTransactionDao(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /** Setter for Spring XML property injection */
    public void setDataSource(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /**
     * Row mapper for CassetteTransaction
     */
    private static final RowMapper<CassetteTransaction> ROW_MAPPER = (rs, rowNum) -> CassetteTransaction.builder()
            .id(rs.getLong("id"))
            .atmId(rs.getString("atm_id"))
            .cassetteId(rs.getLong("cassette_id"))
            .denomination(rs.getInt("denomination"))
            .transactionType(TransactionType.valueOf(rs.getString("transaction_type")))
            .noteCount(rs.getInt("note_count"))
            .previousCount(rs.getInt("previous_count"))
            .newCount(rs.getInt("new_count"))
            .referenceId(rs.getString("reference_id"))
            .engineerId(rs.getString("engineer_id"))
            .reason(rs.getString("reason"))
            .createdAt(rs.getTimestamp("created_at").toLocalDateTime())
            .build();

    /**
     * Append transaction to audit log (calls stored procedure)
     */
    public Long appendTransaction(String atmId, Long cassetteId, int denomination,
            TransactionType type, int noteCount,
            int previousCount, int newCount,
            String referenceId, String engineerId, String reason) {

        String sql = "CALL usp_append_cassette_transaction(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, " +
                "@transaction_id, @result, @message)";

        jdbcTemplate.update(sql, atmId, cassetteId, denomination, type.name(),
                noteCount, previousCount, newCount, referenceId, engineerId, reason);

        Long transactionId = jdbcTemplate.queryForObject("SELECT @transaction_id", Long.class);
        Integer result = jdbcTemplate.queryForObject("SELECT @result", Integer.class);

        if (result != null && result != 0) {
            String message = jdbcTemplate.queryForObject("SELECT @message", String.class);
            throw new RuntimeException("Failed to append transaction: " + message);
        }

        return transactionId;
    }

    /**
     * Find transactions by ATM ID (with pagination)
     */
    public List<CassetteTransaction> findByAtmId(String atmId, int limit, int offset) {
        String sql = "SELECT * FROM cassette_transaction WHERE atm_id = ? " +
                "ORDER BY created_at DESC LIMIT ? OFFSET ?";
        return jdbcTemplate.query(sql, ROW_MAPPER, atmId, limit, offset);
    }

    /**
     * Find transactions by reference ID (Gateway transaction link)
     */
    public List<CassetteTransaction> findByReferenceId(String referenceId) {
        String sql = "SELECT * FROM cassette_transaction WHERE reference_id = ? " +
                "ORDER BY created_at DESC";
        return jdbcTemplate.query(sql, ROW_MAPPER, referenceId);
    }

    /**
     * Find transactions by type
     */
    public List<CassetteTransaction> findByType(String atmId, TransactionType type, int limit) {
        String sql = "SELECT * FROM cassette_transaction WHERE atm_id = ? AND transaction_type = ? " +
                "ORDER BY created_at DESC LIMIT ?";
        return jdbcTemplate.query(sql, ROW_MAPPER, atmId, type.name(), limit);
    }

    /**
     * Get transaction count for ATM
     */
    public long countByAtmId(String atmId) {
        String sql = "SELECT COUNT(*) FROM cassette_transaction WHERE atm_id = ?";
        Long count = jdbcTemplate.queryForObject(sql, Long.class, atmId);
        return count != null ? count : 0L;
    }
}
