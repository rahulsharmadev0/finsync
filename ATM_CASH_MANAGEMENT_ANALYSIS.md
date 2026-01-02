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

### ~~Gateway Repository (DEPRECATED)~~

> ⚠️ **DEPRECATED**: Database-backed cassette tracking in Gateway is NOT recommended per specification. ATM Server should use local file storage instead.

---

### Engineer Dashboard (ATM Server UI)

Create a new page for ATM technicians to manage cash inventory:

**File: `engineer-dashboard.zul`**

```xml
<?page title="ATM Cash Management - Engineer Dashboard"?>
<zk>
    <window title="ATM Cash Inventory Management" border="normal" width="600px"
            apply="com.finsync.bsync_atm.ui.pages.EngineerDashboardComposer">
        
        <vlayout spacing="20px">
            <hlayout>
                <label value="ATM ID:" style="font-weight:bold"/>
                <label id="atmIdLabel"/>
                <label value="Last Updated:" style="margin-left:20px"/>
                <label id="lastUpdatedLabel"/>
            </hlayout>
            
            <grid id="cassetteGrid">
                <columns>
                    <column label="Slot" width="60px"/>
                    <column label="Denomination" width="100px"/>
                    <column label="Notes" width="80px"/>
                    <column label="Value" width="120px"/>
                    <column label="Status" width="100px"/>
                    <column label="Action" width="150px"/>
                </columns>
            </grid>
            
            <hlayout spacing="10px">
                <label value="Total Cash:" style="font-weight:bold;font-size:16px"/>
                <label id="totalCashLabel" style="font-size:16px;color:green"/>
            </hlayout>
            
            <separator bar="true"/>
            
            <groupbox title="Replenish Cassette">
                <hlayout spacing="10px">
                    <label value="Denomination:"/>
                    <combobox id="denomCombo" readonly="true">
                        <comboitem label="₹2000" value="2000"/>
                        <comboitem label="₹500" value="500"/>
                        <comboitem label="₹200" value="200"/>
                        <comboitem label="₹100" value="100"/>
                    </combobox>
                    <label value="Notes to Add:"/>
                    <intbox id="notesToAdd" width="80px"/>
                    <button id="btnReplenish" label="Replenish"/>
                </hlayout>
            </groupbox>
            
            <button id="btnRefresh" label="🔄 Refresh"/>
        </vlayout>
    </window>
</zk>
```

**File: `EngineerDashboardComposer.java`**

```java
package com.finsync.bsync_atm.ui.pages;

import com.finsync.bsync_atm.logic.dto.CashCassette;
import com.finsync.bsync_atm.logic.dto.CashInventory;
import com.finsync.bsync_atm.logic.service.CashInventoryManager;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.*;
import org.zkoss.zul.*;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class EngineerDashboardComposer extends SelectorComposer<Component> {
    
    @Wire private Label atmIdLabel;
    @Wire private Label lastUpdatedLabel;
    @Wire private Label totalCashLabel;
    @Wire private Grid cassetteGrid;
    @Wire private Combobox denomCombo;
    @Wire private Intbox notesToAdd;
    
    private final CashInventoryManager cashManager = CashInventoryManager.getInstance();
    private final NumberFormat currencyFormat = NumberFormat.getCurrencyInstance(new Locale("en", "IN"));
    
    @Override
    public void doAfterCompose(Component comp) throws Exception {
        super.doAfterCompose(comp);
        loadInventory();
    }
    
    @Listen("onClick=#btnRefresh")
    public void onRefresh() {
        loadInventory();
    }
    
    @Listen("onClick=#btnReplenish")
    public void onReplenish() {
        if (denomCombo.getSelectedItem() == null || notesToAdd.getValue() == null) {
            Messagebox.show("Please select denomination and enter note count");
            return;
        }
        
        int denomination = Integer.parseInt(denomCombo.getSelectedItem().getValue().toString());
        int count = notesToAdd.getValue();
        
        try {
            cashManager.replenishCassette(denomination, count);
            Messagebox.show("✅ Replenished " + count + " × ₹" + denomination);
            loadInventory();
        } catch (Exception e) {
            Messagebox.show("❌ Error: " + e.getMessage());
        }
    }
    
    private void loadInventory() {
        CashInventory inventory = cashManager.getInventory();
        
        atmIdLabel.setValue(inventory.getAtmId());
        lastUpdatedLabel.setValue(inventory.getLastUpdated()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        totalCashLabel.setValue(currencyFormat.format(inventory.getTotalCashValue()));
        
        Rows rows = new Rows();
        for (CashCassette cassette : inventory.getCassettes()) {
            Row row = new Row();
            row.appendChild(new Label(String.valueOf(cassette.getSlotNumber())));
            row.appendChild(new Label("₹" + cassette.getDenomination()));
            row.appendChild(new Label(String.valueOf(cassette.getNoteCount())));
            row.appendChild(new Label(currencyFormat.format(cassette.getAvailableValue())));
            
            String status = cassette.isLow() ? "⚠️ LOW" : 
                           !cassette.isActive() ? "❌ INACTIVE" : "✅ OK";
            row.appendChild(new Label(status));
            
            Button viewBtn = new Button("View Details");
            row.appendChild(viewBtn);
            
            rows.appendChild(row);
        }
        
        cassetteGrid.getRows().detach();
        cassetteGrid.appendChild(rows);
    }
}
```

