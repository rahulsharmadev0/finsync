package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.model.IdempotencyRecord;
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
 * JDBC-backed idempotency repository to persist idempotency records inside DB transactions.
 */
@Repository
@RequiredArgsConstructor
public class IdempotencyJdbcRepository {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<IdempotencyRecord> ROW_MAPPER = new RowMapper<>() {
        @Override
        public IdempotencyRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
            IdempotencyRecord r = new IdempotencyRecord();
            r.setAtmId(rs.getString("atm_id"));
            r.setIdempotencyKey(rs.getString("idempotency_key"));
            r.setSessionId(rs.getString("session_id"));
            r.setTransactionId(rs.getString("transaction_id"));
            r.setStatus(rs.getString("status"));
            r.setResponse(rs.getString("response"));
            java.sql.Timestamp createdTs = rs.getTimestamp("created_at");
            if (createdTs != null) r.setCreatedAt(createdTs.toLocalDateTime());
            java.sql.Timestamp expiresTs = rs.getTimestamp("expires_at");
            if (expiresTs != null) r.setExpiresAt(expiresTs.toLocalDateTime());
            return r;
        }
    };

    /**
     * Insert a placeholder record (IN_PROGRESS). Returns true if inserted, false if duplicate exists.
     */
    public boolean insertPlaceholder(IdempotencyRecord r) {
        try {
            int updated = jdbcTemplate.update(
                "INSERT INTO idempotency_record (atm_id, idempotency_key, session_id, status, created_at, expires_at) VALUES (?,?,?,?,?,?)",
                r.getAtmId(), r.getIdempotencyKey(), r.getSessionId(), r.getStatus(), r.getCreatedAt(), r.getExpiresAt()
            );
            return updated == 1;
        } catch (DuplicateKeyException e) {
            return false;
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
     * Mark an existing idempotency record as SUCCESS and save transaction id + response
     */
    public void markSuccess(String atmId, String key, String txnId, String response, LocalDateTime expiresAt) {
        jdbcTemplate.update("UPDATE idempotency_record SET transaction_id = ?, response = ?, status = ?, expires_at = ? WHERE atm_id = ? AND idempotency_key = ?",
            txnId, response, "SUCCESS", expiresAt, atmId, key);
    }
}
