package com.finsync.bsync_atm.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Aggregate root for ATM cash inventory.
 * Maps to atm_cash_inventory table.
 * 
 * Represents the overall cash state for a single ATM machine.
 * One row per ATM, with optimistic locking via version field.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AtmCashInventory {

    /**
     * ATM identifier (e.g., "ATM-001")
     */
    private String atmId;

    /**
     * Total cash value across all cassettes
     */
    private BigDecimal totalCashValue;

    /**
     * Last update timestamp
     */
    private LocalDateTime lastUpdated;

    /**
     * Version number for optimistic locking
     */
    private Integer version;

    /**
     * Record creation timestamp
     */
    private LocalDateTime createdAt;

    /**
     * Last modification timestamp
     */
    private LocalDateTime updatedAt;
}