### Proto Enhancement (Optional)

> **Note**: Since cash denomination management is now LOCAL to ATM Server, proto changes are **optional**. The Gateway doesn't need to know about note breakdown - it only handles financial authorization. However, if you want the Gateway to log note details for audit purposes, you can add these fields:

```protobuf
// OPTIONAL: Add to atm_service.proto for audit logging only

// Note denomination breakdown (for audit logging)
message NoteDenomination {
  int32 denomination = 1;  // 100, 200, 500, 2000
  int32 count = 2;         // Number of notes
}

// OPTIONAL: Add to WithdrawResponse for receipt sync
message WithdrawResponse {
  TransactionStatus status = 1;
  string transaction_id = 2;
  int64 timestamp = 3;
  Amount balance = 4;
  string account_number = 5;
  Amount withdrawn_amount = 6;
  // OPTIONAL: Note breakdown (ATM Server populates this locally, not from Gateway)
  // repeated NoteDenomination dispensed_notes = 7;
}
```

### ~~Gateway AtmCashDispenseStep (NO LONGER RECOMMENDED)~~

> ⚠️ **Architecture Change**: The `AtmCashDispenseStep` in Gateway should **ONLY** handle:
> - Validating ATM exists
> - Checking total cash availability (coarse check)
> - Recording the transaction
>
> **Denomination-level dispensing is handled by ATM Server LOCALLY after Gateway approval.**

**Recommended Simplified Gateway Step:**

