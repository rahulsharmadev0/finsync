package com.finsync.bsync_atm.domain.model;

import com.finsync.bsync_atm.domain.enums.AlertStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Low cash alert tracking.
 * Maps to low_cash_alert table.
 * 
 * Triggered when cassette note count falls below minimum threshold.
 * Supports alert lifecycle: ACTIVE → ACKNOWLEDGED → RESOLVED
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LowCashAlert {

    /**
     * Unique alert ID
     */
    private Long id;

    /**
     * ATM identifier
     */
    private String atmId;

    /**
     * Cassette ID that triggered alert
     */
    private Long cassetteId;

    /**
     * Denomination of low cassette
     */
    private Integer denomination;

    /**
     * Current note count when alert triggered
     */
    private Integer currentCount;

    /**
     * Minimum threshold that was breached
     */
    private Integer minThreshold;

    /**
     * Alert status (ACTIVE, ACKNOWLEDGED, RESOLVED)
     */
    private AlertStatus alertStatus;

    /**
     * Engineer who acknowledged the alert
     */
    private String acknowledgedBy;

    /**
     * When alert was acknowledged
     */
    private LocalDateTime acknowledgedAt;

    /**
     * When alert was resolved (cassette replenished)
     */
    private LocalDateTime resolvedAt;

    /**
     * Alert creation timestamp
     */
    private LocalDateTime createdAt;

    /**
     * Check if alert is still active
     */
    public boolean isActive() {
        return AlertStatus.ACTIVE.equals(alertStatus);
    }
}
