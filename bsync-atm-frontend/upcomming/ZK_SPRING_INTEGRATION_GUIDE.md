# ZK Spring Integration Guide for ATM Cash Management System
## Proper Implementation per ZK Spring Documentation

**Date:** January 3, 2026  
**Reference:** ZK Spring Essentials Documentation  
**Audience:** Frontend Developers, Spring Configuration Specialists

---

## 📋 Overview

This guide ensures the ATM Cash Management System uses **ZK Spring integration properly** according to official ZK Spring documentation. The focus is on:

1. **ZK Custom Scopes** - `desktop`, `execution`, `webapp`, `page`, `idspace`
2. **Spring Bean Injection** - `@Autowired`, `@Component`, `@Scope`
3. **ZK Component Injection** - `@Wire` for ZK components, `@Autowired` for Spring beans
4. **Session-Scoped Beans** - CashInventoryManager per-ATM isolation

---

## 🏗️ Current Architecture Status

### What Exists (Correct)

✅ **Spring Framework Integration:**
- Spring ContextLoaderListener configured in web.xml
- applicationContext.xml with basic bean configuration
- Spring Security integration

❌ **Missing ZK Spring Core Features:**
- NO `zksp:zk-config/` namespace declaration
- NO ZK custom scopes enabled
- NO DelegatingVariableResolver for EL expressions
- NO desktop-scoped or execution-scoped beans

---

## ⚙️ Phase 1: Enable ZK Custom Scopes

### Step 1.1: Update applicationContext.xml (XML Configuration)

**File:** `bsync-atm-frontend/src/main/webapp/WEB-INF/applicationContext.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<beans xmlns="http://www.springframework.org/schema/beans"
       xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
       xmlns:aop="http://www.springframework.org/schema/aop"
       xmlns:zksp="http://www.zkoss.org/2008/zkspring/core"
       xsi:schemaLocation="http://www.springframework.org/schema/beans 
                           http://www.springframework.org/schema/beans/spring-beans-3.0.xsd
                           http://www.springframework.org/schema/aop 
                           http://www.springframework.org/schema/aop/spring-aop-2.0.xsd
                           http://www.zkoss.org/2008/zkspring/core 
                           http://www.zkoss.org/2008/zkspring/core/zkspring-core-4.0.xsd">

    <!-- ✅ ENABLE ZK CUSTOM SCOPES: desktop, execution, webapp, page, idspace -->
    <zksp:zk-config/>

    <!-- Engineer Authentication Service -->
    <bean id="atmUserDetailsService" 
          class="com.finsync.bsync_atm.zk.AtmUserDetailsService" />

    <!-- Import Spring Security Configuration -->
    <import resource="applicationContext-security.xml" />

    <!-- ===== ATM CORE BEANS (Shared across sessions) ===== -->
    
    <!-- ATM Configuration - Singleton, ATM-specific -->
    <bean id="atmConfig" 
          class="com.finsync.bsync_atm.logic.config.AtmConfig" 
          scope="singleton" />

    <!-- Gateway gRPC Client - Singleton, shared by all ATMs -->
    <bean id="gatewayGrpcClient" 
          class="com.finsync.bsync_atm.logic.service.GatewayGrpcClient" 
          scope="singleton" />

    <!-- ===== PER-ATM SESSION BEANS (Desktop Scope) ===== -->
    
    <!-- CashInventoryManager - One per ZK Session (= One per ATM)
         
         CRITICAL: Desktop scope ensures:
         - Each ATM (each ZK Session) gets its own instance
         - No cross-ATM data leakage
         - Automatic cleanup when session ends
         
         Usage: @Autowired CashInventoryManager cashInventory
    -->
    <bean id="cashInventoryManager" 
          class="com.finsync.bsync_atm.logic.service.CashInventoryManager"
          scope="desktop">
        <constructor-arg ref="atmConfig" />
    </bean>

    <!-- ATM Session Manager - One per customer within an ATM session
         
         Stores:
         - Authenticated customer info
         - Current session token
         - Encrypted PIN
         - Cached balance
         - Last transaction response
         
         SCOPE: desktop (ZK custom scope = HTTP session for ATM)
    -->
    <bean id="atmSessionManager"
          class="com.finsync.bsync_atm.logic.service.AtmSessionManager"
          scope="desktop" />

    <!-- ===== DATA ACCESS LAYER (Singleton) ===== -->
    
    <!-- JDBC DAOs for Cash Management - Stateless, thread-safe -->
    <bean id="cashInventoryDao"
          class="com.finsync.bsync_atm.domain.dao.CashInventoryDao"
          scope="singleton">
        <constructor-arg ref="dataSource" />
    </bean>

    <bean id="cassetteDao"
          class="com.finsync.bsync_atm.domain.dao.CassetteDao"
          scope="singleton">
        <constructor-arg ref="dataSource" />
    </bean>

    <bean id="cassetteTransactionDao"
          class="com.finsync.bsync_atm.domain.dao.CassetteTransactionDao"
          scope="singleton">
        <constructor-arg ref="dataSource" />
    </bean>

    <bean id="lowCashAlertDao"
          class="com.finsync.bsync_atm.domain.dao.LowCashAlertDao"
          scope="singleton">
        <constructor-arg ref="dataSource" />
    </bean>

    <!-- Database DataSource -->
    <bean id="dataSource"
          class="org.springframework.jdbc.datasource.DriverManagerDataSource"
          scope="singleton">
        <property name="driverClassName" value="com.mysql.cj.jdbc.Driver" />
        <property name="url" value="jdbc:mysql://localhost:3306/atm_local_db" />
        <property name="username" value="root" />
        <property name="password" value="password" />
    </bean>

</beans>
```