```java
@Slf4j
@Component
@RequiredArgsConstructor
public class AtmCashDispenseStep implements Step<AtmExecutionContext, Void> {

    private final AtmRepository atmRepository;

    @Override
    public Result<Void> execute(AtmExecutionContext ctx) {
        String atmId = ctx.getAtmId();
        BigDecimal amount = ctx.get("amount");

        log.info("Recording Cash Dispense: atmId={}, amount={}", atmId, amount);

        try {
            // Simple coarse balance check (fine-grained check done by ATM Server)
            Atm atm = atmRepository.findById(atmId).orElseThrow();
            
            if (atm.getCurrentCashBalance().compareTo(amount) < 0) {
                return Result.failure(new AtmException("Insufficient ATM cash"));
            }
            
            // Record the deduction (ATM Server handles actual note dispensing)
            atm.markPersisted();
            atm.setCurrentCashBalance(atm.getCurrentCashBalance().subtract(amount));
            atmRepository.save(atm);
            
            log.info("Cash dispense recorded: atmId={}, amount={}", atmId, amount);
            return Result.success(null);
            
        } catch (Exception e) {
            log.error("Failed to record cash dispense: atmId={}, amount={}", atmId, amount, e);
            return Result.failure(e);
        }
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext ctx, Void outcome, FailureDetail failure) {
        String atmId = ctx.getAtmId();
        BigDecimal amount = ctx.get("amount");

        log.warn("Compensating Cash Dispense: Re-crediting amount to ATM {}", atmId);

        try {
            Atm atm = atmRepository.findById(atmId).orElseThrow();
            atm.markPersisted();
            atm.setCurrentCashBalance(atm.getCurrentCashBalance().add(amount));
            atmRepository.save(atm);
            
            return Result.success(null);
        } catch (Exception e) {
            log.error("Failed to compensate ATM cash balance for atm: {}", atmId, e);
            return Result.failure(e);
        }
    }
}
```
```

---

## 📋 Implementation Roadmap

> **Architecture Note**: Per specification, cash denomination management is an **ATM Server (bsync-atm-frontend)** responsibility. The Gateway only handles financial authorization.

### Phase 1: ATM Server Core (Priority: **CRITICAL**)

| Task | Location | Estimated Effort | Dependencies |
|------|----------|------------------|--------------|
| Create `CashCassette.java` DTO | bsync-atm-frontend | 0.5 hour | None |
| Create `CashInventory.java` DTO | bsync-atm-frontend | 0.5 hour | None |
| Create `InsufficientNotesException.java` | bsync-atm-frontend | 0.5 hour | None |
| Create `CashInventoryManager.java` | bsync-atm-frontend | 3 hours | DTOs created |
| Add Gson dependency to pom.xml | bsync-atm-frontend | 0.25 hour | None |
| Create config directory `~/.bsync-atm/` | ATM Server startup | 0.25 hour | None |

### Phase 2: ATM Server UI Updates (Priority: High)

| Task | Location | Estimated Effort | Dependencies |
|------|----------|------------------|--------------|
| Update `WithdrawComposer.java` | bsync-atm-frontend | 2 hours | Phase 1 complete |
| Update `DepositComposer.java` | bsync-atm-frontend | 2 hours | Phase 1 complete |
| Update `ReceiptComposer.java` | bsync-atm-frontend | 1 hour | Phase 1 complete |
| Create `EngineerDashboardComposer.java` | bsync-atm-frontend | 3 hours | Phase 1 complete |
| Create `engineer-dashboard.zul` | bsync-atm-frontend | 1 hour | Composer created |
| Unit tests for CashInventoryManager | bsync-atm-frontend | 2 hours | Phase 1 complete |

### Phase 3: Gateway Simplification (Priority: Medium)

| Task | Location | Estimated Effort | Dependencies |
|------|----------|------------------|--------------|
| Simplify `AtmCashDispenseStep` | gateway | 1 hour | None |
| Simplify `AtmCashAcceptStep` | gateway | 1 hour | None |
| Remove CashDispenserService (if exists) | gateway | 0.5 hour | None |
| Update documentation | gateway/docs | 1 hour | All changes |

### Phase 4: Integration Testing (Priority: High)

| Task | Location | Estimated Effort | Dependencies |
|------|----------|------------------|--------------|
| End-to-end withdrawal flow test | both | 2 hours | Phase 1, 2 complete |
| End-to-end deposit flow test | both | 2 hours | Phase 1, 2 complete |
| Edge case testing (low cash, exact amounts) | both | 2 hours | All phases |
| Engineer dashboard testing | bsync-atm-frontend | 1 hour | Phase 2 complete |

---

## 🔧 Testing Strategy

### Unit Tests (ATM Server)

```java
@Test
void calculateNoteBreakdown_OptimalDispense() {
    // Setup: ATM with 100 notes each of 2000, 500, 200, 100
    CashInventoryManager manager = CashInventoryManager.getInstance();
    
    // Test: Withdraw 5700
    Map<Integer, Integer> breakdown = manager.calculateNoteBreakdown(
        BigDecimal.valueOf(5700));
    
    // Expected: 2×2000 + 3×500 + 1×200 = 5700
    assertEquals(2, breakdown.get(2000));
    assertEquals(3, breakdown.get(500));
    assertEquals(1, breakdown.get(200));
    assertFalse(breakdown.containsKey(100));
}

@Test
void calculateNoteBreakdown_InsufficientDenominations() {
    // Setup: ATM with only 2000 notes
    // (requires test fixture to set cassette state)
    
    // Test: Withdraw 1500 (not possible with only 2000 notes)
    assertThrows(InsufficientNotesException.class, () -> 
        manager.calculateNoteBreakdown(BigDecimal.valueOf(1500)));
}

@Test
void canDispense_ReturnsFalseForUndispensableAmount() {
    // Test: Check if 1500 can be dispensed when only 2000 notes available
    assertFalse(manager.canDispense(BigDecimal.valueOf(1500)));
}

@Test
void replenishCassette_UpdatesInventory() {
    CashInventoryManager manager = CashInventoryManager.getInstance();
    int initialCount = manager.getInventory().getCassettes().stream()
            .filter(c -> c.getDenomination() == 500)
            .findFirst()
            .map(CashCassette::getNoteCount)
            .orElse(0);
    
    manager.replenishCassette(500, 100);
    
    int newCount = manager.getInventory().getCassettes().stream()
            .filter(c -> c.getDenomination() == 500)
            .findFirst()
            .map(CashCassette::getNoteCount)
            .orElse(0);
    
    assertEquals(initialCount + 100, newCount);
}
```

### Integration Tests (End-to-End Flow)

```java
@Test
void fullWithdrawalFlow_ChecksLocalThenGateway() {
    // Given: ATM with known inventory state
    CashInventoryManager manager = CashInventoryManager.getInstance();
    CashInventory initial = manager.getInventory();
    
    // When: User initiates withdrawal of 4000
    // Step 1: Check LOCAL availability (ATM Server)
    assertTrue(manager.canDispense(BigDecimal.valueOf(4000)));
    
    // Step 2: Calculate breakdown BEFORE Gateway call
    Map<Integer, Integer> breakdown = manager.calculateNoteBreakdown(
            BigDecimal.valueOf(4000));
    assertEquals(2, breakdown.get(2000));
    
    // Step 3: Simulate Gateway approval (mock gRPC call)
    WithdrawResponse response = mockAtmService.withdraw(request);
    assertEquals(TransactionStatus.SUCCESS, response.getStatus());
    
    // Step 4: Dispense notes locally (AFTER Gateway approval)
    manager.dispenseNotes(breakdown);
    
    // Then: Local inventory updated
    CashInventory updated = manager.getInventory();
    assertTrue(updated.getTotalCashValue() < initial.getTotalCashValue());
}

