# ATM Cash Management System - Analysis Report

**Date:** January 3, 2026  
**Analyst:** GitHub Copilot  
**Project:** finsync Banking System

---

## 📊 Executive Summary

This document provides a comprehensive analysis of the ATM cash management implementation in the banking system. The analysis covers both the **Gateway (backend)** and **bsync-atm-frontend** (ATM Server) components, identifying the current implementation state, gaps, and recommendations for improvement.

**Key Finding:** The current implementation is a **functional stub** that handles financial accounting correctly but lacks the physical cash management aspects (denomination tracking, cassette management, note dispensing algorithms) that a real ATM would require.

### ⚠️ Architecture Clarification

Per the ATM Server specification, **denomination/note management is an ATM Server (frontend) responsibility**, NOT a Gateway responsibility:

| Responsibility | Owner | Rationale |
|----------------|-------|-----------|
| Note/Denomination Tracking | **ATM Server** | Physical cash is local to ATM |
| Dispense Logic | **ATM Server** | ATM decides which notes to dispense |
| Note Replenishment UI | **ATM Server** | Engineer dashboard feature |
| Financial Approval | **Gateway** | Bank decides if transaction is allowed |
| Account Debit/Credit | **Gateway** | Bank manages account balances |

---

## 🏗️ Correct Architecture (Per Specification)

### ATM Server Responsibilities (bsync-atm-frontend)

```
┌─────────────────────────────────────────────────────────────────────┐
│                   ATM Server (Stateful Edge / ATM Brain)            │
├─────────────────────────────────────────────────────────────────────┤
│  ✅ MUST DO:                                                        │
│  ├─ ATM Runtime Lifecycle (NOT_READY → UNBOUND → OPERATIONAL...)   │
│  ├─ Session Ownership (1 ZK Session = 1 ATM Machine)               │
│  ├─ UI Rendering (ZK Server-side)                                   │
│  ├─ Orchestration (Collect input → Validate → Call Gateway)        │
│  ├─ ★ Current Note (Denomination) Management ★                     │
│  │   ├─ Track available denominations                               │
│  │   ├─ Dispense correct notes for withdrawal                       │
│  │   ├─ Update note counts post-transaction                         │
│  │   ├─ Decline if insufficient notes                               │
│  │   └─ Engineer UI: Note replenishment                             │
│  └─ Logging & Diagnostics                                           │
│                                                                      │
│  ❌ MUST NOT DO:                                                     │
│  ├─ Create ATM entities                                              │
│  ├─ Perform debit/credit                                             │
│  ├─ Validate PIN correctness                                         │
│  ├─ Generate OTP / mini-statement data                               │
│  └─ Decide transaction success (financial)                           │
└─────────────────────────────────────────────────────────────────────┘
```

### Correct Cash Flow Architecture

```
┌─────────────────────────────────────────────────────────────────────┐
│                    ATM Cash Management Flow                          │
├─────────────────────────────────────────────────────────────────────┤
│                                                                      │
│  ┌────────────────────────────────────┐                             │
│  │  ATM Server (bsync-atm-frontend)   │                             │
│  │  ┌──────────────────────────────┐  │                             │
│  │  │  LOCAL Cash Management       │  │                             │
│  │  │  ├─ CashCassette[]           │  │                             │
│  │  │  │   ├─ ₹2000 notes: 500     │  │                             │
│  │  │  │   ├─ ₹500 notes: 1000     │  │                             │
│  │  │  │   ├─ ₹200 notes: 800      │  │                             │
│  │  │  │   └─ ₹100 notes: 1500     │  │                             │
│  │  │  ├─ calculateDispense()      │  │                             │
│  │  │  └─ updateInventory()        │  │                             │
│  │  └──────────────────────────────┘  │                             │
│  │               │                    │                             │
│  │               ▼                    │                             │
│  │  ┌──────────────────────────────┐  │      gRPC       ┌────────┐ │
│  │  │  Withdrawal Flow:            │  │                  │Gateway │ │
│  │  │  1. User enters amount       │◄─┼──────────────────┤        │ │
│  │  │  2. Check LOCAL notes        │  │                  │ Only:  │ │
│  │  │  3. If OK → Call Gateway     │──┼─────────────────►│ ✓/✗    │ │
│  │  │  4. Gateway approves? ───────┼──┼──────────────────┤ Debit  │ │
│  │  │  5. Dispense notes LOCALLY   │  │                  │ Audit  │ │
│  │  │  6. Update LOCAL inventory   │  │                  └────────┘ │
│  │  └──────────────────────────────┘  │                             │
│  └────────────────────────────────────┘                             │
│                                                                      │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 🏗️ Current Implementation Overview (What Exists Today)

### Backend Components (Gateway) - Current State

| Component | File Location | Function |
|-----------|---------------|----------|
| `Atm` Entity | `gateway/src/main/java/.../domain/entity/Atm.java` | Stores `currentCashBalance` and `totalCashCapacity` as `BigDecimal` |
| `AtmCashDispenseStep` | `gateway/src/main/java/.../atm/execution/steps/AtmCashDispenseStep.java` | Decrements cash balance on withdrawal |
| `AtmCashAcceptStep` | `gateway/src/main/java/.../atm/execution/steps/AtmCashAcceptStep.java` | Increments cash balance on deposit |
| `AtmAvailabilityStep` | `gateway/src/main/java/.../atm/execution/steps/AtmAvailabilityStep.java` | Validates ATM has sufficient cash before withdrawal |
| `AtmTransactionService` | `gateway/src/main/java/.../atm/service/AtmTransactionService.java` | Orchestrates withdrawal/deposit operations |

### Frontend Components (bsync-atm-frontend) - Current State

| Component | File Location | Function |
|-----------|---------------|----------|
| `WithdrawComposer` | `bsync-atm-frontend/src/main/java/.../ui/pages/WithdrawComposer.java` | Collects withdrawal amount, validates multiples of ₹100 |
| `DepositComposer` | `bsync-atm-frontend/src/main/java/.../ui/pages/DepositComposer.java` | Collects deposit amount |
| `ReceiptComposer` | `bsync-atm-frontend/src/main/java/.../ui/pages/ReceiptComposer.java` | Displays transaction receipt |
| `GatewayGrpcClient` | `bsync-atm-frontend/src/main/java/.../logic/service/GatewayGrpcClient.java` | gRPC client for backend communication |

### ⚠️ Architecture Mismatch Identified

**Current Implementation:** Cash management is in Gateway (backend)  
**Correct Per Spec:** Cash management should be in ATM Server (frontend)

---

## 🔍 Detailed Code Analysis

### 1. ATM Entity - Cash Balance Storage

**File:** `gateway/src/main/java/com/finsync/bankingsystem/gateway/domain/entity/Atm.java`

```java
// Cash Management Fields (Lines 87-93)
@Column("total_cash_capacity")
@Builder.Default
private BigDecimal totalCashCapacity = BigDecimal.valueOf(2_000_000);

@Column("current_cash_balance")
@Builder.Default
private BigDecimal currentCashBalance = BigDecimal.ZERO;
```

**Analysis:**
- ✅ Tracks total cash capacity (default: ₹20,00,000)
- ✅ Tracks current cash balance
- ❌ No denomination breakdown
- ❌ No cassette-level tracking

### 2. Cash Dispense Step (Withdrawal)

**File:** `gateway/src/main/java/com/finsync/bankingsystem/gateway/atm/execution/steps/AtmCashDispenseStep.java`

```java
@Override
public Result<Void> execute(AtmExecutionContext ctx) {
    String atmId = ctx.getAtmId();
    BigDecimal amount = (BigDecimal) ctx.get("amount");

    log.info("Dispensing Cash: atmId={}, amount={}", atmId, amount);

    try {
        Atm atm = atmRepository.findById(atmId).orElseThrow();
        atm.markPersisted();
        
        // Simple subtraction - NO denomination logic
        atm.setCurrentCashBalance(atm.getCurrentCashBalance().subtract(amount));
        atmRepository.save(atm);

        return Result.success(null);
    } catch (Exception e) {
        return Result.failure(e);
    }
}
```

**Analysis:**
- ✅ Correctly deducts amount from ATM balance
- ✅ Has compensation logic for rollback
- ❌ No note/denomination calculation
- ❌ No cassette inventory check
- ❌ No "which notes to dispense" logic

### 3. Cash Accept Step (Deposit)

**File:** `gateway/src/main/java/com/finsync/bankingsystem/gateway/atm/execution/steps/AtmCashAcceptStep.java`

```java
@Override
public Result<Void> execute(AtmExecutionContext ctx) {
    String atmId = ctx.getAtmId();
    BigDecimal amount = ctx.get("amount");

    Atm atm = (Atm) ctx.get("atm");
    if (atm == null) {
        atm = atmRepository.findById(atmId)
                .orElseThrow(() -> AtmException.ATM_NOT_FOUND.toException());
    }

    atm.markPersisted();
    
    // Simple addition - NO denomination tracking
    atm.setCurrentCashBalance(atm.getCurrentCashBalance().add(amount));
    atmRepository.save(atm);
    
    log.info("ATM {} cash balance incremented by {}. New Balance: {}", 
             atmId, amount, atm.getCurrentCashBalance());

    return Result.success(null);
}
```

**Analysis:**
- ✅ Correctly adds amount to ATM balance
- ✅ Has compensation logic
- ❌ No tracking of deposited note denominations
- ❌ No cassette inventory update

### 4. Availability Check

**File:** `gateway/src/main/java/com/finsync/bankingsystem/gateway/atm/execution/steps/AtmAvailabilityStep.java`

```java
@Override
public Result<Void> execute(AtmExecutionContext ctx) {
    String atmId = ctx.getAtmId();
    BigDecimal amount = ctx.get("amount");

    Atm atm = atmRepository.findById(atmId)
            .orElseThrow(() -> AtmException.ATM_OUT_OF_CASH.toException());
    
    if (!Boolean.TRUE.equals(atm.getCashWithdrawalEnabled())) {
        return Result.failure(
            AtmException.SERVICE_UNAVAILABLE.toException("Cash withdrawal not enabled"));
    }
    
    // Only checks total balance - not denomination availability
    if (atm.getCurrentCashBalance().compareTo(amount) < 0) {
        return Result.failure(
            AtmException.ATM_OUT_OF_CASH.toException("ATM does not have sufficient cash"));
    }

    return Result.success(null);
}
```

**Analysis:**
- ✅ Validates withdrawal is enabled
- ✅ Checks total cash is sufficient
- ❌ Does NOT verify if exact amount can be dispensed with available denominations
- ❌ Example: ATM has ₹50,000 in ₹2000 notes only, but user requests ₹1,500 → Should fail but won't

### 5. Frontend Withdrawal Flow

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/WithdrawComposer.java`

