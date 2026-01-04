package com.finsync.bsync_atm.domain.dao;

import com.finsync.bsync_atm.domain.model.AtmCashInventory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for ATM Cash Inventory.
 * Singleton-scoped (stateless, thread-safe).
 * 
 * Provides CRUD operations and stored procedure calls
 * for atm_cash_inventory table.
 */
@Repository
public class CashInventoryDao {

    private JdbcTemplate jdbcTemplate;

    /** No-arg constructor for Spring XML bean instantiation */
    public CashInventoryDao() {
    }

    @Autowired
    public CashInventoryDao(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /** Setter for Spring XML property injection */
    public void setDataSource(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /**
     * Row mapper for AtmCashInventory
     */
    private static final RowMapper<AtmCashInventory> ROW_MAPPER = (rs, rowNum) -> AtmCashInventory.builder()
            .atmId(rs.getString("atm_id"))
            .totalCashValue(rs.getBigDecimal("total_cash_value"))
            .lastUpdated(rs.getTimestamp("last_updated").toLocalDateTime())
            .version(rs.getInt("version"))
            .createdAt(rs.getTimestamp("created_at").toLocalDateTime())
            .updatedAt(rs.getTimestamp("updated_at").toLocalDateTime())
            .build();

    /**
     * Find cash inventory by ATM ID
     */
    public Optional<AtmCashInventory> findByAtmId(String atmId) {
        String sql = "SELECT * FROM atm_cash_inventory WHERE atm_id = ?";
        List<AtmCashInventory> results = jdbcTemplate.query(sql, ROW_MAPPER, atmId);
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    /**
     * Initialize cash inventory for new ATM (calls stored procedure)
     */
    public void initialize(String atmId) {
        String sql = "CALL usp_initialize_cash_inventory(?, @result, @message)";
        jdbcTemplate.update(sql, atmId);

        // Check result
        Integer result = jdbcTemplate.queryForObject("SELECT @result", Integer.class);
        String message = jdbcTemplate.queryForObject("SELECT @message", String.class);

        if (result != null && result != 0) {
            throw new RuntimeException("Failed to initialize inventory: " + message);
        }
    }

    /**
     * Update recorded total with optimistic locking
     */
    public boolean updateRecordedTotal(String atmId, int currentVersion, BigDecimal newTotal) {
        String sql = "CALL usp_update_inventory_recorded_total(?, ?, ?, @result, @message, @new_version)";
        jdbcTemplate.update(sql, atmId, currentVersion, newTotal);

        Integer result = jdbcTemplate.queryForObject("SELECT @result", Integer.class);

        return result != null && result == 0; // 0 = success
    }

    /**
     * Sync inventory from cassettes (calls stored procedure)
     * Returns true if recorded total matches derived total
     */
    public boolean syncFromCassettes(String atmId, int expectedVersion) {
        String sql = "CALL usp_sync_inventory_from_cassettes(?, ?, @sync_status, @recorded_total, @derived_total, @version_match, @result)";
        jdbcTemplate.update(sql, atmId, expectedVersion);

        String syncStatus = jdbcTemplate.queryForObject("SELECT @sync_status", String.class);

        return "MATCH".equals(syncStatus);
    }

    /**
     * Get current version for optimistic locking check
     */
    public Integer getCurrentVersion(String atmId) {
        String sql = "SELECT version FROM atm_cash_inventory WHERE atm_id = ?";
        List<Integer> results = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getInt("version"), atmId);
        return results.isEmpty() ? null : results.get(0);
    }

    /**
     * Get calculated cash total from cassettes
     */
    public BigDecimal getCalculatedTotal(String atmId) {
        String sql = "SELECT calculate_cassette_total_cash(?) as total";
        List<BigDecimal> results = jdbcTemplate.query(sql,
                (rs, rowNum) -> rs.getBigDecimal("total"), atmId);
        return results.isEmpty() ? BigDecimal.ZERO : results.get(0);
    }
}
