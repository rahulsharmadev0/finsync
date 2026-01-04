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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.math.BigDecimal;
import java.util.*;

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
public class CashInventoryManager {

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

    @Autowired
    public CashInventoryManager(
            IAtmSessionManager atmSessionManager,
            CashInventoryDao inventoryDao,
            CassetteDao cassetteDao,
            CassetteTransactionDao transactionDao,
            LowCashAlertDao alertDao) {

        this.atmSessionManager = atmSessionManager;
        this.inventoryDao = inventoryDao;
        this.cassetteDao = cassetteDao;
        this.transactionDao = transactionDao;
        this.alertDao = alertDao;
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
     * Called automatically after bean construction
     */
    @PostConstruct
    private void initialize() {
        this.atmId = atmSessionManager.getBoundAtmId();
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

        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            int denomination = entry.getKey();
            int count = entry.getValue();

            AtmCassette cassette = cassetteMap.get(denomination);
            if (cassette == null || !cassette.canDispense(count)) {
                throw new RuntimeException("Cannot dispense " + count + " notes of " + denomination);
            }

            int previousCount = cassette.getNoteCount();
            int newCount = previousCount - count;

            // Update cassette in database
            cassetteDao.updateNoteCount(cassette.getId(), newCount);

            // Record transaction
            transactionDao.appendTransaction(
                    atmId, cassette.getId(), denomination,
                    TransactionType.DISPENSE, count,
                    previousCount, newCount,
                    referenceId, null, "Customer withdrawal");

            // Update in-memory cassette
            cassette.setNoteCount(newCount);

            // Check for low cash alert
            if (cassette.isLowCash() && !alertDao.hasActiveAlert(cassette.getId())) {
                createLowCashAlert(cassette);
            }

            log.info("Dispensed {} x {} notes from cassette {}", count, denomination, cassette.getId());
        }

        // Refresh inventory
        loadInventory();
    }

    /**
     * Accept notes (for deposit)
     * Records transaction and updates cassettes
     */
    public synchronized void acceptNotes(Map<Integer, Integer> breakdown, String referenceId) {
        log.info("Accepting notes for reference: {}", referenceId);

        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            int denomination = entry.getKey();
            int count = entry.getValue();

            AtmCassette cassette = cassetteMap.get(denomination);
            if (cassette == null || !cassette.canAcceptNotes(count)) {
                throw new RuntimeException("Cannot accept " + count + " notes of " + denomination);
            }

            int previousCount = cassette.getNoteCount();
            int newCount = previousCount + count;

            // Update cassette in database
            cassetteDao.updateNoteCount(cassette.getId(), newCount);

            // Record transaction
            transactionDao.appendTransaction(
                    atmId, cassette.getId(), denomination,
                    TransactionType.ACCEPT, count,
                    previousCount, newCount,
                    referenceId, null, "Customer deposit");

            // Update in-memory cassette
            cassette.setNoteCount(newCount);

            log.info("Accepted {} x {} notes into cassette {}", count, denomination, cassette.getId());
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
}
