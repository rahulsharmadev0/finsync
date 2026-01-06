package com.finsync.bsync_atm.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Represents a physical cash cassette in an ATM.
 * Maps to atm_cassette table.
 * 
 * Each cassette holds notes of a single denomination.
 * Tracks capacity limits and minimum thresholds for low-cash alerts.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AtmCassette {

    /**
     * Unique cassette ID
     */
    private Long id;

    /**
     * ATM identifier this cassette belongs to
     */
    private String atmId;

    /**
     * Physical slot number (1-4 typically)
     */
    private Integer slotNumber;

    /**
     * Note denomination (100, 200, 500, 2000)
     */
    private Integer denomination;

    /**
     * Current number of notes in cassette
     */
    private Integer noteCount;

    /**
     * Maximum capacity (typically 2000 notes)
     */
    private Integer maxCapacity;

    /**
     * Minimum threshold before low-cash alert (typically 50 notes)
     */
    private Integer minThreshold;

    /**
     * Whether cassette is active for dispensing
     */
    private Boolean isActive;

    /**
     * Last time notes were dispensed from this cassette
     */
    private LocalDateTime lastDispensedAt;

    /**
     * Last time cassette was replenished by engineer
     */
    private LocalDateTime lastReplenishedAt;

    /**
     * Record creation timestamp
     */
    private LocalDateTime createdAt;

    /**
     * Last modification timestamp
     */
    private LocalDateTime updatedAt;

    /**
     * Check if cassette is running low on cash
     */
    public boolean isLowCash() {
        return isActive && noteCount != null && minThreshold != null
                && noteCount < minThreshold;
    }

    /**
     * Check if cassette can accept more notes
     */
    public boolean canAcceptNotes(int count) {
        return isActive && noteCount != null && maxCapacity != null
                && (noteCount + count) <= maxCapacity;
    }

    /**
     * Check if cassette has enough notes to dispense
     */
    public boolean canDispense(int count) {
        return isActive && noteCount != null && noteCount >= count;
    }
}