```java
@Listen("onClick = #withdrawBtn")
public void onWithdraw(Event event) {
    // ... validation ...
    
    if (amount % 100 != 0) {
        AtmMessageBox.showError("Amount must be in multiples of ₹100", "Invalid Amount");
        return;
    }
    
    // Confirm and process
    AtmMessageBox.showConfirm(
        "Withdraw ₹" + String.format("%.2f", amount) + "?",
        "Confirm Withdrawal",
        evt -> {
            if (AtmMessageBox.ON_YES.equals(evt.getName())) {
                processWithdrawal(amount, pin);
            }
        });
}
```

**Analysis:**
- ✅ Validates amount is multiple of ₹100
- ✅ Shows confirmation dialog
- ❌ No selection of preferred denominations
- ❌ No display of note breakdown before confirmation

### 6. Proto Definition - No Denomination Support

**File:** `bsync-atm-frontend/src/main/proto/atm_service.proto`

```protobuf
message WithdrawResponse {
  TransactionStatus status = 1;
  string transaction_id = 2;
  int64 timestamp = 3;
  Amount balance = 4;
  string account_number = 5;
  Amount withdrawn_amount = 6;
  // NO field for dispensed note breakdown
}

message DepositRequest {
  string session_token = 1;
  Amount amount = 2;
  string idempotency_key = 3;
  string encrypted_pin = 4;
  // NO field for deposited note counts
}
```

---

## 🚨 Critical Issues Identified

### Issue 1: No Denomination/Cassette Management

| Aspect | Expected | Actual |
|--------|----------|--------|
| Cassette Tracking | Track notes per denomination (₹100, ₹200, ₹500, ₹2000) | ❌ Not implemented |
| Note Count | Track count of notes in each cassette | ❌ Not implemented |
| Cassette Capacity | Limit max notes per cassette | ❌ Not implemented |

**Impact:** Cannot determine:
- Which notes to dispense
- If exact amount can be provided
- When specific denominations run out

### Issue 2: Stub Implementation - Random Note Calculation

**Current Flow:**
```
User enters ₹5,000 → System deducts ₹5,000 from balance → Done
```

**Expected Flow:**
```
User enters ₹5,000 → System calculates: 2×₹2000 + 2×₹500 → Dispenses notes → Updates cassettes
```

### Issue 3: No Physical Dispense Simulation

Real ATMs have:
- Multiple cassettes (typically 4) with different denominations
- Note counting mechanisms
- Optimal dispensing algorithms (minimize notes dispensed)
- Cassette-level low-cash alerts

### Issue 4: Edge Case Failures

**Scenario:** ATM has ₹1,00,000 but only in ₹2000 notes (50 notes)

| User Request | Current Behavior | Correct Behavior |
|--------------|------------------|------------------|
| ₹1,500 | ✅ Approved (incorrect!) | ❌ Should decline - cannot dispense |
| ₹2,000 | ✅ Approved | ✅ Approved |
| ₹100 | ✅ Approved (incorrect!) | ❌ Should decline |

---

## ✅ Correctness Assessment

| Aspect | Status | Notes |
|--------|--------|-------|
| Balance Tracking | ✅ Works | Tracks total balance correctly |
| Withdrawal Deduction | ✅ Works | Deducts amount from ATM balance |
| Deposit Addition | ✅ Works | Adds amount to ATM balance |
| Denomination Tracking | ❌ Missing | **MAJOR GAP** - Should be in ATM Server |
| Note Dispensing Logic | ❌ Missing | **MAJOR GAP** - Should be in ATM Server |
| Cassette Management | ❌ Missing | **MAJOR GAP** - Should be in ATM Server |
| Note Availability Check | ⚠️ Partial | Only checks total balance |
| Architecture Location | ❌ Wrong | Cash logic is in Gateway, should be in ATM Server |

---

## 📐 Proposed Solution Architecture (Per ATM Server Spec)

### Key Design Principle

> **Cash management is LOCAL to the ATM Server, NOT centralized in Gateway.**
> 
> Per specification: "Current Note (Denomination) Management" is an ATM Server responsibility.

| Component | Owner | Function |
|-----------|-------|----------|
| Note Tracking | **ATM Server** | Track ₹100, ₹200, ₹500, ₹2000 notes locally |
| Dispense Algorithm | **ATM Server** | Calculate which notes to dispense |
| Inventory Update | **ATM Server** | Update counts after transaction |
| Note Availability Check | **ATM Server** | Decline if insufficient notes |
| Replenishment UI | **ATM Server** | Engineer dashboard feature |
| Financial Approval | Gateway | Approve/decline based on account balance |
| Account Debit/Credit | Gateway | Process financial transaction |

### Local Storage: `atm-cash-inventory.json`

Location: `~/.bsync-atm/atm-cash-inventory.json` (persistent local file)

```json
{
  "atmId": "ATM2001001",
  "lastUpdated": "2026-01-03T10:30:00",
  "cassettes": [
    {
      "slotNumber": 1,
      "denomination": 2000,
      "noteCount": 500,
      "maxCapacity": 2000,
      "minThreshold": 50,
      "isActive": true
    },
    {
      "slotNumber": 2,
      "denomination": 500,
      "noteCount": 1000,
      "maxCapacity": 2000,
      "minThreshold": 100,
      "isActive": true
    },
    {
      "slotNumber": 3,
      "denomination": 200,
      "noteCount": 800,
      "maxCapacity": 2000,
      "minThreshold": 100,
      "isActive": true
    },
    {
      "slotNumber": 4,
      "denomination": 100,
      "noteCount": 1500,
      "maxCapacity": 2000,
      "minThreshold": 200,
      "isActive": true
    }
  ],
  "totalCashValue": 2050000
}
```

### New DTO: `CashCassette.java` (ATM Server)

Location: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/dto/`

```java
package com.finsync.bsync_atm.logic.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CashCassette {
    private int slotNumber;
    private int denomination;  // 100, 200, 500, 2000
    private int noteCount;
    private int maxCapacity;
    private int minThreshold;
    private boolean isActive;
    
    public boolean hasNotes(int count) {
        return isActive && noteCount >= count;
    }
    
    public boolean isLow() {
        return noteCount < minThreshold;
    }
    
    public int getAvailableValue() {
        return noteCount * denomination;
    }
    
    public void dispenseNotes(int count) {
        if (!hasNotes(count)) {
            throw new IllegalStateException("Insufficient notes in cassette");
        }
        this.noteCount -= count;
    }
    
    public void acceptNotes(int count) {
        if (noteCount + count > maxCapacity) {
            throw new IllegalStateException("Cassette capacity exceeded");
        }
        this.noteCount += count;
    }
}
```

### New DTO: `CashInventory.java` (ATM Server)

```java
package com.finsync.bsync_atm.logic.dto;

import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CashInventory {
    private String atmId;
    private LocalDateTime lastUpdated;
    private List<CashCassette> cassettes;
    private long totalCashValue;
    
    public void recalculateTotalCash() {
        this.totalCashValue = cassettes.stream()
                .filter(CashCassette::isActive)
                .mapToLong(c -> (long) c.getNoteCount() * c.getDenomination())
                .sum();
    }
}
```

### New Exception: `InsufficientNotesException.java`

```java
package com.finsync.bsync_atm.logic.exception;

public class InsufficientNotesException extends RuntimeException {
    public InsufficientNotesException(String message) {
        super(message);
    }
}
```

### New Service: `CashInventoryManager.java` (ATM Server - Core)

Location: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/service/`