**Key Changes:**
1. ✅ Added `xmlns:zksp="http://www.zkoss.org/2008/zkspring/core"` namespace
2. ✅ Added XSD location for zkspring-core-4.0.xsd
3. ✅ Added `<zksp:zk-config/>` to enable ZK custom scopes
4. ✅ Defined `cashInventoryManager` with `scope="desktop"`
5. ✅ Defined `atmSessionManager` with `scope="desktop"`
6. ✅ Database configuration for local ATM MySQL instance

---

## 🎯 Phase 2: Update CashInventoryManager for ZK Spring

### Original Issue (Singleton Anti-Pattern)

```java
// ❌ WRONG - All ATMs share same instance
public class CashInventoryManager {
    private static CashInventoryManager instance;
    
    public static CashInventoryManager getInstance() {
        if (instance == null) {
            instance = new CashInventoryManager();
        }
        return instance;
    }
}
```

### Correct Implementation (Desktop-Scoped Spring Bean)

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/service/CashInventoryManager.java`

```java
package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.domain.dao.*;
import com.finsync.bsync_atm.domain.model.*;
import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bsync_atm.logic.exception.InsufficientNotesException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Scope;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Manages LOCAL ATM cash inventory (denominations/cassettes).
 * 
 * ✅ DESIGN: ZK Desktop-Scoped Spring Bean
 * - One instance per ZK Session (= One per ATM)
 * - Automatic cleanup when session ends
 * - Thread-safe via Spring framework
 * 
 * Per ATM Server Spec - MUST DO:
 * - Track available denominations
 * - Dispense correct notes for withdrawal
 * - Update note counts post-transaction
 * - Decline transactions if insufficient notes
 * - Engineer UI: allow note replenishment
 * 
 * @author Banking System
 * @since 2026-01-03
 */
@Component("cashInventoryManager")
@Scope("desktop")  // ✅ ZK CUSTOM SCOPE: One per ATM session
public class CashInventoryManager {
    
    private static final Logger log = LoggerFactory.getLogger(CashInventoryManager.class);
    private static final int[] DENOMINATIONS = {2000, 500, 200, 100};
    
    // Dependencies injected via Spring
    private final AtmConfig atmConfig;
    private final CashInventoryDao inventoryDao;
    private final CassetteDao cassetteDao;
    private final CassetteTransactionDao transactionDao;
    private final LowCashAlertDao lowCashAlertDao;
    
    // ATM-specific state (loaded on initialization)
    private String atmId;
    private AtmCashInventory inventory;
    
    /**
     * Constructor - Spring injects all dependencies.
     * Called ONCE per ATM (per ZK Session).
     */
    @Autowired
    public CashInventoryManager(
            AtmConfig atmConfig,
            CashInventoryDao inventoryDao,
            CassetteDao cassetteDao,
            CassetteTransactionDao transactionDao,
            LowCashAlertDao lowCashAlertDao) {
        
        this.atmConfig = atmConfig;
        this.inventoryDao = inventoryDao;
        this.cassetteDao = cassetteDao;
        this.transactionDao = transactionDao;
        this.lowCashAlertDao = lowCashAlertDao;
        
        // Initialize ATM-specific data
        initialize();
    }
    
