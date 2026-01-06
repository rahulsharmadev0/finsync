package com.finsync.bsync_atm.domain.dao;

import com.finsync.bsync_atm.domain.model.AtmCassette;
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
 * Data Access Object for ATM Cassettes.
 * Singleton-scoped (stateless, thread-safe).
 * 
 * Provides CRUD operations for atm_cassette table.
 */
@Repository
public class CassetteDao {

    private JdbcTemplate jdbcTemplate;

    /** No-arg constructor for Spring XML bean instantiation */
    public CassetteDao() {
    }

    @Autowired
    public CassetteDao(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /** Setter for Spring XML property injection */
    public void setDataSource(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /**
     * Row mapper for AtmCassette
     */
    private static final RowMapper<AtmCassette> ROW_MAPPER = (rs, rowNum) -> {
        AtmCassette cassette = AtmCassette.builder()
                .id(rs.getLong("id"))
                .atmId(rs.getString("atm_id"))
                .slotNumber(rs.getInt("slot_number"))
                .denomination(rs.getInt("denomination"))
                .noteCount(rs.getInt("note_count"))
                .maxCapacity(rs.getInt("max_capacity"))
                .minThreshold(rs.getInt("min_threshold"))
                .isActive(rs.getBoolean("is_active"))
                .createdAt(rs.getTimestamp("created_at").toLocalDateTime())
                .updatedAt(rs.getTimestamp("updated_at").toLocalDateTime())
                .build();

        // Handle nullable timestamps
        Timestamp lastDispensed = rs.getTimestamp("last_dispensed_at");
        if (lastDispensed != null) {
            cassette.setLastDispensedAt(lastDispensed.toLocalDateTime());
        }

        Timestamp lastReplenished = rs.getTimestamp("last_replenished_at");
        if (lastReplenished != null) {
            cassette.setLastReplenishedAt(lastReplenished.toLocalDateTime());
        }

        return cassette;
    };

    /**
     * Find all cassettes for an ATM
     */
    public List<AtmCassette> findByAtmId(String atmId) {
        String sql = "SELECT * FROM atm_cassette WHERE atm_id = ? ORDER BY slot_number";
        return jdbcTemplate.query(sql, ROW_MAPPER, atmId);
    }

    /**
     * Find active cassettes only
     */
    public List<AtmCassette> findActiveByAtmId(String atmId) {
        String sql = "SELECT * FROM atm_cassette WHERE atm_id = ? AND is_active = TRUE ORDER BY slot_number";
        return jdbcTemplate.query(sql, ROW_MAPPER, atmId);
    }

    /**
     * Find cassette by denomination
     */
    public Optional<AtmCassette> findByAtmIdAndDenomination(String atmId, int denomination) {
        String sql = "SELECT * FROM atm_cassette WHERE atm_id = ? AND denomination = ?";
        List<AtmCassette> results = jdbcTemplate.query(sql, ROW_MAPPER, atmId, denomination);
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    /**
     * Find cassette by ID
     */
    public Optional<AtmCassette> findById(Long id) {
        String sql = "SELECT * FROM atm_cassette WHERE id = ?";
        List<AtmCassette> results = jdbcTemplate.query(sql, ROW_MAPPER, id);
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    /**
     * Update note count for a cassette
     */
    public void updateNoteCount(Long cassetteId, int newCount) {
        String sql = "UPDATE atm_cassette SET note_count = ?, last_dispensed_at = ? WHERE id = ?";
        jdbcTemplate.update(sql, newCount, Timestamp.valueOf(LocalDateTime.now()), cassetteId);
    }

    /**
     * Create new cassette
     */
    public Long save(AtmCassette cassette) {
        String sql = "INSERT INTO atm_cassette (atm_id, slot_number, denomination, note_count, " +
                "max_capacity, min_threshold, is_active) VALUES (?, ?, ?, ?, ?, ?, ?)";

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, cassette.getAtmId());
            ps.setInt(2, cassette.getSlotNumber());
            ps.setInt(3, cassette.getDenomination());
            ps.setInt(4, cassette.getNoteCount());
            ps.setInt(5, cassette.getMaxCapacity());
            ps.setInt(6, cassette.getMinThreshold());
            ps.setBoolean(7, cassette.getIsActive());
            return ps;
        }, keyHolder);

        return keyHolder.getKey().longValue();
    }

    /**
     * Record replenishment (update note count and timestamp)
     */
    public void recordReplenishment(Long cassetteId, int newCount) {
        String sql = "UPDATE atm_cassette SET note_count = ?, last_replenished_at = ? WHERE id = ?";
        jdbcTemplate.update(sql, newCount, Timestamp.valueOf(LocalDateTime.now()), cassetteId);
    }

    /**
     * Find low cash cassettes (below minimum threshold)
     */
    public List<AtmCassette> findLowCashCassettes(String atmId) {
        String sql = "SELECT * FROM atm_cassette WHERE atm_id = ? AND is_active = TRUE " +
                "AND note_count < min_threshold ORDER BY note_count ASC";
        return jdbcTemplate.query(sql, ROW_MAPPER, atmId);
    }

    /**
     * Update min threshold for a cassette
     */
    public void updateMinThreshold(Long cassetteId, int newThreshold) {
        String sql = "UPDATE atm_cassette SET min_threshold = ?, updated_at = ? WHERE id = ?";
        jdbcTemplate.update(sql, newThreshold, Timestamp.valueOf(LocalDateTime.now()), cassetteId);
    }

    /**
     * Update isActive status for a cassette
     */
    public void updateIsActive(Long cassetteId, boolean isActive) {
        String sql = "UPDATE atm_cassette SET is_active = ?, updated_at = ? WHERE id = ?";
        jdbcTemplate.update(sql, isActive, Timestamp.valueOf(LocalDateTime.now()), cassetteId);
    }

    /**
     * Delete a cassette by ID
     */
    public void deleteById(Long cassetteId) {
        String sql = "DELETE FROM atm_cassette WHERE id = ?";
        jdbcTemplate.update(sql, cassetteId);
    }

    /**
     * Get next available slot number for an ATM
     */
    public int getNextSlotNumber(String atmId) {
        String sql = "SELECT COALESCE(MAX(slot_number), 0) + 1 FROM atm_cassette WHERE atm_id = ?";
        Integer nextSlot = jdbcTemplate.queryForObject(sql, Integer.class, atmId);
        return nextSlot != null ? nextSlot : 1;
    }

    /**
     * Check if denomination already exists for ATM
     */
    public boolean existsByAtmIdAndDenomination(String atmId, int denomination) {
        String sql = "SELECT COUNT(*) FROM atm_cassette WHERE atm_id = ? AND denomination = ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, atmId, denomination);
        return count != null && count > 0;
    }

    /**
     * Fill cassette to its maximum capacity
     */
    public void fillToCapacity(Long cassetteId) {
        String sql = "UPDATE atm_cassette SET note_count = max_capacity, last_replenished_at = ?, updated_at = ? WHERE id = ?";
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        jdbcTemplate.update(sql, now, now, cassetteId);
    }
}
