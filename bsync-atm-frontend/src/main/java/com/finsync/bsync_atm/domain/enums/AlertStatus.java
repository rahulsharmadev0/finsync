package com.finsync.bsync_atm.domain.enums;

/**
 * Alert status for low cash alerts.
 * Maps to low_cash_alert.alert_status ENUM in database.
 */
public enum AlertStatus {
    /**
     * Alert is active, requires action
     */
    ACTIVE,

    /**
     * Alert has been acknowledged by engineer
     */
    ACKNOWLEDGED,

    /**
     * Alert has been resolved (cassette replenished)
     */
    RESOLVED
}