    /**
     * Initialize - Load ATM ID and inventory from database.
     * Called automatically by Spring when bean is created.
     */
    private void initialize() {
        this.atmId = atmConfig.getAtmId();
        log.info("✅ Initializing CashInventoryManager for ATM: {}", atmId);
        
        // Load from database or create default
        Optional<AtmCashInventory> opt = inventoryDao.findByAtmId(atmId);
        if (opt.isPresent()) {
            this.inventory = opt.get();
            log.info("✅ Loaded existing inventory for ATM-{}: ₹{}",
                    atmId, inventory.getTotalCashValue());
        } else {
            this.inventory = initializeDefaultInventory();
            log.info("✅ Initialized default inventory for ATM-{}: ₹{}",
                    atmId, inventory.getTotalCashValue());
        }
    }
    
    /**
     * Get ATM ID - identifies which ATM this bean belongs to.
     */
    public String getAtmId() {
        return atmId;
    }
    
    /**
     * Calculate optimal note breakdown using greedy algorithm.
     * 
     * Example:
     *   Amount: ₹5,000
     *   Available: ₹2000 (3), ₹500 (5), ₹200 (10), ₹100 (20)
     *   Result: {2000: 2, 500: 2} (4 notes total, not 10+)
     * 
     * @param amount Amount to dispense
     * @return Map of denomination → note count
     * @throws InsufficientNotesException if exact amount impossible
     */
    public Map<Integer, Integer> calculateNoteBreakdown(BigDecimal amount) {
        int remainingAmount = amount.intValue();
        Map<Integer, Integer> breakdown = new LinkedHashMap<>();
        
        // Sort cassettes by denomination (highest first)
        List<AtmCassette> sortedCassettes = inventory.getCassettes().stream()
                .filter(AtmCassette::isActive)
                .sorted((a, b) -> Integer.compare(b.getDenomination(), a.getDenomination()))
                .toList();
        
        for (AtmCassette cassette : sortedCassettes) {
            int denomination = cassette.getDenomination();
            int availableNotes = cassette.getNoteCount();
            
            if (availableNotes <= 0 || denomination > remainingAmount) {
                continue;
            }
            
            int notesNeeded = remainingAmount / denomination;
            int notesToDispense = Math.min(notesNeeded, availableNotes);
            
            if (notesToDispense > 0) {
                breakdown.put(denomination, notesToDispense);
                remainingAmount -= (notesToDispense * denomination);
            }
            
            if (remainingAmount == 0) break;
        }
        
        if (remainingAmount > 0) {
            log.warn("Cannot dispense exact amount. ATM-{}, Amount: ₹{}, Remaining: ₹{}",
                    atmId, amount, remainingAmount);
            throw new InsufficientNotesException(
                "Cannot dispense exact amount of ₹" + amount + 
                ". Remaining: ₹" + remainingAmount);
        }
        
        log.info("✅ Note breakdown for ATM-{}, Amount ₹{}: {}",
                atmId, amount, breakdown);
        return breakdown;
    }
    
    /**
     * Check if withdrawal amount can be dispensed.
     * 
     * @param amount Amount to check
     * @return true if exact amount can be dispensed
     */
    public boolean canDispense(BigDecimal amount) {
        try {
            calculateNoteBreakdown(amount);
            return true;
        } catch (InsufficientNotesException e) {
            log.debug("Cannot dispense ₹{} from ATM-{}: {}",
                    amount, atmId, e.getMessage());
            return false;
        }
    }
    
    /**
     * Dispense notes and update inventory.
     * Called AFTER gateway approval.
     * 
     * Thread-safe: synchronized to ensure atomicity.
     */
    public synchronized void dispenseNotes(Map<Integer, Integer> breakdown) {
        log.info("🔄 Dispensing notes from ATM-{}: {}", atmId, breakdown);
        
        // Update in-memory state
        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            int denomination = entry.getKey();
            int count = entry.getValue();
            
            AtmCassette cassette = getCassetteByDenomination(denomination);
            if (cassette == null) {
                throw new IllegalStateException(
                    "No cassette for denomination: ₹" + denomination);
            }
            
            cassette.dispenseNotes(count);
            log.info("  ✅ Dispensed {} × ₹{} from ATM-{}", count, denomination, atmId);
        }
        