```java
package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.logic.dto.CashCassette;
import com.finsync.bsync_atm.logic.dto.CashInventory;
import com.finsync.bsync_atm.logic.exception.InsufficientNotesException;
import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Manages LOCAL ATM cash inventory (denominations/cassettes).
 * This is a LOCAL responsibility of the ATM Server per specification.
 * 
 * Per ATM Server Spec - MUST DO:
 * - Track available denominations
 * - Dispense correct notes for withdrawal
 * - Update note counts post-transaction
 * - Decline transactions if insufficient notes
 * - Via Engineer UI: allow note replenishment
 */
public class CashInventoryManager {
    
    private static final Logger log = LoggerFactory.getLogger(CashInventoryManager.class);
    private static CashInventoryManager instance;
    
    private static final String INVENTORY_FILE = "atm-cash-inventory.json";
    private static final int[] DENOMINATIONS = {2000, 500, 200, 100};
    
    private final Gson gson = new GsonBuilder()
            .setPrettyPrinting()
            .create();
    
    private CashInventory inventory;
    private final String inventoryFilePath;
    
    private CashInventoryManager() {
        String userHome = System.getProperty("user.home");
        this.inventoryFilePath = userHome + "/.bsync-atm/" + INVENTORY_FILE;
        loadInventory();
    }
    
    public static synchronized CashInventoryManager getInstance() {
        if (instance == null) {
            instance = new CashInventoryManager();
        }
        return instance;
    }
    
    /**
     * Calculate optimal note breakdown using greedy algorithm.
     * Dispenses highest denomination first to minimize total notes.
     */
    public Map<Integer, Integer> calculateNoteBreakdown(BigDecimal amount) {
        int remainingAmount = amount.intValue();
        Map<Integer, Integer> breakdown = new LinkedHashMap<>();
        
        List<CashCassette> sortedCassettes = inventory.getCassettes().stream()
                .filter(CashCassette::isActive)
                .sorted((a, b) -> Integer.compare(b.getDenomination(), a.getDenomination()))
                .toList();
        
        for (CashCassette cassette : sortedCassettes) {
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
            log.warn("Cannot dispense exact amount. Remaining: ₹{}", remainingAmount);
            throw new InsufficientNotesException(
                "Cannot dispense exact amount. Remaining: ₹" + remainingAmount);
        }
        
        log.info("Note breakdown for ₹{}: {}", amount, breakdown);
        return breakdown;
    }
    
    /**
     * Check if withdrawal amount can be dispensed.
     */
    public boolean canDispense(BigDecimal amount) {
        try {
            calculateNoteBreakdown(amount);
            return true;
        } catch (InsufficientNotesException e) {
            return false;
        }
    }
    
    /**
     * Dispense notes and update inventory.
     * Call this AFTER gateway approval.
     */
    public synchronized void dispenseNotes(Map<Integer, Integer> breakdown) {
        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            int denomination = entry.getKey();
            int count = entry.getValue();
            
            CashCassette cassette = getCassetteByDenomination(denomination);
            if (cassette == null) {
                throw new IllegalStateException("No cassette for: ₹" + denomination);
            }
            
            cassette.dispenseNotes(count);
            log.info("Dispensed {} × ₹{}", count, denomination);
        }
        
        inventory.setLastUpdated(LocalDateTime.now());
        inventory.recalculateTotalCash();
        saveInventory();
        checkLowCassettes();
    }
    
    /**
     * Accept deposited notes and update inventory.
     */
    public synchronized void acceptNotes(Map<Integer, Integer> breakdown) {
        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            int denomination = entry.getKey();
            int count = entry.getValue();
            
            CashCassette cassette = getCassetteByDenomination(denomination);
            if (cassette == null) {
                throw new IllegalStateException("No cassette for: ₹" + denomination);
            }
            
            cassette.acceptNotes(count);
            log.info("Accepted {} × ₹{}", count, denomination);
        }
        
        inventory.setLastUpdated(LocalDateTime.now());
        inventory.recalculateTotalCash();
        saveInventory();
    }
    
    /** Get current total cash value */
    public BigDecimal getTotalCash() {
        return BigDecimal.valueOf(inventory.getTotalCashValue());
    }
    
    /** Get cassettes running low */
    public List<CashCassette> getLowCassettes() {
        return inventory.getCassettes().stream()
                .filter(CashCassette::isLow)
                .toList();
    }
    
    /** Get full inventory for Engineer dashboard */
    public CashInventory getInventory() {
        return inventory;
    }
    
    /** Replenish cassette (Engineer function) */
    public synchronized void replenishCassette(int denomination, int noteCount) {
        CashCassette cassette = getCassetteByDenomination(denomination);
        if (cassette == null) {
            throw new IllegalArgumentException("Invalid denomination: ₹" + denomination);
        }
        
        int newCount = cassette.getNoteCount() + noteCount;
        if (newCount > cassette.getMaxCapacity()) {
            throw new IllegalStateException("Exceeds capacity: " + cassette.getMaxCapacity());
        }
        
        cassette.setNoteCount(newCount);
        inventory.setLastUpdated(LocalDateTime.now());
        inventory.recalculateTotalCash();
        saveInventory();
        
        log.info("Replenished {} × ₹{}. New count: {}", noteCount, denomination, newCount);
    }
    
    // Private helpers
    
    private CashCassette getCassetteByDenomination(int denomination) {
        return inventory.getCassettes().stream()
                .filter(c -> c.getDenomination() == denomination)
                .findFirst()
                .orElse(null);
    }
    
    private void checkLowCassettes() {
        List<CashCassette> low = getLowCassettes();
        if (!low.isEmpty()) {
            log.warn("⚠️ LOW CASH: {}", 
                low.stream()
                    .map(c -> "₹" + c.getDenomination() + "=" + c.getNoteCount())
                    .toList());
        }
    }
    
    private void loadInventory() {
        File file = new File(inventoryFilePath);
        if (file.exists()) {
            try (Reader reader = new FileReader(file)) {
                inventory = gson.fromJson(reader, CashInventory.class);
                log.info("Loaded cash inventory from {}", inventoryFilePath);
            } catch (IOException e) {
                log.error("Failed to load inventory", e);
                initializeDefaultInventory();
            }
        } else {
            initializeDefaultInventory();
        }
    }
    
    private void saveInventory() {
        File file = new File(inventoryFilePath);
        file.getParentFile().mkdirs();
        
        try (Writer writer = new FileWriter(file)) {
            gson.toJson(inventory, writer);
        } catch (IOException e) {
            log.error("Failed to save inventory", e);
        }
    }
    
    private void initializeDefaultInventory() {
        String atmId = AtmConfig.getInstance().getAtmId();
        
        List<CashCassette> cassettes = Arrays.asList(
            CashCassette.builder()
                .slotNumber(1).denomination(2000)
                .noteCount(500).maxCapacity(2000).minThreshold(50)
                .isActive(true).build(),
            CashCassette.builder()
                .slotNumber(2).denomination(500)
                .noteCount(1000).maxCapacity(2000).minThreshold(100)
                .isActive(true).build(),
            CashCassette.builder()
                .slotNumber(3).denomination(200)
                .noteCount(800).maxCapacity(2000).minThreshold(100)
                .isActive(true).build(),
            CashCassette.builder()
                .slotNumber(4).denomination(100)
                .noteCount(1500).maxCapacity(2000).minThreshold(200)
                .isActive(true).build()
        );
        
        inventory = CashInventory.builder()
                .atmId(atmId)
                .lastUpdated(LocalDateTime.now())
                .cassettes(cassettes)
                .build();
        inventory.recalculateTotalCash();
        saveInventory();
        
        log.info("Initialized default cash inventory: ₹{}", inventory.getTotalCashValue());
    }
}
```

### ~~Gateway Service (DEPRECATED)~~

> ⚠️ **DEPRECATED**: The following Gateway service approach is **NOT RECOMMENDED** per specification. Cash denomination management is an **ATM Server responsibility**. Keeping for reference only.

<details>
<summary>Click to expand deprecated Gateway approach (DO NOT IMPLEMENT)</summary>

```java
// DEPRECATED: Do NOT implement denomination tracking in Gateway
// package com.finsync.bankingsystem.gateway.atm.service;
// CashDispenserService - This belongs in ATM Server, not Gateway
```

</details>

---

### Updated Withdrawal Flow (ATM Server-First Approach)

**Step 1: Modify `WithdrawComposer.java` (ATM Server)**

The withdrawal flow must check LOCAL note availability BEFORE calling Gateway:

```java
// In WithdrawComposer.java - UPDATED withdrawal flow
@Wire
private Label statusLabel;

private final CashInventoryManager cashInventory = CashInventoryManager.getInstance();

@Listen("onClick=#btnWithdraw")
public void onWithdraw() {
    BigDecimal amount = parseAmount();
    
    // STEP 1: Check LOCAL note availability FIRST
    if (!cashInventory.canDispense(amount)) {
        statusLabel.setValue("❌ Cannot dispense exact amount. Please try a different amount.");
        return;
    }
    
    // Pre-calculate breakdown (will be used after Gateway approval)
    Map<Integer, Integer> noteBreakdown = cashInventory.calculateNoteBreakdown(amount);
    
    // STEP 2: Request Gateway approval (financial decision)
    WithdrawResponse response = atmService.withdraw(WithdrawRequest.newBuilder()
            .setSessionToken(sessionToken)
            .setAmount(buildAmount(amount))
            .setEncryptedPin(encryptedPin)
            .setIdempotencyKey(UUID.randomUUID().toString())
            .build());
    
    if (response.getStatus() == TransactionStatus.SUCCESS) {
        // STEP 3: Gateway approved - NOW dispense notes locally
        try {
            cashInventory.dispenseNotes(noteBreakdown);
            
            // Navigate to receipt with breakdown
            Executions.getCurrent().getSession().setAttribute("dispensedNotes", noteBreakdown);
            Executions.sendRedirect("/pages/receipt.zul");
            
        } catch (Exception e) {
            // Local dispense failed - Gateway already debited account
            // This is a critical error - needs manual resolution
            log.error("CRITICAL: Gateway approved but local dispense failed!", e);
            statusLabel.setValue("⚠️ Transaction approved but cash not dispensed. Contact support.");
            // TODO: Send alert to operations team
        }
    } else {
        statusLabel.setValue("❌ " + response.getStatus().name());
    }
}
```

**Step 2: Modify `DepositComposer.java` (ATM Server)**

```java
// In DepositComposer.java - UPDATED deposit flow
private final CashInventoryManager cashInventory = CashInventoryManager.getInstance();

@Listen("onClick=#btnDeposit")
public void onDeposit() {
    // Note: In real ATM, notes are physically counted by note acceptor
    // For demo, we simulate random note breakdown based on amount
    
    BigDecimal amount = parseAmount();
    Map<Integer, Integer> noteBreakdown = simulateNoteAcceptance(amount);
    
    // STEP 1: Request Gateway to credit account (financial decision)
    DepositResponse response = atmService.deposit(DepositRequest.newBuilder()
            .setSessionToken(sessionToken)
            .setAmount(buildAmount(amount))
            .setIdempotencyKey(UUID.randomUUID().toString())
            .build());
    
    if (response.getStatus() == TransactionStatus.SUCCESS) {
        // STEP 2: Gateway credited account - NOW update local inventory
        try {
            cashInventory.acceptNotes(noteBreakdown);
            
            Executions.getCurrent().getSession().setAttribute("acceptedNotes", noteBreakdown);
            Executions.sendRedirect("/pages/receipt.zul");
            
        } catch (Exception e) {
            // Local inventory update failed - account already credited
            // Not critical - just logging discrepancy
            log.warn("Local inventory update failed after deposit", e);
        }
    } else {
        statusLabel.setValue("❌ " + response.getStatus().name());
    }
}

private Map<Integer, Integer> simulateNoteAcceptance(BigDecimal amount) {
    // Simulate note counting - in real ATM this comes from hardware
    int remaining = amount.intValue();
    Map<Integer, Integer> notes = new LinkedHashMap<>();
    
    for (int denom : new int[]{2000, 500, 200, 100}) {
        if (remaining >= denom) {
            int count = Math.min(remaining / denom, 5); // Max 5 notes per denomination for demo
            if (count > 0) {
                notes.put(denom, count);
                remaining -= count * denom;
            }
        }
    }
    
    return notes;
}
```

**Step 3: Update `ReceiptComposer.java` (ATM Server)**

```java
// In ReceiptComposer.java - Show note breakdown on receipt
@Override
public void doAfterCompose(Component comp) throws Exception {
    super.doAfterCompose(comp);
    
    // Get note breakdown from session
    @SuppressWarnings("unchecked")
    Map<Integer, Integer> dispensedNotes = (Map<Integer, Integer>) 
            Executions.getCurrent().getSession().getAttribute("dispensedNotes");
    
    if (dispensedNotes != null && !dispensedNotes.isEmpty()) {
        StringBuilder breakdown = new StringBuilder();
        breakdown.append("Notes Dispensed:\n");
        
        for (Map.Entry<Integer, Integer> entry : dispensedNotes.entrySet()) {
            breakdown.append(String.format("  ₹%,d × %d = ₹%,d\n", 
                    entry.getKey(), 
                    entry.getValue(), 
                    entry.getKey() * entry.getValue()));
        }
        
        noteBreakdownLabel.setValue(breakdown.toString());
    }
}
```
```

---

## 🗄️ DATABASE-FIRST APPROACH: Pure JDBC MySQL CASH MANAGEMENT SYSTEM

### 🎯 Design Principles

> **Key Decision**: Replace local JSON file storage (`atm-cash-inventory.json`) with a **relational MySQL database** accessed via **pure JDBC** (no JPA, no ORM, no third-party libraries) that provides:
> 
> ✅ **Persistence & Recoverability**: Survive application restarts, crashes  
> ✅ **Auditability**: Complete transaction history with timestamps  
> ✅ **Observability**: SQL queries for analytics, reporting, alerting  
> ✅ **Concurrency Safety**: Database-level locking for multi-session ATMs  
> ✅ **Operational Features**: Engineer dashboards, low-cash alerts, replenishment workflows  
> ✅ **Zero Breaking Changes**: Gateway/ATM contracts remain identical  
> ✅ **Seamless Integration**: Embedded H2 or persistent MySQL as deployment choice  

### Architecture: Dual-Database Model

```
┌────────────────────────────────────────────────────────────────────┐
│                     ATM Server (bsync-atm-frontend)                │
├────────────────────────────────────────────────────────────────────┤
│                                                                    │
│  CashInventoryManager (Service Layer)                             │
│  ├─ Stateless, dependency-injected, delegates to repositories      │
│  └─ No longer reads/writes JSON files                             │
│      │                                                             │
│      ▼                                                             │
│  Spring Data JPA Repositories                                      │
│  ├─ CashInventoryRepository                                        │
│  ├─ CassetteRepository                                             │
│  ├─ CassetteTransactionRepository (audit)                          │
│  └─ LowCashAlertRepository (alerts)                                │
│      │                                                             │
│      ▼                                                             │
│  ┌──────────────────────────────────────────────────┐             │
│  │  LOCAL MySQL (Embedded H2 or Persistent DB)      │             │
│  ├──────────────────────────────────────────────────┤             │
│  │ Tables:                                          │             │
│  │ ├─ atm_cash_inventory (PK: atm_id)              │             │
│  │ ├─ atm_cassette (PK: id, FK: atm_id)            │             │
│  │ ├─ cassette_transaction (audit log)             │             │
│  │ └─ low_cash_alert (operational alerts)          │             │
│  └──────────────────────────────────────────────────┘             │
│                                                                    │
└────────────────────────────────────────────────────────────────────┘
       ↓ (one-way: ATM Server reads, never writes back)
