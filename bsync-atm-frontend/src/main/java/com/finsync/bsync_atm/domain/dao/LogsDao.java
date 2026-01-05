package com.finsync.bsync_atm.domain.dao;

import com.finsync.bsync_atm.domain.model.LogEntry;
import com.finsync.bsync_atm.domain.model.LogEntry.LogCategory;
import com.finsync.bsync_atm.domain.model.LogEntry.LogType;
import com.finsync.bsync_atm.domain.model.LogEntry.Severity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * DAO for retrieving unified log entries from multiple tables.
 * Aggregates data from:
 * - cassette_transaction (dispense, accept, replenish, manual adjustments)
 * - low_cash_alert (alert lifecycle events)
 */
public class LogsDao {
    
    private static final Logger log = LoggerFactory.getLogger(LogsDao.class);
    
    private JdbcTemplate jdbcTemplate;
    
    public void setDataSource(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }
    
    /**
     * Get all log entries for an ATM, ordered by timestamp descending.
     * Combines cassette_transaction and low_cash_alert tables.
     * 
     * @param atmId The ATM ID
     * @param limit Maximum number of entries to return
     * @return List of log entries
     */
    public List<LogEntry> findAllByAtmId(String atmId, int limit) {
        List<LogEntry> allLogs = new ArrayList<>();
        
        // Get cassette transactions
        allLogs.addAll(findCassetteTransactions(atmId, limit));
        
        // Get low cash alerts
        allLogs.addAll(findLowCashAlerts(atmId, limit));
        
        // Sort by timestamp descending
        allLogs.sort((a, b) -> b.getTimestamp().compareTo(a.getTimestamp()));
        
        // Limit results
        if (allLogs.size() > limit) {
            return allLogs.subList(0, limit);
        }
        
        return allLogs;
    }
    
    /**
     * Get log entries filtered by category.
     */
    public List<LogEntry> findByAtmIdAndCategory(String atmId, LogCategory category, int limit) {
        return switch (category) {
            case TRANSACTION -> findTransactionLogs(atmId, limit);
            case CASH_MANAGEMENT -> findCashManagementLogs(atmId, limit);
            case ALERT -> findLowCashAlerts(atmId, limit);
            default -> findAllByAtmId(atmId, limit);
        };
    }
    
