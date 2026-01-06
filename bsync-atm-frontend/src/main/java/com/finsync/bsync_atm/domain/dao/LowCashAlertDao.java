package com.finsync.bsync_atm.domain.dao;

import com.finsync.bsync_atm.domain.enums.AlertStatus;
import com.finsync.bsync_atm.domain.model.LowCashAlert;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for Low Cash Alerts.
 * Singleton-scoped (stateless, thread-safe).
 * 
 * Provides CRUD operations for low_cash_alert table.
 */
@Repository
public class LowCashAlertDao {

    private JdbcTemplate jdbcTemplate;

    /** No-arg constructor for Spring XML bean instantiation */
    public LowCashAlertDao() {
    }

    @Autowired
    public LowCashAlertDao(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /** Setter for Spring XML property injection */
    public void setDataSource(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /**
     * Row mapper for LowCashAlert
     */
    private static final RowMapper<LowCashAlert> ROW_MAPPER = (rs, rowNum) -> {
        LowCashAlert alert = LowCashAlert.builder()
                .id(rs.getLong("id"))
                .atmId(rs.getString("atm_id"))
                .cassetteId(rs.getLong("cassette_id"))
                .denomination(rs.getInt("denomination"))
                .currentCount(rs.getInt("current_count"))
                .minThreshold(rs.getInt("min_threshold"))
                .alertStatus(AlertStatus.valueOf(rs.getString("alert_status")))
                .acknowledgedBy(rs.getString("acknowledged_by"))
                .createdAt(rs.getTimestamp("created_at").toLocalDateTime())
                .build();

        // Handle nullable timestamps
        Timestamp acknowledgedAt = rs.getTimestamp("acknowledged_at");
        if (acknowledgedAt != null) {
            alert.setAcknowledgedAt(acknowledgedAt.toLocalDateTime());
        }

        Timestamp resolvedAt = rs.getTimestamp("resolved_at");
        if (resolvedAt != null) {
            alert.setResolvedAt(resolvedAt.toLocalDateTime());
        }

        return alert;
    };

    /**
     * Create new low cash alert
     */
    public Long save(LowCashAlert alert) {
        String sql = "INSERT INTO low_cash_alert (atm_id, cassette_id, denomination, " +
                "current_count, min_threshold, alert_status) VALUES (?, ?, ?, ?, ?, ?)";

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, alert.getAtmId());
            ps.setLong(2, alert.getCassetteId());
            ps.setInt(3, alert.getDenomination());
            ps.setInt(4, alert.getCurrentCount());
            ps.setInt(5, alert.getMinThreshold());
            ps.setString(6, alert.getAlertStatus().name());
            return ps;
        }, keyHolder);

        return keyHolder.getKey().longValue();
    }

    /**
     * Find active alerts for ATM
     */
    public List<LowCashAlert> findActiveByAtmId(String atmId) {
        String sql = "SELECT * FROM low_cash_alert WHERE atm_id = ? AND alert_status = 'ACTIVE' " +
                "ORDER BY created_at DESC";
        return jdbcTemplate.query(sql, ROW_MAPPER, atmId);
    }

    /**
     * Find all alerts for ATM (any status)
     */
    public List<LowCashAlert> findByAtmId(String atmId) {
        String sql = "SELECT * FROM low_cash_alert WHERE atm_id = ? ORDER BY created_at DESC";
        return jdbcTemplate.query(sql, ROW_MAPPER, atmId);
    }

    /**
     * Find alert by ID
     */
    public Optional<LowCashAlert> findById(Long id) {
        String sql = "SELECT * FROM low_cash_alert WHERE id = ?";
        List<LowCashAlert> results = jdbcTemplate.query(sql, ROW_MAPPER, id);
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    /**
     * Acknowledge alert
     */
    public void acknowledge(Long alertId, String engineerId) {
        String sql = "UPDATE low_cash_alert SET alert_status = 'ACKNOWLEDGED', " +
                "acknowledged_by = ?, acknowledged_at = ? WHERE id = ?";
        jdbcTemplate.update(sql, engineerId, Timestamp.valueOf(LocalDateTime.now()), alertId);
    }

    /**
     * Resolve alert
     */
    public void resolve(Long alertId) {
        String sql = "UPDATE low_cash_alert SET alert_status = 'RESOLVED', " +
                "resolved_at = ? WHERE id = ?";
        jdbcTemplate.update(sql, Timestamp.valueOf(LocalDateTime.now()), alertId);
    }

    /**
     * Check if active alert exists for cassette
     */
    public boolean hasActiveAlert(Long cassetteId) {
        String sql = "SELECT COUNT(*) FROM low_cash_alert " +
                "WHERE cassette_id = ? AND alert_status = 'ACTIVE'";
        Long count = jdbcTemplate.queryForObject(sql, Long.class, cassetteId);
        return count != null && count > 0;
    }
}