┌────────────────────────────────────────────────────────────────────┐
│                        Gateway (Backend)                           │
├────────────────────────────────────────────────────────────────────┤
│                                                                    │
│  Existing MySQL Database                                          │
│  ├─ ATM entity (currentCashBalance, totalCashCapacity)            │
│  ├─ Transaction audit logs                                        │
│  └─ Account balances (unchanged)                                  │
│                                                                    │
└────────────────────────────────────────────────────────────────────┘
```

### Database Schema: ATM Server (Local MySQL)

**Connection Configuration** (for ATM Server - new):

```yaml
# application.yml in bsync-atm-frontend
spring:
  datasource:
    url: jdbc:h2:file:./atm-cash-inventory;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE
    # OR for persistent MySQL:
    # url: jdbc:mysql://localhost:3306/atm_cash_mgmt?allowPublicKeyRetrieval=true&useSSL=false
    driver-class-name: org.h2.Driver
    # driver-class-name: com.mysql.cj.jdbc.Driver
    username: sa
    password: 
  jpa:
    hibernate:
      ddl-auto: validate
    database-platform: org.hibernate.dialect.H2Dialect
    # database-platform: org.hibernate.dialect.MySQL8Dialect
    properties:
      hibernate:
        format_sql: true
        use_sql_comments: true
```

### Table 1: `atm_cash_inventory` (Aggregate Root)

Represents the current state of cash inventory for ONE ATM.

```sql
CREATE TABLE atm_cash_inventory (
  atm_id VARCHAR(20) PRIMARY KEY,
  last_updated TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  total_cash_value BIGINT NOT NULL DEFAULT 0,
  version INT NOT NULL DEFAULT 0,  -- Optimistic locking
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  
  INDEX idx_last_updated (last_updated),
  INDEX idx_total_cash (total_cash_value)
);
```

**POJO Class** (Pure Java, no JPA):

```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;
import java.util.List;

public class AtmCashInventory {
    
    private String atmId;
    private LocalDateTime lastUpdated;
    private long totalCashValue;  // ₹ in paise
    private Integer version;
    private LocalDateTime createdAt;
    private List<AtmCassette> cassettes;
    
    // Constructor
    public AtmCashInventory(String atmId, LocalDateTime lastUpdated, 
                           long totalCashValue, Integer version, 
                           LocalDateTime createdAt, List<AtmCassette> cassettes) {
        this.atmId = atmId;
        this.lastUpdated = lastUpdated;
        this.totalCashValue = totalCashValue;
        this.version = version;
        this.createdAt = createdAt;
        this.cassettes = cassettes;
    }
    
    // Getters and Setters
    public String getAtmId() { return atmId; }
    public void setAtmId(String atmId) { this.atmId = atmId; }
    
    public LocalDateTime getLastUpdated() { return lastUpdated; }
    public void setLastUpdated(LocalDateTime lastUpdated) { this.lastUpdated = lastUpdated; }
    
    public long getTotalCashValue() { return totalCashValue; }
    public void setTotalCashValue(long totalCashValue) { this.totalCashValue = totalCashValue; }
    
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    
    public List<AtmCassette> getCassettes() { return cassettes; }
    public void setCassettes(List<AtmCassette> cassettes) { this.cassettes = cassettes; }
    
    // Utility methods
    public void recalculateTotalCash() {
        this.totalCashValue = cassettes.stream()
                .filter(c -> c.isActive())
                .mapToLong(c -> (long) c.getNoteCount() * c.getDenomination())
                .sum();
        this.lastUpdated = LocalDateTime.now();
    }
}
```

### Table 2: `atm_cassette` (Child Entity)

Represents ONE denomination cassette (slot) in the ATM.

```sql
CREATE TABLE atm_cassette (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,
  slot_number INT NOT NULL,
  denomination INT NOT NULL,  -- 100, 200, 500, 2000
  note_count INT NOT NULL DEFAULT 0,
  max_capacity INT NOT NULL DEFAULT 2000,
  min_threshold INT NOT NULL DEFAULT 50,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  last_dispensed_at TIMESTAMP(6),
  last_replenished_at TIMESTAMP(6),
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  
  UNIQUE KEY uk_atm_slot (atm_id, slot_number),
  UNIQUE KEY uk_atm_denomination (atm_id, denomination),
  FOREIGN KEY fk_atm_id (atm_id) REFERENCES atm_cash_inventory(atm_id) ON DELETE CASCADE,
  
  INDEX idx_atm_id (atm_id),
  INDEX idx_denomination (denomination),
  INDEX idx_is_active (is_active),
  INDEX idx_note_count (note_count)
);
```

**POJO Class** (Pure Java, no JPA):

```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;

public class AtmCassette {
    
    private Long id;
    private String atmId;
    private Integer slotNumber;
    private Integer denomination;  // 100, 200, 500, 2000
    private Integer noteCount;
    private Integer maxCapacity;
    private Integer minThreshold;
    private Boolean isActive;
    private LocalDateTime lastDispensedAt;
    private LocalDateTime lastReplenishedAt;
    private LocalDateTime createdAt;
    
    // Constructor
    public AtmCassette(Long id, String atmId, Integer slotNumber, Integer denomination,
                      Integer noteCount, Integer maxCapacity, Integer minThreshold,
                      Boolean isActive, LocalDateTime lastDispensedAt,
                      LocalDateTime lastReplenishedAt, LocalDateTime createdAt) {
        this.id = id;
        this.atmId = atmId;
        this.slotNumber = slotNumber;
        this.denomination = denomination;
        this.noteCount = noteCount;
        this.maxCapacity = maxCapacity;
        this.minThreshold = minThreshold;
        this.isActive = isActive;
        this.lastDispensedAt = lastDispensedAt;
        this.lastReplenishedAt = lastReplenishedAt;
        this.createdAt = createdAt;
    }
    
    // Getters & Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getAtmId() { return atmId; }
    public void setAtmId(String atmId) { this.atmId = atmId; }
    
    public Integer getSlotNumber() { return slotNumber; }
    public void setSlotNumber(Integer slotNumber) { this.slotNumber = slotNumber; }
    
    public Integer getDenomination() { return denomination; }
    public void setDenomination(Integer denomination) { this.denomination = denomination; }
    
    public Integer getNoteCount() { return noteCount; }
    public void setNoteCount(Integer noteCount) { this.noteCount = noteCount; }
    
    public Integer getMaxCapacity() { return maxCapacity; }
    public void setMaxCapacity(Integer maxCapacity) { this.maxCapacity = maxCapacity; }
    
    public Integer getMinThreshold() { return minThreshold; }
    public void setMinThreshold(Integer minThreshold) { this.minThreshold = minThreshold; }
    
    public Boolean isActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    
    public LocalDateTime getLastDispensedAt() { return lastDispensedAt; }
    public void setLastDispensedAt(LocalDateTime lastDispensedAt) { this.lastDispensedAt = lastDispensedAt; }
    
    public LocalDateTime getLastReplenishedAt() { return lastReplenishedAt; }
    public void setLastReplenishedAt(LocalDateTime lastReplenishedAt) { this.lastReplenishedAt = lastReplenishedAt; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    
    // Utility methods
    public boolean hasNotes(int count) {
        return isActive && noteCount >= count;
    }
    
    public boolean isLow() {
        return isActive && noteCount < minThreshold;
    }
    
    public long getAvailableValue() {
        return (long) noteCount * denomination;
    }
    
    public void dispenseNotes(int count) {
        if (!hasNotes(count)) {
            throw new IllegalStateException(
                "Insufficient notes. Available: " + noteCount + ", Requested: " + count);
        }
        this.noteCount -= count;
        this.lastDispensedAt = LocalDateTime.now();
    }
    
    public void acceptNotes(int count) {
        if (noteCount + count > maxCapacity) {
            throw new IllegalStateException(
                "Capacity exceeded. Current: " + noteCount + ", Adding: " + count);
        }
        this.noteCount += count;
    }
    
    public void replenish(int count) {
        acceptNotes(count);
        this.lastReplenishedAt = LocalDateTime.now();
    }
}
```

### Table 3: `cassette_transaction` (Audit Log)

Complete history of all note movements (dispenses, deposits, replenishments).

```sql
CREATE TABLE cassette_transaction (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,
  cassette_id BIGINT NOT NULL,
  denomination INT NOT NULL,
  transaction_type ENUM('DISPENSE', 'ACCEPT', 'REPLENISH', 'MANUAL_ADJUSTMENT') NOT NULL,
  note_count INT NOT NULL,
  previous_count INT NOT NULL,
  new_count INT NOT NULL,
  reference_id VARCHAR(40),  -- Link to Gateway transaction_id (works for both withdrawal and deposit)
  engineer_id VARCHAR(20),  -- Who performed replenishment/adjustment
  reason VARCHAR(255),  -- "Low cash alert", "Manual correction", etc.
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  
  FOREIGN KEY fk_atm_id (atm_id) REFERENCES atm_cash_inventory(atm_id) ON DELETE RESTRICT,
  FOREIGN KEY fk_cassette_id (cassette_id) REFERENCES atm_cassette(id) ON DELETE RESTRICT,
  
  INDEX idx_atm_id (atm_id),
  INDEX idx_cassette_id (cassette_id),
  INDEX idx_transaction_type (transaction_type),
  INDEX idx_created_at (created_at),
  INDEX idx_reference_id (reference_id)
);
```

**POJO Class**:

```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;

public class CassetteTransaction {
    