        // Persist to database (scoped to atmId)
        inventory.setLastUpdated(LocalDateTime.now());
        inventory.recalculateTotalCash();
        inventoryDao.save(atmId, inventory);
        
        // Log transaction for audit trail
        logTransactions(breakdown, TransactionType.DISPENSE);
        
        // Check for low-cash alerts
        checkAndCreateLowCashAlerts();
    }
    
    /**
     * Accept deposited notes and update inventory.
     * 
     * @param breakdown Map of denomination → note count
     */
    public synchronized void acceptNotes(Map<Integer, Integer> breakdown) {
        log.info("🔄 Accepting notes into ATM-{}: {}", atmId, breakdown);
        
        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            int denomination = entry.getKey();
            int count = entry.getValue();
            
            AtmCassette cassette = getCassetteByDenomination(denomination);
            if (cassette == null) {
                throw new IllegalStateException(
                    "No cassette for denomination: ₹" + denomination);
            }
            
            if (cassette.getNoteCount() + count > cassette.getMaxCapacity()) {
                throw new IllegalStateException(
                    String.format("Cassette capacity exceeded for ₹%d: %d + %d > %d",
                            denomination,
                            cassette.getNoteCount(),
                            count,
                            cassette.getMaxCapacity()));
            }
            
            cassette.acceptNotes(count);
            log.info("  ✅ Accepted {} × ₹{} into ATM-{}", count, denomination, atmId);
        }
        
        // Persist changes
        inventory.setLastUpdated(LocalDateTime.now());
        inventory.recalculateTotalCash();
        inventoryDao.save(atmId, inventory);
        
        // Log transaction for audit trail
        logTransactions(breakdown, TransactionType.DEPOSIT);
        
        // Check for low-cash alerts
        checkAndCreateLowCashAlerts();
    }
    
    /**
     * Get current total cash value in this ATM.
     */
    public BigDecimal getTotalCash() {
        return BigDecimal.valueOf(inventory.getTotalCashValue());
    }
    
    /**
     * Get cassettes running low on notes.
     */
    public List<AtmCassette> getLowCassettes() {
        return inventory.getCassettes().stream()
                .filter(AtmCassette::isLow)
                .toList();
    }
    
    /**
     * Get full inventory (for Engineer dashboard).
     */
    public AtmCashInventory getInventory() {
        return inventory;
    }
    
    /**
     * Replenish cassette (Engineer function).
     */
    public synchronized void replenishCassette(int denomination, int noteCount, String engineerId) {
        log.info("🔄 Engineer {} replenishing {} × ₹{} in ATM-{}",
                engineerId, noteCount, denomination, atmId);
        
        AtmCassette cassette = getCassetteByDenomination(denomination);
        if (cassette == null) {
            throw new IllegalArgumentException(
                "Invalid denomination: ₹" + denomination);
        }
        
        int newCount = cassette.getNoteCount() + noteCount;
        if (newCount > cassette.getMaxCapacity()) {
            throw new IllegalStateException(
                String.format("Exceeds capacity: %d (max: %d)",
                        newCount,
                        cassette.getMaxCapacity()));
        }
        
        cassette.setNoteCount(newCount);
        inventory.setLastUpdated(LocalDateTime.now());
        inventory.recalculateTotalCash();
        inventoryDao.save(atmId, inventory);
        
        // Log replenishment transaction
        CassetteTransaction tx = CassetteTransaction.builder()
                .atmId(atmId)
                .denomination(denomination)
                .noteCount(noteCount)
                .transactionType(TransactionType.REPLENISH)
                .createdBy(engineerId)
                .reason("Engineer replenishment")
                .beforeCount(cassette.getNoteCount() - noteCount)
                .afterCount(cassette.getNoteCount())
                .createdAt(LocalDateTime.now())
                .build();
        
        transactionDao.save(tx);
        log.info("  ✅ Replenished {} × ₹{} in ATM-{}. New count: {}",
                noteCount, denomination, atmId, newCount);
    }
    
    /**
     * Get transaction history for this ATM.
     */
    public List<CassetteTransaction> getTransactionHistory(int limit) {
        return transactionDao.findByAtmIdOrderByCreatedAtDesc(atmId, limit);
    }
    
    // ========== PRIVATE HELPER METHODS ==========
    
    private AtmCassette getCassetteByDenomination(int denomination) {
        return inventory.getCassettes().stream()
                .filter(c -> c.getDenomination() == denomination)
                .findFirst()
                .orElse(null);
    }
    
    private void logTransactions(Map<Integer, Integer> breakdown, TransactionType type) {
        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            CassetteTransaction tx = CassetteTransaction.builder()
                    .atmId(atmId)
                    .denomination(entry.getKey())
                    .noteCount(entry.getValue())
                    .transactionType(type)
                    .createdBy("SYSTEM")
                    .reason(type == TransactionType.DISPENSE ? "Withdrawal" : "Deposit")
                    .createdAt(LocalDateTime.now())
                    .build();
            
            transactionDao.save(tx);
        }
    }
    
    private void checkAndCreateLowCashAlerts() {
        List<AtmCassette> lowCassettes = getLowCassettes();
        
        for (AtmCassette cassette : lowCassettes) {
            // Check if alert already exists and is active
            Optional<LowCashAlert> existing = lowCashAlertDao
                    .findActiveAlertForAtmAndDenomination(atmId, cassette.getDenomination());
            
            if (existing.isEmpty()) {
                LowCashAlert alert = LowCashAlert.builder()
                        .atmId(atmId)
                        .denomination(cassette.getDenomination())
                        .noteCount(cassette.getNoteCount())
                        .threshold(cassette.getMinThreshold())
                        .alertStatus(LowCashAlert.AlertStatus.ACTIVE)
                        .createdAt(LocalDateTime.now())
                        .build();
                
                lowCashAlertDao.save(alert);
                log.warn("⚠️ LOW CASH ALERT: ATM-{}, ₹{} cassette low (count: {})",
                        atmId, cassette.getDenomination(), cassette.getNoteCount());
            }
        }
    }
    
    private AtmCashInventory initializeDefaultInventory() {
        List<AtmCassette> cassettes = Arrays.asList(
            AtmCassette.builder()
                    .atmId(atmId)
                    .denomination(2000)
                    .noteCount(500)
                    .maxCapacity(2000)
                    .minThreshold(50)
                    .isActive(true)
                    .build(),
            AtmCassette.builder()
                    .atmId(atmId)
                    .denomination(500)
                    .noteCount(1000)
                    .maxCapacity(2000)
                    .minThreshold(100)
                    .isActive(true)
                    .build(),
            AtmCassette.builder()
                    .atmId(atmId)
                    .denomination(200)
                    .noteCount(800)
                    .maxCapacity(2000)
                    .minThreshold(100)
                    .isActive(true)
                    .build(),
            AtmCassette.builder()
                    .atmId(atmId)
                    .denomination(100)
                    .noteCount(1500)
                    .maxCapacity(2000)
                    .minThreshold(200)
                    .isActive(true)
                    .build()
        );
        
        AtmCashInventory inventory = AtmCashInventory.builder()
                .atmId(atmId)
                .cassettes(cassettes)
                .lastUpdated(LocalDateTime.now())
                .build();
        
        inventory.recalculateTotalCash();
        inventoryDao.save(atmId, inventory);
        
        return inventory;
    }
}
```

**Key Points:**
- ✅ `@Component("cashInventoryManager")` - Registered in Spring container
- ✅ `@Scope("desktop")` - ZK custom scope (one per ATM session)
- ✅ `@Autowired` - Dependencies injected via Spring
- ✅ Constructor-based injection (better for testing)
- ✅ `atmId` loaded from AtmConfig (ATM-specific)
- ✅ NO static `getInstance()` method

---

## 🎯 Phase 3: Update Composers for Spring Injection

### Example: WithdrawComposer

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/WithdrawComposer.java`

