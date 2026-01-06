package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.domain.model.AtmCassette;
import com.finsync.bsync_atm.domain.model.LowCashAlert;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Interface for Cash Inventory Manager.
 * Required for Spring AOP proxy with session scope.
 */
public interface ICashInventoryManager {

    /**
     * Initialize cash inventory for this ATM.
     * Called automatically after bean construction, or manually when needed.
     * This method is idempotent - safe to call multiple times.
     */
    void initialize();

    /**
     * Get ATM ID
     */
    String getAtmId();

    /**
     * Get total cash value
     */
    BigDecimal getTotalCash();

    /**
     * Check if ATM can dispense requested amount
     */
    boolean canDispense(BigDecimal amount);

    /**
     * Calculate note breakdown for amount using greedy algorithm
     * Returns null if amount cannot be dispensed
     */
    Map<Integer, Integer> calculateNoteBreakdown(BigDecimal amount);

    /**
     * Dispense notes (for withdrawal)
     * Records transaction and updates cassettes
     */
    void dispenseNotes(Map<Integer, Integer> breakdown, String referenceId);

    /**
     * Accept notes (for deposit)
     * Records transaction and updates cassettes
     */
    void acceptNotes(Map<Integer, Integer> breakdown, String referenceId);

    /**
     * Replenish cassette (engineer operation)
     */
    void replenishCassette(int denomination, int count, String engineerId);

    /**
     * Get cassettes with low cash
     */
    List<AtmCassette> getLowCassettes();

    /**
     * Get all active cassettes
     */
    List<AtmCassette> getAllCassettes();

    /**
     * Get active low cash alerts
     */
    List<LowCashAlert> getActiveLowCashAlerts();

    // ========== ENGINEER CASSETTE MANAGEMENT METHODS ==========

    /**
     * Fill a cassette to its maximum capacity
     * @param cassetteId The cassette ID to fill
     * @param engineerId The engineer performing the operation
     */
    void fillCassetteToCapacity(Long cassetteId, String engineerId);

    /**
     * Empty a cassette (remove all notes)
     * @param cassetteId The cassette ID to empty
     * @param engineerId The engineer performing the operation
     */
    void emptyCassette(Long cassetteId, String engineerId);

    /**
     * Update minimum threshold for a cassette
     * @param cassetteId The cassette ID
     * @param newThreshold The new minimum threshold value
     */
    void updateCassetteMinThreshold(Long cassetteId, int newThreshold);

    /**
     * Enable or disable a cassette
     * @param cassetteId The cassette ID
     * @param isActive Whether the cassette should be active
     */
    void updateCassetteIsActive(Long cassetteId, boolean isActive);

    /**
     * Add a new cassette with a new denomination
     * @param denomination The note denomination (100, 200, 500, 2000)
     * @param maxCapacity Maximum capacity of the cassette
     * @param minThreshold Minimum threshold for low cash alerts
     * @param isActive Whether the cassette is active
     * @return The created cassette ID
     */
    Long addNewCassette(int denomination, int maxCapacity, int minThreshold, boolean isActive);

    /**
     * Delete a cassette (only if empty)
     * @param cassetteId The cassette ID to delete
     */
    void deleteCassette(Long cassetteId);

    /**
     * Get all cassettes (including inactive) for management UI
     */
    List<AtmCassette> getAllCassettesForManagement();
}