    public enum TransactionType {
        DISPENSE,           // User withdrawal
        ACCEPT,             // Deposit acceptance
        REPLENISH,          // Engineer replenishment
        MANUAL_ADJUSTMENT   // Inventory correction
    }
    
    private Long id;
    private String atmId;
    private Long cassetteId;
    private Integer denomination;
    private TransactionType transactionType;
    private Integer noteCount;
    private Integer previousCount;
    private Integer newCount;
    private String referenceId;  // Single reference to Gateway transaction (withdrawal or deposit)
    private String engineerId;
    private String reason;
    private LocalDateTime createdAt;
    
    // Constructor
    public CassetteTransaction(Long id, String atmId, Long cassetteId, Integer denomination,
                              TransactionType transactionType, Integer noteCount,
                              Integer previousCount, Integer newCount,
                              String referenceId, String engineerId, String reason,
                              LocalDateTime createdAt) {
        this.id = id;
        this.atmId = atmId;
        this.cassetteId = cassetteId;
        this.denomination = denomination;
        this.transactionType = transactionType;
        this.noteCount = noteCount;
        this.previousCount = previousCount;
        this.newCount = newCount;
        this.referenceId = referenceId;
        this.engineerId = engineerId;
        this.reason = reason;
        this.createdAt = createdAt;
    }
    
    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getAtmId() { return atmId; }
    public void setAtmId(String atmId) { this.atmId = atmId; }
    
    public Long getCassetteId() { return cassetteId; }
    public void setCassetteId(Long cassetteId) { this.cassetteId = cassetteId; }
    
    public Integer getDenomination() { return denomination; }
    public void setDenomination(Integer denomination) { this.denomination = denomination; }
    
    public TransactionType getTransactionType() { return transactionType; }
    public void setTransactionType(TransactionType transactionType) { this.transactionType = transactionType; }
    
    public Integer getNoteCount() { return noteCount; }
    public void setNoteCount(Integer noteCount) { this.noteCount = noteCount; }
    
    public Integer getPreviousCount() { return previousCount; }
    public void setPreviousCount(Integer previousCount) { this.previousCount = previousCount; }
    
    public Integer getNewCount() { return newCount; }
    public void setNewCount(Integer newCount) { this.newCount = newCount; }
    
    public String getReferenceId() { return referenceId; }
    public void setReferenceId(String referenceId) { this.referenceId = referenceId; }
    
    public String getEngineerId() { return engineerId; }
    public void setEngineerId(String engineerId) { this.engineerId = engineerId; }
    
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
```
```

### Table 4: `low_cash_alert` (Operational Alerts)

Tracks when cassettes fall below minimum threshold - enables alerting.

```sql
CREATE TABLE low_cash_alert (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,
  cassette_id BIGINT NOT NULL,
  denomination INT NOT NULL,
  current_count INT NOT NULL,
  min_threshold INT NOT NULL,
  alert_status ENUM('ACTIVE', 'ACKNOWLEDGED', 'RESOLVED') NOT NULL DEFAULT 'ACTIVE',
  acknowledged_by VARCHAR(20),
  acknowledged_at TIMESTAMP(6),
  resolved_at TIMESTAMP(6),
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  
  FOREIGN KEY fk_atm_id (atm_id) REFERENCES atm_cash_inventory(atm_id) ON DELETE CASCADE,
  FOREIGN KEY fk_cassette_id (cassette_id) REFERENCES atm_cassette(id) ON DELETE CASCADE,
  
  INDEX idx_atm_id (atm_id),
  INDEX idx_alert_status (alert_status),
  INDEX idx_created_at (created_at)
);
```

**Entity Class** (JPA):

```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;

public class LowCashAlert {
    
    public enum AlertStatus {
        ACTIVE, ACKNOWLEDGED, RESOLVED
    }
    
    private Long id;
    private String atmId;
    private Long cassetteId;
    private Integer denomination;
    private Integer currentCount;
    private Integer minThreshold;
    private AlertStatus alertStatus;
    private String acknowledgedBy;
    private LocalDateTime acknowledgedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    
    // Constructor
    public LowCashAlert(Long id, String atmId, Long cassetteId, Integer denomination,
                       Integer currentCount, Integer minThreshold, AlertStatus alertStatus,
                       String acknowledgedBy, LocalDateTime acknowledgedAt,
                       LocalDateTime resolvedAt, LocalDateTime createdAt) {
        this.id = id;
        this.atmId = atmId;
        this.cassetteId = cassetteId;
        this.denomination = denomination;
        this.currentCount = currentCount;
        this.minThreshold = minThreshold;
        this.alertStatus = alertStatus;
        this.acknowledgedBy = acknowledgedBy;
        this.acknowledgedAt = acknowledgedAt;
        this.resolvedAt = resolvedAt;
        this.createdAt = createdAt;
    }
    
    // Getters & Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getAtmId() { return atmId; }
    public void setAtmId(String atmId) { this.atmId = atmId; }
    
    public Long getCassetteId() { return cassetteId; }
    public void setCassetteId(Long cassetteId) { this.cassetteId = cassetteId; }
    
    public Integer getDenomination() { return denomination; }
    public void setDenomination(Integer denomination) { this.denomination = denomination; }
    
    public Integer getCurrentCount() { return currentCount; }
    public void setCurrentCount(Integer currentCount) { this.currentCount = currentCount; }
    
    public Integer getMinThreshold() { return minThreshold; }
    public void setMinThreshold(Integer minThreshold) { this.minThreshold = minThreshold; }
    
    public AlertStatus getAlertStatus() { return alertStatus; }
    public void setAlertStatus(AlertStatus alertStatus) { this.alertStatus = alertStatus; }
    
    public String getAcknowledgedBy() { return acknowledgedBy; }
    public void setAcknowledgedBy(String acknowledgedBy) { this.acknowledgedBy = acknowledgedBy; }
    
    public LocalDateTime getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(LocalDateTime acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
    
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    
    // Utility methods
    public void acknowledge(String engineerId) {
        this.acknowledgedBy = engineerId;
        this.acknowledgedAt = LocalDateTime.now();
        this.alertStatus = AlertStatus.ACKNOWLEDGED;
    }
    
    public void resolve() {
        this.resolvedAt = LocalDateTime.now();
        this.alertStatus = AlertStatus.RESOLVED;
    }
}
    
    @Column(name = "acknowledged_by", length = 20)
**POJO Class**:

```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;

public class LowCashAlert {
    
    public enum AlertStatus {
        ACTIVE,         // Alert triggered, waiting for action
        ACKNOWLEDGED,   // Engineer acknowledged receipt
        RESOLVED        // Cassette replenished
    }
    
    private Long id;
    private String atmId;
    private Long cassetteId;
    private Integer denomination;
    private Integer currentCount;
    private Integer minThreshold;
    private AlertStatus alertStatus;
    private String acknowledgedBy;
    private LocalDateTime acknowledgedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    
    // Constructor
    public LowCashAlert(Long id, String atmId, Long cassetteId, Integer denomination,
                       Integer currentCount, Integer minThreshold, AlertStatus alertStatus,
                       String acknowledgedBy, LocalDateTime acknowledgedAt,
                       LocalDateTime resolvedAt, LocalDateTime createdAt) {
        this.id = id;
        this.atmId = atmId;
        this.cassetteId = cassetteId;
        this.denomination = denomination;
        this.currentCount = currentCount;
        this.minThreshold = minThreshold;
        this.alertStatus = alertStatus;
        this.acknowledgedBy = acknowledgedBy;
        this.acknowledgedAt = acknowledgedAt;
        this.resolvedAt = resolvedAt;
        this.createdAt = createdAt;
    }
    
    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getAtmId() { return atmId; }
    public void setAtmId(String atmId) { this.atmId = atmId; }
    
    public Long getCassetteId() { return cassetteId; }
    public void setCassetteId(Long cassetteId) { this.cassetteId = cassetteId; }
    
    public Integer getDenomination() { return denomination; }
    public void setDenomination(Integer denomination) { this.denomination = denomination; }
    
    public Integer getCurrentCount() { return currentCount; }
    public void setCurrentCount(Integer currentCount) { this.currentCount = currentCount; }
    
    public Integer getMinThreshold() { return minThreshold; }
    public void setMinThreshold(Integer minThreshold) { this.minThreshold = minThreshold; }
    
    public AlertStatus getAlertStatus() { return alertStatus; }
    public void setAlertStatus(AlertStatus alertStatus) { this.alertStatus = alertStatus; }
    
    public String getAcknowledgedBy() { return acknowledgedBy; }
    public void setAcknowledgedBy(String acknowledgedBy) { this.acknowledgedBy = acknowledgedBy; }
    
    public LocalDateTime getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(LocalDateTime acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
    
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    
    // Utility methods
    public void acknowledge(String engineerId) {
        this.acknowledgedBy = engineerId;
        this.acknowledgedAt = LocalDateTime.now();
        this.alertStatus = AlertStatus.ACKNOWLEDGED;
    }
    
    public void resolve() {
        this.resolvedAt = LocalDateTime.now();
        this.alertStatus = AlertStatus.RESOLVED;
    }
}
```

### Data Access Layer (Pure JDBC - NO ORM)

Using `javax.sql.DataSource` and `java.sql.*` for all database operations.

**CashInventoryDao.java** (Direct JDBC implementation):

```java
package com.finsync.bsync_atm.domain.dao;

import com.finsync.bsync_atm.domain.model.AtmCashInventory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for ATM Cash Inventory using pure JDBC.
 * NO ORM framework - manual SQL and ResultSet mapping.
 */
@Repository
public class CashInventoryDao {
    
    private static final Logger log = LoggerFactory.getLogger(CashInventoryDao.class);
    private final DataSource dataSource;
    
    public CashInventoryDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }
    
    /**
     * Find inventory by ATM ID.
     */
    public Optional<AtmCashInventory> findById(String atmId) {
        String sql = "SELECT atm_id, total_cash_value, last_updated, version, created_at " +
                     "FROM atm_cash_inventory WHERE atm_id = ?";
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, atmId);
            ResultSet rs = ps.executeQuery();
            
            if (rs.next()) {
                return Optional.of(mapRowToInventory(rs));
            }
            return Optional.empty();
            
        } catch (SQLException e) {
            log.error("Error finding inventory for ATM: {}", atmId, e);
            throw new RuntimeException(e);
        }
    }
    
