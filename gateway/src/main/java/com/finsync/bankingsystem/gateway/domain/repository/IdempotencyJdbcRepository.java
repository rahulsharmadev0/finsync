package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.entity.IdempotencyRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * JDBC-backed idempotency repository to persist idempotency records inside DB
 * transactions.
 */
@Repository
@RequiredArgsConstructor
public class IdempotencyJdbcRepository {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<IdempotencyRecord> ROW_MAPPER = new RowMapper<>() {
        @Override
        public IdempotencyRecord mapRow(@org.springframework.lang.NonNull ResultSet rs, int rowNum)
                throws SQLException {
            IdempotencyRecord r = new IdempotencyRecord();
            r.setAtmId(rs.getString("atm_id"));
            r.setIdempotencyKey(rs.getString("idempotency_key"));
            r.setSessionId(rs.getString("session_id"));
            r.setTransactionId(rs.getString("transaction_id"));
            // Map stored status string to enum value
            String statusStr = rs.getString("status");
            if (statusStr != null && !statusStr.isEmpty()) {
                try {
                    r.setStatus(IdempotencyRecord.IdempotencyRecordStatus.valueOf(statusStr));
                } catch (IllegalArgumentException ex) {
                    // Unknown status in DB - default to FAILED for safety
                    r.setStatus(IdempotencyRecord.IdempotencyRecordStatus.FAILED);
                }
            }
            r.setResponse(rs.getString("response"));
            java.sql.Timestamp createdTs = rs.getTimestamp("created_at");
            if (createdTs != null)
                r.setCreatedAt(createdTs.toLocalDateTime());
            java.sql.Timestamp expiresTs = rs.getTimestamp("expires_at");
            if (expiresTs != null)
                r.setExpiresAt(expiresTs.toLocalDateTime());
            return r;
        }
    };

    /**
     * Insert a placeholder record (IN_PROGRESS). Returns true if inserted, false if
     * duplicate exists.
     * This method uses INSERT to create an atomic lock at the database level.
     */
    public boolean insertPlaceholder(IdempotencyRecord r) {
        try {
        int updated = jdbcTemplate.update(
            "INSERT INTO idempotency_record (atm_id, idempotency_key, session_id, status, created_at, expires_at) VALUES (?,?,?,?,?,?)",
            r.getAtmId(), r.getIdempotencyKey(), r.getSessionId(), r.getStatus().name(), r.getCreatedAt(),
            r.getExpiresAt());
            return updated == 1;
        } catch (DuplicateKeyException e) {
            // Another transaction already inserted this key - this is expected in
            // concurrent scenarios
            return false;
        } catch (Exception e) {
            // Unexpected error - log and return false to trigger retry logic
            throw new RuntimeException("Failed to insert idempotency placeholder", e);
        }
    }

    /**
     * Find idempotency record with row-level lock (FOR UPDATE) to prevent phantom
     * reads.
     * This ensures that if we read a record, no other transaction can modify it
     * concurrently.
     */
    public Optional<IdempotencyRecord> findByAtmIdAndKeyForUpdate(String atmId, String key) {
        String sql = "SELECT * FROM idempotency_record WHERE atm_id = ? AND idempotency_key = ? FOR UPDATE";
        try {
            IdempotencyRecord r = jdbcTemplate.queryForObject(sql, ROW_MAPPER, atmId, key);
            return Optional.ofNullable(r);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public Optional<IdempotencyRecord> findByAtmIdAndKey(String atmId, String key) {
        String sql = "SELECT * FROM idempotency_record WHERE atm_id = ? AND idempotency_key = ?";
        try {
            IdempotencyRecord r = jdbcTemplate.queryForObject(sql, ROW_MAPPER, atmId, key);
            return Optional.ofNullable(r);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /**
     * Mark an existing idempotency record as SUCCESS and save transaction id +
     * response.
     * Uses optimistic update to ensure the record is still in IN_PROGRESS state.
     * Returns true if successfully updated, false if record was already modified.
     */
    public boolean markSuccess(String atmId, String key, String txnId, String response, LocalDateTime expiresAt) {
    int updated = jdbcTemplate.update(
        "UPDATE idempotency_record SET transaction_id = ?, response = ?, status = ?, expires_at = ? " +
            "WHERE atm_id = ? AND idempotency_key = ? AND status = 'IN_PROGRESS'",
        txnId, response, IdempotencyRecord.IdempotencyRecordStatus.COMPLETED.name(), expiresAt, atmId, key);
        return updated == 1;
    }

    /**
     * Mark an existing idempotency record as FAILED for cleanup purposes.
     */
    public void markFailed(String atmId, String key, String errorMessage) {
        jdbcTemplate.update(
                "UPDATE idempotency_record SET status = ?, response = ? WHERE atm_id = ? AND idempotency_key = ? AND status = 'IN_PROGRESS'",
                IdempotencyRecord.IdempotencyRecordStatus.FAILED.name(), errorMessage, atmId, key);
    }

    /**
     * Delete a failed/expired idempotency record to allow retry.
     */
    public void deleteByAtmIdAndKey(String atmId, String key) {
        jdbcTemplate.update(
                "DELETE FROM idempotency_record WHERE atm_id = ? AND idempotency_key = ?",
                atmId, key);
    }
}