```java
package com.finsync.bsync_atm.ui.pages;

import com.finsync.bsync_atm.logic.service.CashInventoryManager;
import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Composer for ATM Withdrawal Page.
 * 
 * ✅ SPRING INJECTION: @Autowired for Spring beans
 * ✅ ZK INJECTION: @Wire for ZK components
 */
public class WithdrawComposer extends SelectorComposer<Component> {
    
    private static final Logger log = LoggerFactory.getLogger(WithdrawComposer.class);
    
    // ========== SPRING-MANAGED BEANS (Injected) ==========
    
    /** CashInventoryManager - Desktop-scoped, one per ATM session */
    @Autowired
    private CashInventoryManager cashInventory;
    
    /** ATM Session Manager - Desktop-scoped, for customer auth */
    @Autowired
    private AtmSessionManager sessionManager;
    
    /** Gateway gRPC Client - Singleton, shared by all ATMs */
    @Autowired
    private GatewayGrpcClient gatewayClient;
    
    // ========== ZK COMPONENTS (Injected) ==========
    
    @Wire("#withdrawAmount")
    private Textbox withdrawAmountTextbox;
    
    @Wire("#confirmButton")
    private Button confirmButton;
    
    @Wire("#statusLabel")
    private Label statusLabel;
    
    // ========== LIFECYCLE ==========
    
    @Override
    public void doAfterCompose(Component comp) throws Exception {
        super.doAfterCompose(comp);
        
        String atmId = cashInventory.getAtmId();
        log.info("✅ WithdrawComposer initialized for ATM: {}", atmId);
        
        // Register event listeners
        confirmButton.addEventListener("onClick", this::onWithdraw);
    }
    
    // ========== EVENT HANDLERS ==========
    
    /**
     * Handle withdrawal request.
     * 
     * FLOW:
     * 1. Check LOCAL note availability (using CashInventoryManager)
     * 2. Request Gateway approval (using GatewayGrpcClient)
     * 3. If approved, update LOCAL inventory
     * 4. Display receipt
     */
    private void onWithdraw(Event event) {
        String atmId = cashInventory.getAtmId();
        log.info("🔄 Withdrawal request from ATM-{}", atmId);
        
        try {
            // Parse and validate amount
            String amountStr = withdrawAmountTextbox.getValue().trim();
            BigDecimal amount = new BigDecimal(amountStr);
            
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                showError("Amount must be greater than zero");
                return;
            }
            
            if (amount.intValue() % 100 != 0) {
                showError("Amount must be in multiples of ₹100");
                return;
            }
            
            log.info("  Amount: ₹{}", amount);
            
            // STEP 1: Check LOCAL note availability FIRST
            // This ensures we only call Gateway if exact amount can be dispensed
            log.info("  Step 1: Checking local note availability...");
            
            if (!cashInventory.canDispense(amount)) {
                String msg = String.format(
                    "⚠️ ATM-" + atmId + " cannot dispense exact amount of ₹" + amount +
                    ". Please try a different amount.");
                showError(msg);
                return;
            }
            
            // Pre-calculate which notes to dispense
            Map<Integer, Integer> noteBreakdown = cashInventory.calculateNoteBreakdown(amount);
            log.info("  Calculated breakdown: {}", noteBreakdown);
            
            // STEP 2: Request Gateway approval (financial decision)
            log.info("  Step 2: Requesting Gateway approval...");
            
            WithdrawRequest request = WithdrawRequest.newBuilder()
                    .setSessionToken(sessionManager.getSessionToken())
                    .setAmount(amount)
                    .setEncryptedPin(sessionManager.getEncryptedPin())
                    .setAtmId(atmId)
                    .setIdempotencyKey(generateIdempotencyKey())
                    .build();
            
            WithdrawResponse response = gatewayClient.withdraw(request);
            
            if (response.getStatus() != TransactionStatus.SUCCESS) {
                String msg = "Bank declined withdrawal: " + response.getErrorMessage();
                showError(msg);
                return;
            }
            
            log.info("  ✅ Gateway approved!");
            
            // STEP 3: Gateway approved - NOW update LOCAL inventory
            log.info("  Step 3: Updating local inventory...");
            
            try {
                cashInventory.dispenseNotes(noteBreakdown);
                log.info("  ✅ Dispensed notes and updated inventory");
            } catch (Exception e) {
                log.error("Failed to update inventory for ATM-" + atmId, e);
                showError("⚠️ Withdrawal approved but inventory update failed. " +
                        "Contact support.");
                return;
            }
            
            // STEP 4: Show success and receipt
            showSuccess(String.format(
                "✅ Withdrawal successful!%n" +
                "Amount: ₹%s%n" +
                "Dispensed: %s%n" +
                "New Balance: %s",
                amount,
                formatNoteBreakdown(noteBreakdown),
                response.getNewBalance()
            ));
            
            // Navigate to receipt page
            Executions.sendRedirect("/receipt.zul");
            
        } catch (NumberFormatException e) {
            showError("Invalid amount format");
        } catch (Exception e) {
            log.error("Withdrawal failed for ATM-" + cashInventory.getAtmId(), e);
            showError("An error occurred: " + e.getMessage());
        }
    }
    
    // ========== HELPER METHODS ==========
    
    private void showError(String message) {
        statusLabel.setValue("❌ " + message);
        statusLabel.setSclass("error");
    }
    
    private void showSuccess(String message) {
        statusLabel.setValue(message);
        statusLabel.setSclass("success");
    }
    
    private String formatNoteBreakdown(Map<Integer, Integer> breakdown) {
        StringBuilder sb = new StringBuilder();
        for (var entry : breakdown.entrySet()) {
            sb.append(String.format("%d × ₹%d, ", entry.getValue(), entry.getKey()));
        }
        return sb.toString().replaceAll(", $", "");
    }
    
    private String generateIdempotencyKey() {
        return UUID.randomUUID().toString();
    }
}
```