    /**
     * Save or update inventory.
     */
    public void save(AtmCashInventory inventory) {
        String sql = "INSERT INTO atm_cash_inventory (atm_id, total_cash_value, last_updated, version, created_at) " +
                     "VALUES (?, ?, ?, ?, ?) " +
                     "ON DUPLICATE KEY UPDATE total_cash_value = ?, last_updated = ?, version = version + 1";
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, inventory.getAtmId());
            ps.setLong(2, inventory.getTotalCashValue());
            ps.setTimestamp(3, Timestamp.valueOf(inventory.getLastUpdated()));
            ps.setInt(4, inventory.getVersion() != null ? inventory.getVersion() : 0);
            ps.setTimestamp(5, Timestamp.valueOf(inventory.getCreatedAt()));
            
            // For UPDATE part
            ps.setLong(6, inventory.getTotalCashValue());
            ps.setTimestamp(7, Timestamp.valueOf(inventory.getLastUpdated()));
            
            int rows = ps.executeUpdate();
            log.info("Saved inventory for ATM {} - rows affected: {}", inventory.getAtmId(), rows);
            
        } catch (SQLException e) {
            log.error("Error saving inventory for ATM: {}", inventory.getAtmId(), e);
            throw new RuntimeException(e);
        }
    }
    
    /**
     * Get all ATMs with low-cash cassettes.
     */
    public List<String> findAtmsWithLowCash() {
        String sql = "SELECT DISTINCT aci.atm_id " +
                     "FROM atm_cash_inventory aci " +
                     "INNER JOIN atm_cassette ac ON aci.atm_id = ac.atm_id " +
                     "WHERE ac.is_active = TRUE AND ac.note_count < ac.min_threshold " +
                     "ORDER BY aci.last_updated DESC";
        
        List<String> atmIds = new ArrayList<>();
        
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                atmIds.add(rs.getString("atm_id"));
            }
            
        } catch (SQLException e) {
            log.error("Error finding ATMs with low cash", e);
            throw new RuntimeException(e);
        }
        
        return atmIds;
    }
    
    /**
     * Get total cash across all ATMs.
     */
    public long getTotalCashAcrossAllAtms() {
        String sql = "SELECT COALESCE(SUM(total_cash_value), 0) as total FROM atm_cash_inventory";
        
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            if (rs.next()) {
                return rs.getLong("total");
            }
            return 0;
            
        } catch (SQLException e) {
            log.error("Error calculating total cash", e);
            throw new RuntimeException(e);
        }
    }
    
    /**
     * Delete inventory (for cleanup/testing).
     */
    public void deleteById(String atmId) {
        String sql = "DELETE FROM atm_cash_inventory WHERE atm_id = ?";
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, atmId);
            ps.executeUpdate();
            log.info("Deleted inventory for ATM: {}", atmId);
            
        } catch (SQLException e) {
            log.error("Error deleting inventory for ATM: {}", atmId, e);
            throw new RuntimeException(e);
        }
    }
    
    /**
     * Manual ResultSet → Object mapping.
     */
    private AtmCashInventory mapRowToInventory(ResultSet rs) throws SQLException {
        return new AtmCashInventory(
            rs.getString("atm_id"),
            rs.getTimestamp("last_updated").toLocalDateTime(),
            rs.getLong("total_cash_value"),
            rs.getInt("version"),
            rs.getTimestamp("created_at").toLocalDateTime(),
            new ArrayList<>()  // Cassettes loaded separately
        );
    }
}
```
```

**CassetteDao.java** (JDBC DAO for cassette management):

```java
package com.finsync.bsync_atm.domain.dao;

import com.finsync.bsync_atm.domain.model.AtmCassette;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for ATM Cassettes using pure JDBC.
 */
@Repository
public class CassetteDao {
    
    private static final Logger log = LoggerFactory.getLogger(CassetteDao.class);
    private final DataSource dataSource;
    
    public CassetteDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }
    
    /**
     * Find cassette by ID.
     */
    public Optional<AtmCassette> findById(Long id) {
        String sql = "SELECT id, atm_id, slot_number, denomination, note_count, " +
                     "max_capacity, min_threshold, is_active, last_dispensed_at, " +
                     "last_replenished_at, created_at " +
                     "FROM atm_cassette WHERE id = ?";
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setLong(1, id);
            ResultSet rs = ps.executeQuery();
            
            if (rs.next()) {
                return Optional.of(mapRowToCassette(rs));
            }
            return Optional.empty();
            
        } catch (SQLException e) {
            log.error("Error finding cassette: {}", id, e);
            throw new RuntimeException(e);
        }
    }
    
    /**
     * Find cassette by ATM and denomination.
     */
    public Optional<AtmCassette> findByAtmAndDenomination(String atmId, Integer denomination) {
        String sql = "SELECT id, atm_id, slot_number, denomination, note_count, " +
                     "max_capacity, min_threshold, is_active, last_dispensed_at, " +
                     "last_replenished_at, created_at " +
                     "FROM atm_cassette WHERE atm_id = ? AND denomination = ?";
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, atmId);
            ps.setInt(2, denomination);
            ResultSet rs = ps.executeQuery();
            
            if (rs.next()) {
                return Optional.of(mapRowToCassette(rs));
            }
            return Optional.empty();
            
        } catch (SQLException e) {
            log.error("Error finding cassette for ATM {} denomination {}", atmId, denomination, e);
            throw new RuntimeException(e);
        }
    }
    
    /**
     * Get all cassettes for an ATM (ordered by slot).
     */
    public List<AtmCassette> findByAtmId(String atmId) {
        String sql = "SELECT id, atm_id, slot_number, denomination, note_count, " +
                     "max_capacity, min_threshold, is_active, last_dispensed_at, " +
                     "last_replenished_at, created_at " +
                     "FROM atm_cassette WHERE atm_id = ? ORDER BY slot_number";
        
        List<AtmCassette> cassettes = new ArrayList<>();
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, atmId);
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                cassettes.add(mapRowToCassette(rs));
            }
            
        } catch (SQLException e) {
            log.error("Error finding cassettes for ATM: {}", atmId, e);
            throw new RuntimeException(e);
        }
        
        return cassettes;
    }
    
    /**
     * Get all low-cash cassettes for an ATM.
     */
    public List<AtmCassette> findLowCassettes(String atmId) {
        String sql = "SELECT id, atm_id, slot_number, denomination, note_count, " +
                     "max_capacity, min_threshold, is_active, last_dispensed_at, " +
                     "last_replenished_at, created_at " +
                     "FROM atm_cassette " +
                     "WHERE atm_id = ? AND is_active = TRUE AND note_count < min_threshold " +
                     "ORDER BY note_count ASC";
        
        List<AtmCassette> cassettes = new ArrayList<>();
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, atmId);
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                cassettes.add(mapRowToCassette(rs));
            }
            
        } catch (SQLException e) {
            log.error("Error finding low cassettes for ATM: {}", atmId, e);
            throw new RuntimeException(e);
        }
        
        return cassettes;
    }
    
    /**
     * Save or update cassette.
     */
    public void save(AtmCassette cassette) {
        String sql = "INSERT INTO atm_cassette (atm_id, slot_number, denomination, note_count, " +
                     "max_capacity, min_threshold, is_active, last_dispensed_at, " +
                     "last_replenished_at, created_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                     "ON DUPLICATE KEY UPDATE " +
                     "note_count = ?, last_dispensed_at = ?, last_replenished_at = ?, is_active = ?";
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            // INSERT values
            ps.setString(1, cassette.getAtmId());
            ps.setInt(2, cassette.getSlotNumber());
            ps.setInt(3, cassette.getDenomination());
            ps.setInt(4, cassette.getNoteCount());
            ps.setInt(5, cassette.getMaxCapacity());
            ps.setInt(6, cassette.getMinThreshold());
            ps.setBoolean(7, cassette.isActive());
            ps.setTimestamp(8, cassette.getLastDispensedAt() != null ? 
                Timestamp.valueOf(cassette.getLastDispensedAt()) : null);
            ps.setTimestamp(9, cassette.getLastReplenishedAt() != null ? 
                Timestamp.valueOf(cassette.getLastReplenishedAt()) : null);
            ps.setTimestamp(10, Timestamp.valueOf(cassette.getCreatedAt()));
            
            // UPDATE values
            ps.setInt(11, cassette.getNoteCount());
            ps.setTimestamp(12, cassette.getLastDispensedAt() != null ? 
                Timestamp.valueOf(cassette.getLastDispensedAt()) : null);
            ps.setTimestamp(13, cassette.getLastReplenishedAt() != null ? 
                Timestamp.valueOf(cassette.getLastReplenishedAt()) : null);
            ps.setBoolean(14, cassette.isActive());
            
            int rows = ps.executeUpdate();
            log.info("Saved cassette for ATM {} denomination {} - rows affected: {}", 
                    cassette.getAtmId(), cassette.getDenomination(), rows);
            
        } catch (SQLException e) {
            log.error("Error saving cassette", e);
            throw new RuntimeException(e);
        }
    }
    
    /**
     * Manual ResultSet → Object mapping.
     */
    private AtmCassette mapRowToCassette(ResultSet rs) throws SQLException {
        return new AtmCassette(
            rs.getLong("id"),
            rs.getString("atm_id"),
            rs.getInt("slot_number"),
            rs.getInt("denomination"),
            rs.getInt("note_count"),
            rs.getInt("max_capacity"),
            rs.getInt("min_threshold"),
            rs.getBoolean("is_active"),
            rs.getTimestamp("last_dispensed_at") != null ? 
                rs.getTimestamp("last_dispensed_at").toLocalDateTime() : null,
            rs.getTimestamp("last_replenished_at") != null ? 
                rs.getTimestamp("last_replenished_at").toLocalDateTime() : null,
            rs.getTimestamp("created_at").toLocalDateTime()
        );
    }
}
```
```

**CassetteTransactionDao.java** (JDBC DAO for audit trail):

```java
package com.finsync.bsync_atm.domain.dao;

import com.finsync.bsync_atm.domain.model.CassetteTransaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for cassette transactions (audit log) using pure JDBC.
 */
@Repository
public class CassetteTransactionDao {
    
    private static final Logger log = LoggerFactory.getLogger(CassetteTransactionDao.class);
    private final DataSource dataSource;
    
