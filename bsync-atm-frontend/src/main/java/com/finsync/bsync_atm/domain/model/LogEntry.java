package com.finsync.bsync_atm.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Unified log entry model for displaying various ATM events.
 * Aggregates data from cassette_transaction, low_cash_alert, etc.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogEntry {
    
    private Long id;
    private String atmId;
    private LocalDateTime timestamp;
    private LogType type;
    private LogCategory category;
    private String description;
    private Severity severity;
    
    // Additional context fields
    private String referenceId;      // Transaction reference
    private String performedBy;      // Engineer ID or "SYSTEM"
    private Integer denomination;    // For cassette operations
    private Integer noteCount;       // Number of notes involved
    private Long cassetteId;         // Related cassette
    
    /**
     * Log type categories
     */
    public enum LogType {
        WITHDRAWAL("Withdrawal", "⬇"),
        DEPOSIT("Deposit", "⬆"),
        BALANCE_INQUIRY("Balance Inquiry", "⊜"),
        MINI_STATEMENT("Mini Statement", "☰"),
        PIN_CHANGE("PIN Change", "🔑"),
        REPLENISH("Replenish", "📥"),
        MANUAL_ADJUSTMENT("Manual Adjustment", "⚙"),
        LOW_CASH_ALERT("Low Cash Alert", "⚠"),
        ALERT_RESOLVED("Alert Resolved", "✓"),
        ALERT_ACKNOWLEDGED("Alert Acknowledged", "👁"),
        INVENTORY_UPDATE("Inventory Update", "📊"),
        SYSTEM_EVENT("System Event", "⚡");
        
        private final String displayName;
        private final String icon;
        
        LogType(String displayName, String icon) {
            this.displayName = displayName;
            this.icon = icon;
        }
        
        public String getDisplayName() {
            return displayName;
        }
        
        public String getIcon() {
            return icon;
        }
    }
    
    /**
     * Broader category for filtering
     */
    public enum LogCategory {
        TRANSACTION,      // Customer transactions (withdrawal, deposit, etc.)
        CASH_MANAGEMENT,  // Cassette operations (replenish, adjust)
        ALERT,            // Low cash alerts
        INVENTORY,        // Inventory sync events
        SYSTEM            // System events
    }
    
    /**
     * Severity levels for visual indication
     */
    public enum Severity {
        INFO("ⓘ", "severity-info"),
        WARNING("⚠", "severity-warning"),
        ERROR("✖", "severity-error"),
        SUCCESS("✓", "severity-success");
        
        private final String icon;
        private final String cssClass;
        
        Severity(String icon, String cssClass) {
            this.icon = icon;
            this.cssClass = cssClass;
        }
        
        public String getIcon() {
            return icon;
        }
        
        public String getCssClass() {
            return cssClass;
        }
    }
    
    /**
     * Get formatted date string
     */
    public String getFormattedDate() {
        if (timestamp == null) return "";
        return timestamp.toLocalDate().toString();
    }
    
    /**
     * Get formatted time string
     */
    public String getFormattedTime() {
        if (timestamp == null) return "";
        return String.format("%02d:%02d:%02d", 
            timestamp.getHour(), 
            timestamp.getMinute(), 
            timestamp.getSecond());
    }
    
    /**
     * Get badge text for display
     */
    public String getBadgeText() {
        return type != null ? type.getDisplayName().toUpperCase() : "UNKNOWN";
    }
    
    /**
     * Get type icon
     */
    public String getTypeIcon() {
        return type != null ? type.getIcon() : "?";
    }
}