    /**
     * Get only customer transaction logs (DISPENSE, ACCEPT).
     */
    public List<LogEntry> findTransactionLogs(String atmId, int limit) {
        String sql = """
            SELECT id, atm_id, cassette_id, denomination, transaction_type, 
                   note_count, previous_count, new_count, reference_id, 
                   engineer_id, reason, created_at
            FROM cassette_transaction
            WHERE atm_id = ? AND transaction_type IN ('DISPENSE', 'ACCEPT')
            ORDER BY created_at DESC
            LIMIT ?
            """;
        
        try {
            return jdbcTemplate.query(sql, new CassetteTransactionRowMapper(), atmId, limit);
        } catch (Exception e) {
            log.error("Error fetching transaction logs for ATM: {}", atmId, e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get cash management logs (REPLENISH, MANUAL_ADJUSTMENT).
     */
    public List<LogEntry> findCashManagementLogs(String atmId, int limit) {
        String sql = """
            SELECT id, atm_id, cassette_id, denomination, transaction_type, 
                   note_count, previous_count, new_count, reference_id, 
                   engineer_id, reason, created_at
            FROM cassette_transaction
            WHERE atm_id = ? AND transaction_type IN ('REPLENISH', 'MANUAL_ADJUSTMENT')
            ORDER BY created_at DESC
            LIMIT ?
            """;
        
        try {
            return jdbcTemplate.query(sql, new CassetteTransactionRowMapper(), atmId, limit);
        } catch (Exception e) {
            log.error("Error fetching cash management logs for ATM: {}", atmId, e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get all cassette transactions.
     */
    private List<LogEntry> findCassetteTransactions(String atmId, int limit) {
        String sql = """
            SELECT id, atm_id, cassette_id, denomination, transaction_type, 
                   note_count, previous_count, new_count, reference_id, 
                   engineer_id, reason, created_at
            FROM cassette_transaction
            WHERE atm_id = ?
            ORDER BY created_at DESC
            LIMIT ?
            """;
        
        try {
            return jdbcTemplate.query(sql, new CassetteTransactionRowMapper(), atmId, limit);
        } catch (Exception e) {
            log.error("Error fetching cassette transactions for ATM: {}", atmId, e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get low cash alerts as log entries.
     */
    public List<LogEntry> findLowCashAlerts(String atmId, int limit) {
        String sql = """
            SELECT id, atm_id, cassette_id, denomination, current_count, 
                   min_threshold, alert_status, acknowledged_by, 
                   acknowledged_at, resolved_at, created_at
            FROM low_cash_alert
            WHERE atm_id = ?
            ORDER BY created_at DESC
            LIMIT ?
            """;
        
        try {
            return jdbcTemplate.query(sql, new LowCashAlertRowMapper(), atmId, limit);
        } catch (Exception e) {
            log.error("Error fetching low cash alerts for ATM: {}", atmId, e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Count total logs for an ATM.
     */
    public int countByAtmId(String atmId) {
        String sql1 = "SELECT COUNT(*) FROM cassette_transaction WHERE atm_id = ?";
        String sql2 = "SELECT COUNT(*) FROM low_cash_alert WHERE atm_id = ?";
        
        try {
            Integer count1 = jdbcTemplate.queryForObject(sql1, Integer.class, atmId);
            Integer count2 = jdbcTemplate.queryForObject(sql2, Integer.class, atmId);
            return (count1 != null ? count1 : 0) + (count2 != null ? count2 : 0);
        } catch (Exception e) {
            log.error("Error counting logs for ATM: {}", atmId, e);
            return 0;
        }
    }
    
    /**
     * Row mapper for cassette_transaction table.
     */
    private static class CassetteTransactionRowMapper implements RowMapper<LogEntry> {
        @Override
        public LogEntry mapRow(ResultSet rs, int rowNum) throws SQLException {
            String transactionType = rs.getString("transaction_type");
            LogType logType = mapTransactionType(transactionType);
            LogCategory category = mapTransactionCategory(transactionType);
            Severity severity = mapTransactionSeverity(transactionType);
            
            int denomination = rs.getInt("denomination");
            int noteCount = rs.getInt("note_count");
            int previousCount = rs.getInt("previous_count");
            int newCount = rs.getInt("new_count");
            String referenceId = rs.getString("reference_id");
            String engineerId = rs.getString("engineer_id");
            String reason = rs.getString("reason");
            
            // Build description
            String description = buildTransactionDescription(
                transactionType, denomination, noteCount, 
                previousCount, newCount, referenceId, engineerId, reason);
            
            return LogEntry.builder()
                    .id(rs.getLong("id"))
                    .atmId(rs.getString("atm_id"))
                    .cassetteId(rs.getLong("cassette_id"))
                    .timestamp(rs.getTimestamp("created_at").toLocalDateTime())
                    .type(logType)
                    .category(category)
                    .severity(severity)
                    .description(description)
                    .referenceId(referenceId)
                    .performedBy(engineerId != null ? engineerId : "SYSTEM")
                    .denomination(denomination)
                    .noteCount(noteCount)
                    .build();
        }
        
        private LogType mapTransactionType(String type) {
            return switch (type) {
                case "DISPENSE" -> LogType.WITHDRAWAL;
                case "ACCEPT" -> LogType.DEPOSIT;
                case "REPLENISH" -> LogType.REPLENISH;
                case "MANUAL_ADJUSTMENT" -> LogType.MANUAL_ADJUSTMENT;
                default -> LogType.SYSTEM_EVENT;
            };
        }
        
        private LogCategory mapTransactionCategory(String type) {
            return switch (type) {
                case "DISPENSE", "ACCEPT" -> LogCategory.TRANSACTION;
                case "REPLENISH", "MANUAL_ADJUSTMENT" -> LogCategory.CASH_MANAGEMENT;
                default -> LogCategory.SYSTEM;
            };
        }
        
        private Severity mapTransactionSeverity(String type) {
            return switch (type) {
                case "DISPENSE", "ACCEPT" -> Severity.INFO;
                case "REPLENISH" -> Severity.SUCCESS;
                case "MANUAL_ADJUSTMENT" -> Severity.WARNING;
                default -> Severity.INFO;
            };
        }
        
        private String buildTransactionDescription(String type, int denom, int noteCount,
                int prevCount, int newCount, String refId, String engineer, String reason) {
            
            long amount = (long) denom * noteCount;
            String formattedAmount = String.format("₹%,d", amount);
            
            return switch (type) {
                case "DISPENSE" -> String.format("Cash Withdrawal - %s (%d x ₹%d notes) - Ref: %s",
                        formattedAmount, noteCount, denom, refId != null ? refId : "N/A");
                case "ACCEPT" -> String.format("Cash Deposit - %s (%d x ₹%d notes) - Ref: %s",
                        formattedAmount, noteCount, denom, refId != null ? refId : "N/A");
                case "REPLENISH" -> String.format("Cassette Replenished - %d x ₹%d notes added (Total: %d → %d) by %s",
                        noteCount, denom, prevCount, newCount, engineer != null ? engineer : "SYSTEM");
                case "MANUAL_ADJUSTMENT" -> String.format("Manual Adjustment - ₹%d cassette: %d → %d notes. Reason: %s",
                        denom, prevCount, newCount, reason != null ? reason : "Not specified");
                default -> String.format("Cassette operation: %s - %d x ₹%d notes", type, noteCount, denom);
            };
        }
    }
    
    /**
     * Row mapper for low_cash_alert table.
     */
    private static class LowCashAlertRowMapper implements RowMapper<LogEntry> {
        @Override
        public LogEntry mapRow(ResultSet rs, int rowNum) throws SQLException {
            String alertStatus = rs.getString("alert_status");
            int denomination = rs.getInt("denomination");
            int currentCount = rs.getInt("current_count");
            int minThreshold = rs.getInt("min_threshold");
            String acknowledgedBy = rs.getString("acknowledged_by");
            
            // Determine log type and severity based on status
            LogType logType;
            Severity severity;
            LocalDateTime timestamp;
            String description;
            
            switch (alertStatus) {
                case "RESOLVED" -> {
                    logType = LogType.ALERT_RESOLVED;
                    severity = Severity.SUCCESS;
                    timestamp = rs.getTimestamp("resolved_at") != null 
                            ? rs.getTimestamp("resolved_at").toLocalDateTime()
                            : rs.getTimestamp("created_at").toLocalDateTime();
                    description = String.format("Low cash alert RESOLVED for ₹%d cassette (was at %d notes, threshold: %d)",
                            denomination, currentCount, minThreshold);
                }
                case "ACKNOWLEDGED" -> {
                    logType = LogType.ALERT_ACKNOWLEDGED;
                    severity = Severity.WARNING;
                    timestamp = rs.getTimestamp("acknowledged_at") != null
                            ? rs.getTimestamp("acknowledged_at").toLocalDateTime()
                            : rs.getTimestamp("created_at").toLocalDateTime();
                    description = String.format("Low cash alert ACKNOWLEDGED by %s for ₹%d cassette (%d notes, threshold: %d)",
                            acknowledgedBy != null ? acknowledgedBy : "Engineer", denomination, currentCount, minThreshold);
                }
                default -> { // ACTIVE
                    logType = LogType.LOW_CASH_ALERT;
                    severity = Severity.ERROR;
                    timestamp = rs.getTimestamp("created_at").toLocalDateTime();
                    description = String.format("LOW CASH ALERT: ₹%d cassette has only %d notes (threshold: %d)",
                            denomination, currentCount, minThreshold);
                }
            }
            
            return LogEntry.builder()
                    .id(rs.getLong("id"))
                    .atmId(rs.getString("atm_id"))
                    .cassetteId(rs.getLong("cassette_id"))
                    .timestamp(timestamp)
                    .type(logType)
                    .category(LogCategory.ALERT)
                    .severity(severity)
                    .description(description)
                    .performedBy(acknowledgedBy != null ? acknowledgedBy : "SYSTEM")
                    .denomination(denomination)
                    .noteCount(currentCount)
                    .build();
        }
    }
}