    public CassetteTransactionDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }
    
    /**
     * Record a cassette transaction (dispense, accept, replenish, etc).
     */
    public Long insert(CassetteTransaction transaction) {
        String sql = "INSERT INTO cassette_transaction " +
                     "(atm_id, cassette_id, denomination, transaction_type, note_count, " +
                     "previous_count, new_count, reference_id, engineer_id, reason, created_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            ps.setString(1, transaction.getAtmId());
            ps.setLong(2, transaction.getCassetteId());
            ps.setInt(3, transaction.getDenomination());
            ps.setString(4, transaction.getTransactionType().toString());
            ps.setInt(5, transaction.getNoteCount());
            ps.setInt(6, transaction.getPreviousCount());
            ps.setInt(7, transaction.getNewCount());
            ps.setString(8, transaction.getReferenceId());
            ps.setString(9, transaction.getEngineerId());
            ps.setString(10, transaction.getReason());
            ps.setTimestamp(11, Timestamp.valueOf(transaction.getCreatedAt()));
            
            ps.executeUpdate();
            
            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) {
                Long id = keys.getLong(1);
                log.info("Inserted transaction record for ATM {}: txn_id={}", 
                        transaction.getAtmId(), id);
                return id;
            }
            
        } catch (SQLException e) {
            log.error("Error inserting transaction", e);
            throw new RuntimeException(e);
        }
        
        return null;
    }
    
    /**
     * Get all transactions for an ATM (newest first).
     */
    public List<CassetteTransaction> findByAtmId(String atmId) {
        String sql = "SELECT id, atm_id, cassette_id, denomination, transaction_type, " +
                     "note_count, previous_count, new_count, reference_id, " +
                     "engineer_id, reason, created_at " +
                     "FROM cassette_transaction WHERE atm_id = ? ORDER BY created_at DESC";
        
        List<CassetteTransaction> transactions = new ArrayList<>();
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, atmId);
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                transactions.add(mapRowToTransaction(rs));
            }
            
        } catch (SQLException e) {
            log.error("Error finding transactions for ATM: {}", atmId, e);
            throw new RuntimeException(e);
        }
        
        return transactions;
    }
    
    /**
     * Get transactions within date range.
     */
    public List<CassetteTransaction> findByAtmIdAndDateRange(
            String atmId, LocalDateTime start, LocalDateTime end) {
        
        String sql = "SELECT id, atm_id, cassette_id, denomination, transaction_type, " +
                     "note_count, previous_count, new_count, reference_id, " +
                     "engineer_id, reason, created_at " +
                     "FROM cassette_transaction " +
                     "WHERE atm_id = ? AND created_at BETWEEN ? AND ? " +
                     "ORDER BY created_at DESC";
        
        List<CassetteTransaction> transactions = new ArrayList<>();
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, atmId);
            ps.setTimestamp(2, Timestamp.valueOf(start));
            ps.setTimestamp(3, Timestamp.valueOf(end));
            
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                transactions.add(mapRowToTransaction(rs));
            }
            
        } catch (SQLException e) {
            log.error("Error finding transactions for ATM {} in date range", atmId, e);
            throw new RuntimeException(e);
        }
        
        return transactions;
    }
    
    /**
     * Find transaction by reference ID (link to Gateway).
     * Works for both withdrawal and deposit transactions.
     */
    public CassetteTransaction findByReferenceId(String referenceId) {
        String sql = "SELECT id, atm_id, cassette_id, denomination, transaction_type, " +
                     "note_count, previous_count, new_count, reference_id, " +
                     "engineer_id, reason, created_at " +
                     "FROM cassette_transaction WHERE reference_id = ?";
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, referenceId);
            ResultSet rs = ps.executeQuery();
            
            if (rs.next()) {
                return mapRowToTransaction(rs);
            }
            
        } catch (SQLException e) {
            log.error("Error finding transaction by reference ID: {}", referenceId, e);
            throw new RuntimeException(e);
        }
        
        return null;
    }
    
    /**
     * Manual ResultSet → Object mapping.
     */
    private CassetteTransaction mapRowToTransaction(ResultSet rs) throws SQLException {
        return new CassetteTransaction(
            rs.getLong("id"),
            rs.getString("atm_id"),
            rs.getLong("cassette_id"),
            rs.getInt("denomination"),
            CassetteTransaction.TransactionType.valueOf(rs.getString("transaction_type")),
            rs.getInt("note_count"),
            rs.getInt("previous_count"),
            rs.getInt("new_count"),
            rs.getString("reference_id"),
            rs.getString("engineer_id"),
            rs.getString("reason"),
            rs.getTimestamp("created_at").toLocalDateTime()
        );
    }
}
```
```

**LowCashAlertDao.java** (JDBC DAO for operational alerts):

```java
package com.finsync.bsync_atm.domain.dao;

import com.finsync.bsync_atm.domain.model.LowCashAlert;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for low-cash alerts using pure JDBC.
 */
@Repository
public class LowCashAlertDao {
    
    private static final Logger log = LoggerFactory.getLogger(LowCashAlertDao.class);
    private final DataSource dataSource;
    
    public LowCashAlertDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }
    
    /**
     * Create a low-cash alert.
     */
    public Long insert(LowCashAlert alert) {
        String sql = "INSERT INTO low_cash_alert " +
                     "(atm_id, cassette_id, denomination, current_count, min_threshold, " +
                     "alert_status, created_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            ps.setString(1, alert.getAtmId());
            ps.setLong(2, alert.getCassetteId());
            ps.setInt(3, alert.getDenomination());
            ps.setInt(4, alert.getCurrentCount());
            ps.setInt(5, alert.getMinThreshold());
            ps.setString(6, alert.getAlertStatus().toString());
            ps.setTimestamp(7, Timestamp.valueOf(alert.getCreatedAt()));
            
            ps.executeUpdate();
            
            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) {
                Long id = keys.getLong(1);
                log.warn("Created low-cash alert for ATM {} denomination {}: id={}", 
                        alert.getAtmId(), alert.getDenomination(), id);
                return id;
            }
            
        } catch (SQLException e) {
            log.error("Error inserting alert", e);
            throw new RuntimeException(e);
        }
        
        return null;
    }
    
    /**
     * Update an existing alert (e.g., acknowledge or resolve).
     */
    public void update(LowCashAlert alert) {
        String sql = "UPDATE low_cash_alert SET alert_status = ?, acknowledged_by = ?, " +
                     "acknowledged_at = ?, resolved_at = ? WHERE id = ?";
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, alert.getAlertStatus().toString());
            ps.setString(2, alert.getAcknowledgedBy());
            ps.setTimestamp(3, alert.getAcknowledgedAt() != null ? 
                Timestamp.valueOf(alert.getAcknowledgedAt()) : null);
            ps.setTimestamp(4, alert.getResolvedAt() != null ? 
                Timestamp.valueOf(alert.getResolvedAt()) : null);
            ps.setLong(5, alert.getId());
            
            ps.executeUpdate();
            log.info("Updated alert id={}", alert.getId());
            
        } catch (SQLException e) {
            log.error("Error updating alert", e);
            throw new RuntimeException(e);
        }
    }
    
    /**
     * Get all ACTIVE alerts (ordered by creation date).
     */
    public List<LowCashAlert> findByStatus(LowCashAlert.AlertStatus status) {
        String sql = "SELECT id, atm_id, cassette_id, denomination, current_count, " +
                     "min_threshold, alert_status, acknowledged_by, acknowledged_at, " +
                     "resolved_at, created_at " +
                     "FROM low_cash_alert WHERE alert_status = ? ORDER BY created_at DESC";
        
        List<LowCashAlert> alerts = new ArrayList<>();
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, status.toString());
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                alerts.add(mapRowToAlert(rs));
            }
            
        } catch (SQLException e) {
            log.error("Error finding alerts with status: {}", status, e);
            throw new RuntimeException(e);
        }
        
        return alerts;
    }
    
    /**
     * Get all alerts for a specific ATM with given status.
     */
    public List<LowCashAlert> findByAtmIdAndStatus(String atmId, LowCashAlert.AlertStatus status) {
        String sql = "SELECT id, atm_id, cassette_id, denomination, current_count, " +
                     "min_threshold, alert_status, acknowledged_by, acknowledged_at, " +
                     "resolved_at, created_at " +
                     "FROM low_cash_alert " +
                     "WHERE atm_id = ? AND alert_status = ? ORDER BY created_at DESC";
        
        List<LowCashAlert> alerts = new ArrayList<>();
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, atmId);
            ps.setString(2, status.toString());
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                alerts.add(mapRowToAlert(rs));
            }
            
        } catch (SQLException e) {
            log.error("Error finding alerts for ATM {} with status {}", atmId, status, e);
            throw new RuntimeException(e);
        }
        
        return alerts;
    }
    
    /**
     * Check if alert already exists for cassette.
     */
    public boolean existsByAtmIdAndDenominationAndStatus(
            String atmId, Integer denomination, LowCashAlert.AlertStatus status) {
        
        String sql = "SELECT COUNT(*) as cnt FROM low_cash_alert " +
                     "WHERE atm_id = ? AND denomination = ? AND alert_status = ?";
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, atmId);
            ps.setInt(2, denomination);
            ps.setString(3, status.toString());
            
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt("cnt") > 0;
            }
            
        } catch (SQLException e) {
            log.error("Error checking alert existence", e);
            throw new RuntimeException(e);
        }
        
        return false;
    }
    
    /**
     * Manual ResultSet → Object mapping.
     */
    private LowCashAlert mapRowToAlert(ResultSet rs) throws SQLException {
        return new LowCashAlert(
            rs.getLong("id"),
            rs.getString("atm_id"),
            rs.getLong("cassette_id"),
            rs.getInt("denomination"),
            rs.getInt("current_count"),
            rs.getInt("min_threshold"),
            LowCashAlert.AlertStatus.valueOf(rs.getString("alert_status")),
            rs.getString("acknowledged_by"),
            rs.getTimestamp("acknowledged_at") != null ? 
                rs.getTimestamp("acknowledged_at").toLocalDateTime() : null,
            rs.getTimestamp("resolved_at") != null ? 
                rs.getTimestamp("resolved_at").toLocalDateTime() : null,
            rs.getTimestamp("created_at").toLocalDateTime()
        );
    }
}
```
```

### Service Layer: CashInventoryManager (JDBC DAOs)

**Now using pure JDBC DAOs instead of JPA repositories or JSON files**:

```java
package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.domain.dao.*;
import com.finsync.bsync_atm.domain.model.*;
import com.finsync.bsync_atm.logic.exception.InsufficientNotesException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Manages ATM cash inventory using MySQL database with pure JDBC.
 * 
 * Key Features:
 * ✅ Persistent database storage (survives restarts)
 * ✅ Complete audit trail (CassetteTransaction table)
 * ✅ Operational alerts (LowCashAlert table)
 * ✅ Denomination-level tracking per cassette
 * ✅ Manual transaction handling (no ORM/JPA)
 * 
 * Per ATM Server Spec - MUST DO:
 * - Track available denominations
 * - Dispense correct notes for withdrawal
 * - Update note counts post-transaction
 * - Decline if insufficient notes
 * - Via Engineer UI: allow note replenishment
 */
@Service
public class CashInventoryManager {
    
    private static final Logger log = LoggerFactory.getLogger(CashInventoryManager.class);
    
    private final CashInventoryDao inventoryDao;
    private final CassetteDao cassetteDao;
    private final CassetteTransactionDao transactionDao;
    private final LowCashAlertDao alertDao;
    