**Key Points:**
- ✅ `@Autowired CashInventoryManager` - Spring injection
- ✅ `@Autowired AtmSessionManager` - Spring injection
- ✅ `@Autowired GatewayGrpcClient` - Spring injection
- ✅ `@Wire` - ZK component injection
- ✅ No static `getInstance()` calls
- ✅ Clear separation of concerns (Spring beans vs ZK components)

---

## 📝 Phase 4: Enable DelegatingVariableResolver for ZUML

**File:** `bsync-atm-frontend/src/main/webapp/withdraw.zul`

```xml
<?page title="ATM Withdrawal" contentType="text/html;charset=UTF-8"?>
<?variable-resolver class="org.zkoss.zkplus.spring.DelegatingVariableResolver"?>
<?link rel="stylesheet" type="text/css" href="/theme/style.css"?>

<window title="Cash Withdrawal" border="normal" width="400px"
        apply="com.finsync.bsync_atm.ui.pages.WithdrawComposer">
    
    <!-- Access Spring Beans via EL expressions -->
    <!-- CashInventoryManager is automatically injected into Composer via @Autowired -->
    
    <vbox spacing="10px">
        <label value="Enter withdrawal amount (multiples of ₹100):" />
        
        <textbox id="withdrawAmount" 
                 placeholder="e.g., 1000" 
                 width="100%" />
        
        <hbox spacing="5px">
            <button id="confirmButton" label="Withdraw" 
                    sclass="btn-primary" />
            <button id="cancelButton" label="Cancel" 
                    sclass="btn-secondary" />
        </hbox>
        
        <!-- Status messages -->
        <label id="statusLabel" value="" />
        
        <!-- Display current ATM cash status -->
        <separator />
        <groupbox title="ATM Status">
            <grid>
                <rows>
                    <row>
                        <label value="Total Cash Available:" />
                        <label value="${cashInventory.totalCash}" />
                    </row>
                    <row>
                        <label value="ATM ID:" />
                        <label value="${cashInventory.atmId}" />
                    </row>
                </rows>
            </grid>
        </groupbox>
    </vbox>
</window>
```

