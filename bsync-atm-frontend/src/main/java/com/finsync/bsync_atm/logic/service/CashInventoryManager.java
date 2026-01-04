package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.domain.dao.CashInventoryDao;
import com.finsync.bsync_atm.domain.dao.CassetteDao;
import com.finsync.bsync_atm.domain.dao.CassetteTransactionDao;
import com.finsync.bsync_atm.domain.dao.LowCashAlertDao;
import com.finsync.bsync_atm.domain.enums.TransactionType;
import com.finsync.bsync_atm.domain.model.AtmCashInventory;
import com.finsync.bsync_atm.domain.model.AtmCassette;
import com.finsync.bsync_atm.domain.model.LowCashAlert;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.BiPredicate;

/**
 * Cash Inventory Manager for ATM.
 * 
 * CRITICAL: SESSION-SCOPED (not desktop!)
 * - One instance per ATM machine (HTTP session)
 * - Persists across ALL customers using this ATM
 * - Cash inventory is ATM-wide state, not per-customer
 * 
 * Manages:
 * - Cash inventory and cassettes
 * - Dispense/accept note operations
 * - Low cash alert monitoring
 * - Audit trail generation
 */
@Component("cashInventoryManager")
@Scope("session") // SESSION SCOPE = ATM-wide state
public class CashInventoryManager implements ICashInventoryManager {

    private static final Logger log = LoggerFactory.getLogger(CashInventoryManager.class);

    private IAtmSessionManager atmSessionManager;
    private CashInventoryDao inventoryDao;
    private CassetteDao cassetteDao;
    private CassetteTransactionDao transactionDao;
    private LowCashAlertDao alertDao;

    private String atmId;
    private AtmCashInventory inventory;
    private Map<Integer, AtmCassette> cassetteMap; // denomination -> cassette

    /** No-arg constructor for Spring XML bean instantiation */
    public CashInventoryManager() {
        this.cassetteMap = new HashMap<>();
        log.info("CashInventoryManager instance created (session-scoped)");
    }

    /** Setters for Spring XML property injection */
    public void setAtmSessionManager(IAtmSessionManager atmSessionManager) {
        this.atmSessionManager = atmSessionManager;
    }

    public void setInventoryDao(CashInventoryDao inventoryDao) {
        this.inventoryDao = inventoryDao;
    }

    public void setCassetteDao(CassetteDao cassetteDao) {
        this.cassetteDao = cassetteDao;
    }

    public void setTransactionDao(CassetteTransactionDao transactionDao) {
        this.transactionDao = transactionDao;
    }

    public void setAlertDao(LowCashAlertDao alertDao) {
        this.alertDao = alertDao;
    }

    /**
     * Initialize cash inventory for this ATM
     * Called automatically after bean construction, or manually when needed.
     * This method is idempotent - safe to call multiple times.
     */
    @PostConstruct
    @Override
    public void initialize() {
        // Skip if already initialized or no ATM bound yet
        if (atmSessionManager == null || !atmSessionManager.isAtmBound()) {
            log.debug("Skipping initialization - no ATM bound yet");
            return;
        }
        
        String boundAtmId = atmSessionManager.getBoundAtmId();
        
        // Skip if already initialized for this ATM
        if (this.atmId != null && this.atmId.equals(boundAtmId)) {
            log.debug("Already initialized for ATM: {}", atmId);
            return;
        }
        
        this.atmId = boundAtmId;
        log.info("Initializing CashInventoryManager for ATM: {}", atmId);

        loadInventory();
        loadCassettes();

        log.info("Cash inventory loaded: {} cassettes, total cash: {}",
                cassetteMap.size(), getTotalCash());
    }

    /**
     * Load cash inventory from database
     */
    private void loadInventory() {
        Optional<AtmCashInventory> opt = inventoryDao.findByAtmId(atmId);

        if (opt.isEmpty()) {
            log.warn("Cash inventory not found for ATM: {}, initializing...", atmId);
            inventoryDao.initialize(atmId);
            opt = inventoryDao.findByAtmId(atmId);
        }

        this.inventory = opt
                .orElseThrow(() -> new RuntimeException("Failed to load/initialize cash inventory for ATM: " + atmId));
    }