    public CashInventoryManager(
            CashInventoryDao inventoryDao,
            CassetteDao cassetteDao,
            CassetteTransactionDao transactionDao,
            LowCashAlertDao alertDao) {
        this.inventoryDao = inventoryDao;
        this.cassetteDao = cassetteDao;
        this.transactionDao = transactionDao;
        this.alertDao = alertDao;
    }
    
    /**
     * Calculate optimal note breakdown using greedy algorithm.
     * Dispenses highest denomination first to minimize total notes.
     */
    public Map<Integer, Integer> calculateNoteBreakdown(String atmId, BigDecimal amount) {
        List<AtmCassette> cassettes = cassetteDao.findByAtmId(atmId).stream()
                .filter(c -> c.isActive())
                .sorted((a, b) -> Integer.compare(b.getDenomination(), a.getDenomination()))
                .toList();
        
        int remainingAmount = amount.intValue();
        Map<Integer, Integer> breakdown = new LinkedHashMap<>();
        
        for (AtmCassette cassette : cassettes) {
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
            log.warn("Cannot dispense exact amount. Remaining: ₹{}", remainingAmount);
            throw new InsufficientNotesException(
                "Cannot dispense exact amount. Remaining: ₹" + remainingAmount);
        }
        
        log.info("Note breakdown for ATM {}, Amount ₹{}: {}", atmId, amount, breakdown);
        return breakdown;
    }
    
    /**
     * Check if withdrawal amount can be dispensed.
     */
    public boolean canDispense(String atmId, BigDecimal amount) {
        try {
            calculateNoteBreakdown(atmId, amount);
            return true;
        } catch (InsufficientNotesException e) {
            return false;
        }
    }
    
    /**
     * Dispense notes and update inventory with audit trail.
     * Call this AFTER gateway approval.
     * 
     * @param atmId ATM identifier
     * @param breakdown Map of denomination → count
     * @param withdrawalRequestId Link to Gateway transaction ID (for audit)
     */
    public void dispenseNotes(String atmId, Map<Integer, Integer> breakdown, 
                             String withdrawalRequestId) {
        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            int denomination = entry.getKey();
            int count = entry.getValue();
            
            AtmCassette cassette = cassetteDao.findByAtmAndDenomination(atmId, denomination)
                    .orElseThrow(() -> new IllegalStateException(
                        "No cassette for: ₹" + denomination));
            
            int previousCount = cassette.getNoteCount();
            cassette.dispenseNotes(count);
            cassetteDao.save(cassette);
            
            // Create audit log entry
            CassetteTransaction txn = new CassetteTransaction(
                null,  // id auto-generated
                atmId,
                cassette.getId(),
                denomination,
                CassetteTransaction.TransactionType.DISPENSE,
                count,
                previousCount,
                cassette.getNoteCount(),
                withdrawalRequestId,
                null,
                null,
                "User withdrawal",
                LocalDateTime.now()
            );
            transactionDao.insert(txn);
            
            log.info("Dispensed {} × ₹{} from ATM {}. Audit: withdrawal_id={}", 
                     count, denomination, atmId, withdrawalRequestId);
        }
        
        // Update inventory aggregate and check alerts
        updateInventoryTotal(atmId);
        checkAndCreateLowCashAlerts(atmId);
    }
    
    /**
     * Accept deposited notes and update inventory with audit trail.
     */
    public void acceptNotes(String atmId, Map<Integer, Integer> breakdown,
                           String depositRequestId) {
        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            int denomination = entry.getKey();
            int count = entry.getValue();
            
            AtmCassette cassette = cassetteDao.findByAtmAndDenomination(atmId, denomination)
                    .orElseThrow(() -> new IllegalStateException(
                        "No cassette for: ₹" + denomination));
            
            int previousCount = cassette.getNoteCount();
            cassette.replenishNotes(count);  // acceptNotes logic
            cassetteDao.save(cassette);
            
            // Create audit log entry
            CassetteTransaction txn = new CassetteTransaction(
                null,
                atmId,
                cassette.getId(),
                denomination,
                CassetteTransaction.TransactionType.ACCEPT,
                count,
                previousCount,
                cassette.getNoteCount(),
                null,
                depositRequestId,
                null,
                "User deposit",
                LocalDateTime.now()
            );
            transactionDao.insert(txn);
            
            log.info("Accepted {} × ₹{} to ATM {}. Deposit ID: {}", 
                     count, denomination, atmId, depositRequestId);
        }
        
        updateInventoryTotal(atmId);
    }
    
    /**
     * Replenish cassette (Engineer operation).
     */
    public void replenishCassette(String atmId, int denomination, int noteCount,
                                 String engineerId) {
        AtmCassette cassette = cassetteDao.findByAtmAndDenomination(atmId, denomination)
                .orElseThrow(() -> new IllegalArgumentException(
                    "Invalid denomination: ₹" + denomination));
        
        int previousCount = cassette.getNoteCount();
        cassette.replenishNotes(noteCount);
        cassetteDao.save(cassette);
        
        // Create audit log entry
        CassetteTransaction txn = new CassetteTransaction(
            null,
            atmId,
            cassette.getId(),
            denomination,
            CassetteTransaction.TransactionType.REPLENISH,
            noteCount,
            previousCount,
            cassette.getNoteCount(),
            null,
            null,
            engineerId,
            "Engineer replenishment",
            LocalDateTime.now()
        );
        transactionDao.insert(txn);
        
        log.info("Replenished {} × ₹{} at ATM {}. Engineer: {}", 
                 noteCount, denomination, atmId, engineerId);
        
        // Resolve any active alerts for this denomination
        List<LowCashAlert> alerts = alertDao.findByAtmIdAndStatus(
            atmId, LowCashAlert.AlertStatus.ACTIVE);
        
        for (LowCashAlert alert : alerts) {
            if (alert.getDenomination() == denomination) {
                alert.resolve();
                alertDao.update(alert);
                log.info("Resolved alert for ₹{} at ATM {}", denomination, atmId);
            }
        }
        
        updateInventoryTotal(atmId);
    }
    
    /**
     * Get current inventory for an ATM.
     */
    public AtmCashInventory getInventory(String atmId) {
        return inventoryDao.findById(atmId)
                .orElseThrow(() -> new RuntimeException("ATM not found: " + atmId));
    }
    
    /**
     * Get all low-cash cassettes for an ATM.
     */
    public List<AtmCassette> getLowCassettes(String atmId) {
        return cassetteDao.findLowCassettes(atmId);
    }
    
    /**
     * Get audit trail for an ATM (operational visibility).
     */
    public List<CassetteTransaction> getAuditTrail(String atmId) {
        return transactionDao.findByAtmId(atmId);
    }
    
    /**
     * Initialize inventory for a new ATM (first-time setup).
     */
    public void initializeAtmInventory(String atmId) {
        if (inventoryDao.findById(atmId).isPresent()) {
            return;  // Already initialized
        }
        
        // Create master inventory record
        AtmCashInventory inventory = new AtmCashInventory(
            atmId,
            LocalDateTime.now(),
            0,  // totalCashValue calculated after cassettes
            0,  // version
            LocalDateTime.now(),
            new ArrayList<>()
        );
        inventoryDao.save(inventory);
        
        // Create default cassettes
        int[][] cassetteDefaults = {
            {1, 2000, 500, 2000, 50},   // Slot 1: ₹2000, 500 notes, 2000 capacity, 50 threshold
            {2, 500, 1000, 2000, 100},  // Slot 2: ₹500, 1000 notes, 2000 capacity, 100 threshold
            {3, 200, 800, 2000, 100},   // Slot 3: ₹200, 800 notes, 2000 capacity, 100 threshold
            {4, 100, 1500, 2000, 200}   // Slot 4: ₹100, 1500 notes, 2000 capacity, 200 threshold
        };
        
        for (int[] defaults : cassetteDefaults) {
            AtmCassette cassette = new AtmCassette(
                null,  // id auto-generated
                atmId,
                defaults[0],  // slotNumber
                defaults[1],  // denomination
                defaults[2],  // noteCount
                defaults[3],  // maxCapacity
                defaults[4],  // minThreshold
                true,  // isActive
                null,  // lastDispensedAt
                null,  // lastReplenishedAt
                LocalDateTime.now()
            );
            cassetteDao.save(cassette);
        }
        
        // Recalculate and save total
        AtmCashInventory updated = inventoryDao.findById(atmId).get();
        List<AtmCassette> cassettes = cassetteDao.findByAtmId(atmId);
        updated.setCassettes(cassettes);
        updated.recalculateTotalCash();
        inventoryDao.save(updated);
        
        log.info("Initialized cash inventory for ATM: {} with ₹{}", 
                 atmId, updated.getTotalCashValue());
    }
    
    /**
     * Get all ATMs with low-cash cassettes (for dashboard).
     */
    public List<String> findAtmsWithLowCash() {
        return inventoryDao.findAtmsWithLowCash();
    }
    
    /**
     * Get total cash across all ATMs (operations visibility).
     */
    public long getTotalCashAcrossAllAtms() {
        return inventoryDao.getTotalCashAcrossAllAtms();
    }
    
    // Private helpers
    
    /**
     * Recalculate and update inventory total from cassettes.
     */
    private void updateInventoryTotal(String atmId) {
        AtmCashInventory inventory = getInventory(atmId);
        List<AtmCassette> cassettes = cassetteDao.findByAtmId(atmId);
        inventory.setCassettes(cassettes);
        inventory.recalculateTotalCash();
        inventoryDao.save(inventory);
    }
    
    /**
     * Check for low-cash cassettes and create alerts if needed.
     */
    private void checkAndCreateLowCashAlerts(String atmId) {
        List<AtmCassette> lowCassettes = getLowCassettes(atmId);
        
        for (AtmCassette cassette : lowCassettes) {
            // Check if alert already exists for this denomination
            boolean alertExists = alertDao.existsByAtmIdAndDenominationAndStatus(
                atmId, cassette.getDenomination(), LowCashAlert.AlertStatus.ACTIVE);
            
            if (!alertExists) {
                LowCashAlert alert = new LowCashAlert(
                    null,  // id auto-generated
                    atmId,
                    cassette.getId(),
                    cassette.getDenomination(),
                    cassette.getNoteCount(),
                    cassette.getMinThreshold(),
                    LowCashAlert.AlertStatus.ACTIVE,
                    null,  // acknowledgedBy
                    null,  // acknowledgedAt
                    null,  // resolvedAt
                    LocalDateTime.now()
                );
                alertDao.insert(alert);
                
                log.warn("⚠️ LOW CASH ALERT: ATM {} - ₹{} cassette has {} notes (threshold: {})",
                        atmId, cassette.getDenomination(), cassette.getNoteCount(),
                        cassette.getMinThreshold());
            }
        }
    }
}
```