**Key Points:**
- ✅ `<?variable-resolver class="org.zkoss.zkplus.spring.DelegatingVariableResolver"?>`
- ✅ Access Spring beans via EL expressions: `${cashInventory.totalCash}`
- ✅ Composer's `@Autowired` beans are automatically available in ZUML

---

## 🔧 Phase 5: Required Dependencies in pom.xml

```xml
<!-- ZK Framework -->
<dependency>
    <groupId>org.zkoss.zk</groupId>
    <artifactId>zk</artifactId>
    <version>10.0.0</version>
</dependency>

<!-- ZK Spring Integration (MUST HAVE) -->
<dependency>
    <groupId>org.zkoss.zk</groupId>
    <artifactId>zkspring-core</artifactId>
    <version>4.0.0</version>
</dependency>

<!-- Spring Framework -->
<dependency>
    <groupId>org.springframework</groupId>
    <artifactId>spring-core</artifactId>
    <version>5.3.2</version>
</dependency>

<dependency>
    <groupId>org.springframework</groupId>
    <artifactId>spring-context</artifactId>
    <version>5.3.2</version>
</dependency>

<dependency>
    <groupId>org.springframework</groupId>
    <artifactId>spring-web</artifactId>
    <version>5.3.2</version>
</dependency>

<!-- MySQL JDBC Driver (for local ATM database) -->
<dependency>
    <groupId>mysql</groupId>
    <artifactId>mysql-connector-java</artifactId>
    <version>8.0.33</version>
</dependency>

<!-- Lombok (for DTOs) -->
<dependency>
    <groupId>org.projectlombok</groupId>
    <artifactId>lombok</artifactId>
    <version>1.18.30</version>
    <scope>provided</scope>
</dependency>

<!-- SLF4J & Logback -->
<dependency>
    <groupId>org.slf4j</groupId>
    <artifactId>slf4j-api</artifactId>
    <version>1.7.36</version>
</dependency>

<dependency>
    <groupId>ch.qos.logback</groupId>
    <artifactId>logback-classic</artifactId>
    <version>1.2.11</version>
</dependency>
```