    /**
     * Load active cassettes from database
     */
    private void loadCassettes() {
        List<AtmCassette> cassettes = cassetteDao.findActiveByAtmId(atmId);

        cassetteMap.clear();
        for (AtmCassette cassette : cassettes) {
            cassetteMap.put(cassette.getDenomination(), cassette);
        }

        log.info("Loaded {} active cassettes for ATM: {}", cassettes.size(), atmId);
    }

    /**
     * Get ATM ID
     */
    public String getAtmId() {
        return atmId;
    }

    /**
     * Get total cash value
     */
    public BigDecimal getTotalCash() {
        BigDecimal total = BigDecimal.ZERO;
        for (AtmCassette cassette : cassetteMap.values()) {
            BigDecimal cassetteValue = BigDecimal.valueOf(cassette.getDenomination())
                    .multiply(BigDecimal.valueOf(cassette.getNoteCount()));
            total = total.add(cassetteValue);
        }
        return total;
    }

    /**
     * Check if ATM can dispense requested amount
     */
    public boolean canDispense(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }

        Map<Integer, Integer> breakdown = calculateNoteBreakdown(amount);
        return breakdown != null && !breakdown.isEmpty();
    }

    /**
     * Calculate note breakdown for amount using greedy algorithm
     * Returns null if amount cannot be dispensed
     */
    public Map<Integer, Integer> calculateNoteBreakdown(BigDecimal amount) {
        int amountInt = amount.intValue();

        // Get available denominations sorted DESC (2000, 500, 200, 100)
        List<Integer> denoms = new ArrayList<>(cassetteMap.keySet());
        denoms.sort(Collections.reverseOrder());

        Map<Integer, Integer> breakdown = new LinkedHashMap<>();

        for (int denom : denoms) {
            AtmCassette cassette = cassetteMap.get(denom);

            if (!cassette.getIsActive())
                continue;

            int needed = amountInt / denom;
            int available = cassette.getNoteCount();
            int toDispense = Math.min(needed, available);

            if (toDispense > 0) {
                breakdown.put(denom, toDispense);
                amountInt -= (toDispense * denom);
            }

            if (amountInt == 0)
                break;
        }

        // If amount not fully dispensed, return null
        if (amountInt > 0) {
            log.warn("Cannot dispense exact amount. Remaining: {}", amountInt);
            return null;
        }

        return breakdown;
    }

    /**
     * Dispense notes (for withdrawal)
     * Records transaction and updates cassettes
     */
    public synchronized void dispenseNotes(Map<Integer, Integer> breakdown, String referenceId) {
        log.info("Dispensing notes for reference: {}", referenceId);
        processTransaction(breakdown, referenceId, TransactionType.DISPENSE,
                (cassette, count) -> cassette.canDispense(count),
                (previous, count) -> previous - count,
                "Customer withdrawal");
    }

    /**
     * Accept notes (for deposit)
     * Records transaction and updates cassettes
     */
    public synchronized void acceptNotes(Map<Integer, Integer> breakdown, String referenceId) {
        log.info("Accepting notes for reference: {}", referenceId);
        processTransaction(breakdown, referenceId, TransactionType.ACCEPT,
                (cassette, count) -> cassette.canAcceptNotes(count),
                (previous, count) -> previous + count,
                "Customer deposit");
    }

    /**
     * Internal unified method for processing note transactions (Dispense/Accept)
     */
    private void processTransaction(Map<Integer, Integer> breakdown, String referenceId,
            TransactionType type,
            BiPredicate<AtmCassette, Integer> validation,
            java.util.function.BiFunction<Integer, Integer, Integer> countCalculator,
            String description) {

        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            int denomination = entry.getKey();
            int count = entry.getValue();

            AtmCassette cassette = cassetteMap.get(denomination);
            if (cassette == null || !validation.test(cassette, count)) {
                throw new RuntimeException(
                        "Cannot " + type.name().toLowerCase() + " " + count + " notes of " + denomination);
            }

            int previousCount = cassette.getNoteCount();
            int newCount = countCalculator.apply(previousCount, count);

            // Update cassette in database
            cassetteDao.updateNoteCount(cassette.getId(), newCount);

            // Record transaction
            transactionDao.appendTransaction(
                    atmId, cassette.getId(), denomination,
                    type, count,
                    previousCount, newCount,
                    referenceId, null, description);

            // Update in-memory cassette
            cassette.setNoteCount(newCount);

            // Check for low cash alert (only for dispense)
            if (type == TransactionType.DISPENSE && cassette.isLowCash()
                    && !alertDao.hasActiveAlert(cassette.getId())) {
                createLowCashAlert(cassette);
            }

            log.info("{} {} x {} notes for cassette {}", type, count, denomination, cassette.getId());
        }

        // Refresh inventory
        loadInventory();
    }

    /**
     * Replenish cassette (engineer operation)
     */
    public synchronized void replenishCassette(int denomination, int count, String engineerId) {
        log.info("Replenishing cassette {} with {} notes by engineer {}",
                denomination, count, engineerId);

        AtmCassette cassette = cassetteMap.get(denomination);
        if (cassette == null) {
            throw new RuntimeException("No cassette found for denomination: " + denomination);
        }

        int previousCount = cassette.getNoteCount();
        int newCount = previousCount + count;

        if (newCount > cassette.getMaxCapacity()) {
            throw new RuntimeException("Replenishment would exceed capacity");
        }

        // Update cassette
        cassetteDao.recordReplenishment(cassette.getId(), newCount);

        // Record transaction
        transactionDao.appendTransaction(
                atmId, cassette.getId(), denomination,
                TransactionType.REPLENISH, count,
                previousCount, newCount,
                null, engineerId, "Cassette replenishment");

        // Update in-memory
        cassette.setNoteCount(newCount);

        // Resolve any active low cash alerts
        List<LowCashAlert> alerts = alertDao.findActiveByAtmId(atmId);
        for (LowCashAlert alert : alerts) {
            if (alert.getCassetteId().equals(cassette.getId())) {
                alertDao.resolve(alert.getId());
                log.info("Resolved low cash alert {} after replenishment", alert.getId());
            }
        }

        // Refresh inventory
        loadInventory();
    }

    /**
     * Get cassettes with low cash
     */
    public List<AtmCassette> getLowCassettes() {
        return cassetteMap.values().stream()
                .filter(AtmCassette::isLowCash)
                .toList();
    }

    /**
     * Get all active cassettes
     */
    public List<AtmCassette> getAllCassettes() {
        return new ArrayList<>(cassetteMap.values());
    }

    /**
     * Create low cash alert
     */
    private void createLowCashAlert(AtmCassette cassette) {
        LowCashAlert alert = LowCashAlert.builder()
                .atmId(atmId)
                .cassetteId(cassette.getId())
                .denomination(cassette.getDenomination())
                .currentCount(cassette.getNoteCount())
                .minThreshold(cassette.getMinThreshold())
                .alertStatus(com.finsync.bsync_atm.domain.enums.AlertStatus.ACTIVE)
                .build();

        Long alertId = alertDao.save(alert);
        log.warn("Created low cash alert {} for cassette {} (denomination: {})",
                alertId, cassette.getId(), cassette.getDenomination());
    }

    /**
     * Get active low cash alerts
     */
    public List<LowCashAlert> getActiveLowCashAlerts() {
        return alertDao.findActiveByAtmId(atmId);
    }

    // ========== ENGINEER CASSETTE MANAGEMENT METHODS ==========

    /**
     * Fill a cassette to its maximum capacity
     * @param cassetteId The cassette ID to fill
     * @param engineerId The engineer performing the operation
     */
    public synchronized void fillCassetteToCapacity(Long cassetteId, String engineerId) {
        log.info("Filling cassette {} to capacity by engineer {}", cassetteId, engineerId);

        AtmCassette cassette = findCassetteById(cassetteId);
        if (cassette == null) {
            throw new RuntimeException("Cassette not found: " + cassetteId);
        }

        int previousCount = cassette.getNoteCount();
        int newCount = cassette.getMaxCapacity();
        int added = newCount - previousCount;

        if (added <= 0) {
            log.info("Cassette {} is already at capacity", cassetteId);
            return;
        }

        // Update cassette in database
        cassetteDao.fillToCapacity(cassetteId);

        // Record transaction
        transactionDao.appendTransaction(
                atmId, cassetteId, cassette.getDenomination(),
                TransactionType.REPLENISH, added,
                previousCount, newCount,
                null, engineerId, "Fill to max capacity");

        // Update in-memory
        cassette.setNoteCount(newCount);

        // Resolve any active low cash alerts
        resolveAlertForCassette(cassette);

        // Refresh inventory
        loadInventory();

        log.info("Filled cassette {} from {} to {} notes", cassetteId, previousCount, newCount);
    }

    /**
     * Empty a cassette (remove all notes)
     * @param cassetteId The cassette ID to empty
     * @param engineerId The engineer performing the operation
     */
    public synchronized void emptyCassette(Long cassetteId, String engineerId) {
        log.info("Emptying cassette {} by engineer {}", cassetteId, engineerId);

        AtmCassette cassette = findCassetteById(cassetteId);
        if (cassette == null) {
            throw new RuntimeException("Cassette not found: " + cassetteId);
        }

        int previousCount = cassette.getNoteCount();
        
        if (previousCount == 0) {
            log.info("Cassette {} is already empty", cassetteId);
            return;
        }

        // Update cassette in database
        cassetteDao.updateNoteCount(cassetteId, 0);

        // Record transaction (using MANUAL_ADJUSTMENT for emptying)
        transactionDao.appendTransaction(
                atmId, cassetteId, cassette.getDenomination(),
                TransactionType.MANUAL_ADJUSTMENT, previousCount,
                previousCount, 0,
                null, engineerId, "Cassette emptied by engineer");

        // Update in-memory
        cassette.setNoteCount(0);

        // This will likely trigger a low cash alert
        if (cassette.getIsActive() && !alertDao.hasActiveAlert(cassetteId)) {
            createLowCashAlert(cassette);
        }

        // Refresh inventory
        loadInventory();

        log.info("Emptied cassette {} (removed {} notes)", cassetteId, previousCount);
    }

    /**
     * Update minimum threshold for a cassette
     * @param cassetteId The cassette ID
     * @param newThreshold The new minimum threshold value
     */
    public synchronized void updateCassetteMinThreshold(Long cassetteId, int newThreshold) {
        log.info("Updating min threshold for cassette {} to {}", cassetteId, newThreshold);

        if (newThreshold < 0) {
            throw new RuntimeException("Threshold cannot be negative");
        }

        AtmCassette cassette = findCassetteById(cassetteId);
        if (cassette == null) {
            throw new RuntimeException("Cassette not found: " + cassetteId);
        }

        if (newThreshold > cassette.getMaxCapacity()) {
            throw new RuntimeException("Threshold cannot exceed max capacity");
        }

        cassetteDao.updateMinThreshold(cassetteId, newThreshold);
        cassette.setMinThreshold(newThreshold);

        // Check if this triggers a new low cash alert
        if (cassette.isLowCash() && !alertDao.hasActiveAlert(cassetteId)) {
            createLowCashAlert(cassette);
        } else if (!cassette.isLowCash()) {
            resolveAlertForCassette(cassette);
        }

        log.info("Updated min threshold for cassette {} to {}", cassetteId, newThreshold);
    }

    /**
     * Enable or disable a cassette
     * @param cassetteId The cassette ID
     * @param isActive Whether the cassette should be active
     */
    public synchronized void updateCassetteIsActive(Long cassetteId, boolean isActive) {
        log.info("Updating isActive for cassette {} to {}", cassetteId, isActive);

        AtmCassette cassette = findCassetteById(cassetteId);
        if (cassette == null) {
            throw new RuntimeException("Cassette not found: " + cassetteId);
        }

        cassetteDao.updateIsActive(cassetteId, isActive);
        cassette.setIsActive(isActive);

        // Resolve alerts if disabling
        if (!isActive) {
            resolveAlertForCassette(cassette);
        }

        // Reload cassettes to update map
        loadCassettes();

        log.info("Updated isActive for cassette {} to {}", cassetteId, isActive);
    }

    /**
     * Add a new cassette with a new denomination
     * @param denomination The note denomination (100, 200, 500, 2000)
     * @param maxCapacity Maximum capacity of the cassette
     * @param minThreshold Minimum threshold for low cash alerts
     * @param isActive Whether the cassette is active
     * @return The created cassette ID
     */
    public synchronized Long addNewCassette(int denomination, int maxCapacity, int minThreshold, boolean isActive) {
        log.info("Adding new cassette for denomination {} to ATM {}", denomination, atmId);

        // Ensure manager is initialized
        if (atmId == null) {
            throw new RuntimeException("CashInventoryManager not initialized. ATM ID is null.");
        }

        // Validate denomination
        if (denomination <= 0) {
            throw new RuntimeException("Invalid denomination");
        }

        // Check if denomination already exists
        if (cassetteDao.existsByAtmIdAndDenomination(atmId, denomination)) {
            throw new RuntimeException("Cassette with denomination " + denomination + " already exists");
        }

        // Validate capacity and threshold
        if (maxCapacity <= 0) {
            throw new RuntimeException("Max capacity must be positive");
        }
        if (minThreshold < 0 || minThreshold > maxCapacity) {
            throw new RuntimeException("Invalid threshold value");
        }

        // Get next slot number
        int slotNumber = cassetteDao.getNextSlotNumber(atmId);

        // Create cassette
        AtmCassette cassette = AtmCassette.builder()
                .atmId(atmId)
                .slotNumber(slotNumber)
                .denomination(denomination)
                .noteCount(0)
                .maxCapacity(maxCapacity)
                .minThreshold(minThreshold)
                .isActive(isActive)
                .build();

        Long cassetteId = cassetteDao.save(cassette);
        cassette.setId(cassetteId);

        // Update in-memory map
        if (isActive) {
            cassetteMap.put(denomination, cassette);
        }

        // Refresh
        loadCassettes();

        log.info("Created new cassette {} with slot {} for denomination {}", cassetteId, slotNumber, denomination);
        return cassetteId;
    }

    /**
     * Delete a cassette (only if empty)
     * @param cassetteId The cassette ID to delete
     */
    public synchronized void deleteCassette(Long cassetteId) {
        log.info("Deleting cassette {}", cassetteId);

        AtmCassette cassette = findCassetteById(cassetteId);
        if (cassette == null) {
            throw new RuntimeException("Cassette not found: " + cassetteId);
        }

        if (cassette.getNoteCount() > 0) {
            throw new RuntimeException("Cannot delete cassette with notes. Please empty it first.");
        }

        // Resolve any alerts
        resolveAlertForCassette(cassette);

        // Delete from database
        cassetteDao.deleteById(cassetteId);

        // Remove from map
        cassetteMap.remove(cassette.getDenomination());

        // Reload
        loadCassettes();

        log.info("Deleted cassette {} (denomination: {})", cassetteId, cassette.getDenomination());
    }

    /**
     * Get all cassettes (including inactive) for management UI
     */
    public List<AtmCassette> getAllCassettesForManagement() {
        return cassetteDao.findByAtmId(atmId);
    }

    /**
     * Find cassette by ID from in-memory or database
     */
    private AtmCassette findCassetteById(Long cassetteId) {
        // First check in-memory map
        for (AtmCassette cassette : cassetteMap.values()) {
            if (cassette.getId().equals(cassetteId)) {
                return cassette;
            }
        }
        // Fallback to database
        return cassetteDao.findById(cassetteId).orElse(null);
    }

    /**
     * Resolve any active alert for a cassette
     */
    private void resolveAlertForCassette(AtmCassette cassette) {
        List<LowCashAlert> alerts = alertDao.findActiveByAtmId(atmId);
        for (LowCashAlert alert : alerts) {
            if (alert.getCassetteId().equals(cassette.getId())) {
                alertDao.resolve(alert.getId());
                log.info("Resolved low cash alert {} for cassette {}", alert.getId(), cassette.getId());
            }
        }
    }
}