@Test
void withdrawalDeclined_WhenInsufficientLocalNotes() {
    // Given: ATM with only 2000 notes
    // (setup test fixture)
    
    // When: User tries to withdraw 1500
    boolean canDispense = manager.canDispense(BigDecimal.valueOf(1500));
    
    // Then: Declined BEFORE calling Gateway (saves unnecessary network call)
    assertFalse(canDispense);
    // Gateway should NOT be called
    verify(mockAtmService, never()).withdraw(any());
}
```

---

## 📊 Summary

### Corrected Architecture

| Responsibility | Owner | Implementation |
|----------------|-------|----------------|
| **Denomination Tracking** | ATM Server | `CashInventoryManager` with local JSON file |
| **Note Dispensing Logic** | ATM Server | Greedy algorithm in `calculateNoteBreakdown()` |
| **Cassette Management** | ATM Server | `CashCassette` DTO, local file persistence |
| **Note Replenishment** | ATM Server | Engineer Dashboard UI |
| **Financial Authorization** | Gateway | Existing step executor pattern |
| **Account Debit/Credit** | Gateway | Existing transaction logic |
| **Total Cash Balance (Coarse)** | Gateway | `Atm.currentCashBalance` for reporting |

### Before vs After Implementation

| Category | Current State | After Implementation |
|----------|---------------|---------------------|
| **Balance Tracking** | ✅ Total only (Gateway) | ✅ Total + Per-denomination (ATM Server) |
| **Withdrawal Logic** | ⚠️ Amount deduction only | ✅ Smart note dispensing (local) |
| **Deposit Logic** | ⚠️ Amount addition only | ✅ Note-level tracking (local) |
| **Availability Check** | ⚠️ Total balance check | ✅ Denomination availability (local FIRST) |
| **Receipt Details** | ❌ No note breakdown | ✅ Full note breakdown |
| **Cassette Management** | ❌ Not implemented | ✅ Full cassette inventory (local) |
| **Low Cash Alerts** | ❌ Not implemented | ✅ Per-denomination alerts |
| **Engineer UI** | ❌ Not implemented | ✅ Dashboard for replenishment |
| **Persistence** | Database (wrong place) | Local JSON file (correct) |

### Key Architecture Benefits

1. **Offline Capability**: ATM can check note availability even if Gateway is temporarily unreachable
2. **Reduced Latency**: No network call needed for denomination check
3. **Proper Separation**: Gateway handles money, ATM Server handles physical cash
4. **Realistic Simulation**: Matches real-world ATM behavior
5. **Scalability**: Gateway not burdened with per-ATM cassette tracking

---

## 📚 References

### ATM Server (bsync-atm-frontend) - Where Cash Management Should Live
- Withdrawal UI: `bsync-atm-frontend/src/main/java/.../ui/pages/WithdrawComposer.java`
- Deposit UI: `bsync-atm-frontend/src/main/java/.../ui/pages/DepositComposer.java`
- Receipt UI: `bsync-atm-frontend/src/main/java/.../ui/pages/ReceiptComposer.java`
- Proto Definition: `bsync-atm-frontend/src/main/proto/atm_service.proto`
- **NEW**: Cash Inventory Manager (to create)
- **NEW**: Engineer Dashboard (to create)

### Gateway - Financial Authorization Only
- ATM Entity: `gateway/src/main/java/com/finsync/bankingsystem/gateway/domain/entity/Atm.java`
- Cash Dispense Step: `gateway/src/main/java/.../atm/execution/steps/AtmCashDispenseStep.java`
- Cash Accept Step: `gateway/src/main/java/.../atm/execution/steps/AtmCashAcceptStep.java`
- ATM Repository: `gateway/src/main/java/.../domain/repository/AtmRepository.java`

### Local Storage (ATM Server)
- Config Directory: `~/.bsync-atm/`
- Inventory File: `~/.bsync-atm/atm-cash-inventory.json`

---

## 📝 Change Log

| Date | Change | Author |
|------|--------|--------|
| Initial | Created comprehensive analysis | Copilot |
| Update | Corrected architecture per ATM Server spec - cash management moved from Gateway to ATM Server | Copilot |