---

## 📊 Summary: ZK Spring Integration Checklist

| Item | Status | Location |
|------|--------|----------|
| ✅ ZK Custom Scopes Enabled | Implement | applicationContext.xml |
| ✅ CashInventoryManager (Desktop-scoped) | Implement | CashInventoryManager.java |
| ✅ AtmSessionManager (Desktop-scoped) | Implement | AtmSessionManager.java |
| ✅ DAOs (Singleton-scoped) | Implement | DAO classes |
| ✅ WithdrawComposer (@Autowired) | Implement | WithdrawComposer.java |
| ✅ DepositComposer (@Autowired) | Implement | DepositComposer.java |
| ✅ ZUML DelegatingVariableResolver | Implement | All .zul files |
| ✅ zkspring-core dependency | Add to pom.xml | pom.xml |
| ✅ Spring bean configuration | Update | applicationContext.xml |

---

## 🎓 Key Differences: Before vs After

### Before (Incorrect)

```java
// ❌ WRONG
public class CashInventoryManager {
    private static CashInventoryManager instance;
    
    public static CashInventoryManager getInstance() {
        // All ATMs share same instance
        return instance;
    }
}

// ❌ In Composer
CashInventoryManager mgr = CashInventoryManager.getInstance();  // Wrong!
```

### After (Correct per ZK Spring)

```java
// ✅ CORRECT
@Component("cashInventoryManager")
@Scope("desktop")  // ZK custom scope
public class CashInventoryManager {
    
    @Autowired
    public CashInventoryManager(AtmConfig atmConfig, CashInventoryDao dao) {
        // Each ATM gets its own instance
    }
}

// ✅ In Composer
@Autowired
private CashInventoryManager cashInventory;  // Spring injects!
```

---

## 📚 ZK Spring Reference

| Scope | Use Case | Lifecycle |
|-------|----------|-----------|
| **Singleton** | Shared resources (config, clients, DAOs) | Application startup → shutdown |
| **Desktop** | ✅ Per-ATM state (CashInventoryManager) | Session start → end |
| **Execution** | Per-request state | Request start → end |
| **Webapp** | Application-wide state | Application startup → shutdown |
| **Page** | Deprecated - use Desktop | Page load → destroy |

**Most Important:** Desktop scope = 1 ZK Session = 1 ATM Machine

---

## ✅ Verification Steps

1. **Check applicationContext.xml**
   - [ ] `<zksp:zk-config/>` is present
   - [ ] zkspring namespace is declared
   - [ ] CashInventoryManager has `scope="desktop"`

2. **Check CashInventoryManager.java**
   - [ ] `@Component` and `@Scope("desktop")` decorators present
   - [ ] `@Autowired` constructor for dependency injection
   - [ ] NO static `getInstance()` method
   - [ ] `atmId` from AtmConfig

3. **Check Composers**
   - [ ] `@Autowired CashInventoryManager` field
   - [ ] NO calls to `getInstance()`
   - [ ] Spring beans in `@Autowired`, ZK components in `@Wire`

4. **Check ZUML Files**
   - [ ] `<?variable-resolver class="org.zkoss.zkplus.spring.DelegatingVariableResolver"?>`
   - [ ] Can access Spring beans via `${beanName.property}`

5. **Check web.xml**
   - [ ] `ContextLoaderListener` configured

6. **Test Multi-ATM Scenario**
   - [ ] Open 2 browser windows (ATM-001 and ATM-002)
   - [ ] Withdraw from ATM-001, verify ATM-002's inventory unchanged
   - [ ] Confirm isolation works

---

This implementation ensures **proper ZK Spring integration** per official documentation while maintaining **multi-ATM isolation** via ZK custom scopes.
