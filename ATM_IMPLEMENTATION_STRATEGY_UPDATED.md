# ATM Cash Management System - Updated Implementation Strategy
**Date:** January 3, 2026  
**Based on:** ATM Cash Management System - Analysis Report  
**Status:** Final Compatible Strategy Ready for Implementation

---

## Executive Summary

### What Was Analyzed
- **Current Implementation State**: Gateway-centric cash management with stub implementation
- **ATM Cash Management System Report**: Comprehensive specification of correct architecture
- **Database Schema**: Full relational model for ATM cash management
- **Feature Execution Plan**: 5-phase implementation roadmap

### What Was Found
The current implementation handles financial accounting correctly but **lacks physical cash management** (denomination tracking, cassette management, note dispensing algorithms). Per specification, **cash management is an ATM Server (frontend) responsibility**, not Gateway.

### Updated Strategy (This Document)
Comprehensive, backward-compatible implementation plan using:
- ✅ **Dual-Database Architecture**: Local MySQL for ATM cash state + existing Gateway DB
- ✅ **Pure JDBC Data Access**: No ORM framework overhead
- ✅ **Stateful ATM Machine Context**: Singleton holding all local state
- ✅ **Zero Breaking Changes**: Existing gRPC contracts remain identical
- ✅ **Full Auditability**: Complete transaction history with timestamps

---

## Architecture Overview

### High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                  ATM Server (bsync-atm-frontend)                │
│                                                                 │
│  ┌───────────────────────────────────────────────────────────┐  │
│  │  ZK UI Layer (Public & Engineer Screens)                 │  │
│  │  ├─ Withdrawal / Deposit / Balance Inquiry               │  │
│  │  ├─ Engineer Dashboard / Note Replenishment              │  │
│  │  └─ Activity Logs / Status Management                    │  │
│  └───────────────────────────────────────────────────────────┘  │
│                          ▲                                       │
│                          │                                       │
│  ┌───────────────────────┴───────────────────────────────────┐  │
│  │  Service Layer (Business Logic)                          │  │
│  │  ├─ CashInventoryManager (denomination/cassette logic)   │  │
│  │  ├─ AtmMachineContext (singleton state container)        │  │
│  │  ├─ GatewayGrpcClient (backend communication)            │  │
│  │  └─ LocalActivityLog (audit trail)                       │  │
│  └───────────────────────────────────────────────────────────┘  │
│                          ▲                                       │
│                          │                                       │
│  ┌───────────────────────┴───────────────────────────────────┐  │
│  │  Data Access Layer (JDBC)                                │  │
│  │  ├─ CashInventoryDao                                      │  │
│  │  ├─ CassetteDao                                           │  │
│  │  ├─ CassetteTransactionDao                               │  │
│  │  └─ LowCashAlertDao                                       │  │
│  └───────────────────────────────────────────────────────────┘  │
│                          ▲                                       │
│                          │                                       │
│  ┌───────────────────────┴───────────────────────────────────┐  │
│  │  LOCAL MySQL Database                                    │  │
│  │  ├─ atm_cash_inventory (aggregate root)                  │  │
│  │  ├─ atm_cassette (denomination slots)                    │  │
│  │  ├─ cassette_transaction (audit log)                     │  │
│  │  └─ low_cash_alert (operational alerts)                  │  │
│  └───────────────────────────────────────────────────────────┘  │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
       │
       │ gRPC (one-way reads)
       │ - ListAvailableAtms()
       │ - GetAtmInfo()
       │ - Withdraw() / Deposit()
       ▼
┌─────────────────────────────────────────────────────────────────┐
│              Gateway (Banking Backend)                          │
│  - Existing MySQL DB (unchanged)                                │
│  - Card validation, debit/credit, transactions                  │
│  - No knowledge of denomination/cassette state                  │
└─────────────────────────────────────────────────────────────────┘
```

### Key Architectural Principles

| Principle | Details |
|-----------|---------|
| **Responsibility Separation** | ATM Server owns denomination management; Gateway owns financial decisions |
| **Local State Ownership** | Cash inventory, cassettes, activity logs stay LOCAL to ATM |
| **One-Way Communication** | ATM reads from Gateway only for validation; Gateway doesn't read cash state |
| **Dual Database** | ATM has its own MySQL for local state; doesn't interfere with Gateway DB |
| **Pure JDBC** | No ORM framework; full control, minimal overhead |
| **Stateful Context** | Singleton `AtmMachineContext` holds all local state |
| **Auditability** | Every cash movement tracked in `cassette_transaction` table |

---

## Phase 1: Database Setup & Schema Creation

### 1.1 MySQL Configuration

**File**: `bsync-atm-frontend/src/main/resources/application.yml`

```yaml
spring:
  datasource:
    # Option 1: H2 Embedded (Development/Demo)
    url: jdbc:h2:file:./data/atm-cash-inventory;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE
    driver-class-name: org.h2.Driver
    username: sa
    password: 
    
    # Option 2: MySQL (Production)
    # url: jdbc:mysql://localhost:3306/atm_cash_mgmt?allowPublicKeyRetrieval=true&useSSL=false&createDatabaseIfNotExist=true
    # driver-class-name: com.mysql.cj.jdbc.Driver
    # username: atm_user
    # password: secure_password
  
  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
    properties:
      hibernate:
        format_sql: true
        jdbc:
          batch_size: 20
          fetch_size: 100
```

### 1.2 Database Schema SQL

**File**: `bsync-atm-frontend/src/main/resources/db/migration/V1__atm_cash_inventory_schema.sql`

```sql
-- ============================================================================
-- ATM Cash Inventory Management Schema
-- Database: atm_cash_mgmt (or H2 embedded)
-- ============================================================================

-- Table 1: ATM Cash Inventory (Aggregate Root)
CREATE TABLE IF NOT EXISTS atm_cash_inventory (
  atm_id VARCHAR(20) PRIMARY KEY,
  last_updated TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  total_cash_value BIGINT NOT NULL DEFAULT 0 COMMENT 'Total cash in paise',
  version INT NOT NULL DEFAULT 0 COMMENT 'Optimistic locking version',
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  
  INDEX idx_last_updated (last_updated),
  INDEX idx_total_cash (total_cash_value)
) COMMENT='Aggregate root for ATM cash inventory';

-- Table 2: ATM Cassette (Denomination Slots)
CREATE TABLE IF NOT EXISTS atm_cassette (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,
  slot_number INT NOT NULL COMMENT '1-4 typically',
  denomination INT NOT NULL COMMENT '100, 200, 500, 2000',
  note_count INT NOT NULL DEFAULT 0 COMMENT 'Number of notes in cassette',
  max_capacity INT NOT NULL DEFAULT 2000 COMMENT 'Max notes per cassette',
  min_threshold INT NOT NULL DEFAULT 50 COMMENT 'Alert threshold',
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  last_dispensed_at TIMESTAMP(6),
  last_replenished_at TIMESTAMP(6),
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  
  CONSTRAINT uk_atm_slot UNIQUE (atm_id, slot_number),
  CONSTRAINT uk_atm_denomination UNIQUE (atm_id, denomination),
  CONSTRAINT fk_atm_id FOREIGN KEY (atm_id) REFERENCES atm_cash_inventory(atm_id) ON DELETE CASCADE,
  
  INDEX idx_atm_id (atm_id),
  INDEX idx_denomination (denomination),
  INDEX idx_is_active (is_active),
  INDEX idx_note_count (note_count)
) COMMENT='Individual cassette slots with denominations';

-- Table 3: Cassette Transaction Audit Log
CREATE TABLE IF NOT EXISTS cassette_transaction (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,
  cassette_id BIGINT NOT NULL,
  denomination INT NOT NULL,
  transaction_type ENUM('DISPENSE', 'ACCEPT', 'REPLENISH', 'MANUAL_ADJUSTMENT') NOT NULL,
  note_count INT NOT NULL COMMENT 'Number of notes involved',
  previous_count INT NOT NULL COMMENT 'Count before transaction',
  new_count INT NOT NULL COMMENT 'Count after transaction',
  reference_id VARCHAR(40) COMMENT 'Link to Gateway transaction_id',
  engineer_id VARCHAR(20) COMMENT 'Who performed action (for replenish/adjustment)',
  reason VARCHAR(255) COMMENT 'Reason for transaction',
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  
  CONSTRAINT fk_ct_atm_id FOREIGN KEY (atm_id) REFERENCES atm_cash_inventory(atm_id) ON DELETE RESTRICT,
  CONSTRAINT fk_ct_cassette_id FOREIGN KEY (cassette_id) REFERENCES atm_cassette(id) ON DELETE RESTRICT,
  
  INDEX idx_atm_id (atm_id),
  INDEX idx_cassette_id (cassette_id),
  INDEX idx_transaction_type (transaction_type),
  INDEX idx_created_at (created_at),
  INDEX idx_reference_id (reference_id)
) COMMENT='Complete audit trail of all cash movements';

-- Table 4: Low Cash Alert
CREATE TABLE IF NOT EXISTS low_cash_alert (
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
  
  CONSTRAINT fk_lca_atm_id FOREIGN KEY (atm_id) REFERENCES atm_cash_inventory(atm_id) ON DELETE CASCADE,
  CONSTRAINT fk_lca_cassette_id FOREIGN KEY (cassette_id) REFERENCES atm_cassette(id) ON DELETE CASCADE,
  
  INDEX idx_atm_id (atm_id),
  INDEX idx_alert_status (alert_status),
  INDEX idx_created_at (created_at)
) COMMENT='Operational alerts for low-cash conditions';

-- Initial data: Sample ATM with default cassettes
INSERT INTO atm_cash_inventory (atm_id, last_updated, total_cash_value, created_at)
VALUES ('ATM2001001', NOW(), 0, NOW())
ON DUPLICATE KEY UPDATE last_updated = NOW();

INSERT INTO atm_cassette (atm_id, slot_number, denomination, note_count, max_capacity, min_threshold, created_at)
SELECT 'ATM2001001', 1, 2000, 500, 2000, 50, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM atm_cassette WHERE atm_id = 'ATM2001001' AND slot_number = 1)
UNION ALL
SELECT 'ATM2001001', 2, 500, 1000, 2000, 100, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM atm_cassette WHERE atm_id = 'ATM2001001' AND slot_number = 2)
UNION ALL
SELECT 'ATM2001001', 3, 200, 800, 2000, 100, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM atm_cassette WHERE atm_id = 'ATM2001001' AND slot_number = 3)
UNION ALL
SELECT 'ATM2001001', 4, 100, 1500, 2000, 200, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM atm_cassette WHERE atm_id = 'ATM2001001' AND slot_number = 4);

UPDATE atm_cash_inventory 
SET total_cash_value = (
  SELECT COALESCE(SUM(note_count * denomination), 0) 
  FROM atm_cassette 
  WHERE atm_id = 'ATM2001001' AND is_active = TRUE
)
WHERE atm_id = 'ATM2001001';
```

---

## Phase 2: Domain Model & Data Access Layer

### 2.1 Domain Models (Pure Java - No JPA Annotations)

**Location**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/domain/model/`

#### `AtmCashInventory.java`
```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;
import java.util.List;

public class AtmCashInventory {
    private String atmId;
    private LocalDateTime lastUpdated;
    private long totalCashValue;
    private Integer version;
    private LocalDateTime createdAt;
    private List<AtmCassette> cassettes;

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

    public void recalculateTotalCash() {
        this.totalCashValue = cassettes.stream()
                .filter(AtmCassette::isActive)
                .mapToLong(c -> (long) c.getNoteCount() * c.getDenomination())
                .sum();
        this.lastUpdated = LocalDateTime.now();
    }
}
```

#### `AtmCassette.java`
```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;

public class AtmCassette {
    private Long id;
    private String atmId;
    private Integer slotNumber;
    private Integer denomination;
    private Integer noteCount;
    private Integer maxCapacity;
    private Integer minThreshold;
    private Boolean isActive;
    private LocalDateTime lastDispensedAt;
    private LocalDateTime lastReplenishedAt;
    private LocalDateTime createdAt;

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

    // Getters and Setters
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

    // Business methods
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

#### `CassetteTransaction.java`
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
    private String referenceId;
    private String engineerId;
    private String reason;
    private LocalDateTime createdAt;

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

    // Getters and Setters (omitted for brevity - see analysis document)
    public Long getId() { return id; }
    public String getAtmId() { return atmId; }
    public Long getCassetteId() { return cassetteId; }
    public Integer getDenomination() { return denomination; }
    public TransactionType getTransactionType() { return transactionType; }
    public Integer getNoteCount() { return noteCount; }
    public Integer getPreviousCount() { return previousCount; }
    public Integer getNewCount() { return newCount; }
    public String getReferenceId() { return referenceId; }
    public String getEngineerId() { return engineerId; }
    public String getReason() { return reason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
```

#### `LowCashAlert.java`
```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;

public class LowCashAlert {
    
    public enum AlertStatus {
        ACTIVE,
        ACKNOWLEDGED,
        RESOLVED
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

    // Getters (omitted for brevity)
    public Long getId() { return id; }
    public String getAtmId() { return atmId; }
    public AlertStatus getAlertStatus() { return alertStatus; }
    public void setAlertStatus(AlertStatus alertStatus) { this.alertStatus = alertStatus; }
    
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

### 2.2 Data Access Objects (Pure JDBC)

**Location**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/domain/dao/`

*(See analysis document for complete DAO implementations: `CashInventoryDao`, `CassetteDao`, `CassetteTransactionDao`, `LowCashAlertDao`)*

---

## Phase 3: Service Layer (Business Logic)

### 3.1 CashInventoryManager Service

**Location**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/service/CashInventoryManager.java`

This is the **core service** that implements the denomination/note management logic:

```java
package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.domain.dao.*;
import com.finsync.bsync_atm.domain.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class CashInventoryManager {
    
    private static final Logger log = LoggerFactory.getLogger(CashInventoryManager.class);
    
    private final CashInventoryDao inventoryDao;
    private final CassetteDao cassetteDao;
    private final CassetteTransactionDao transactionDao;
    private final LowCashAlertDao alertDao;
    
    private static final int[] DENOMINATIONS = {2000, 500, 200, 100};
    
    public CashInventoryManager(CashInventoryDao inventoryDao,
                               CassetteDao cassetteDao,
                               CassetteTransactionDao transactionDao,
                               LowCashAlertDao alertDao) {
        this.inventoryDao = inventoryDao;
        this.cassetteDao = cassetteDao;
        this.transactionDao = transactionDao;
        this.alertDao = alertDao;
    }
    
    /**
     * Calculate optimal note breakdown for withdrawal.
     * Uses greedy algorithm: dispense largest denominations first.
     */
    public Map<Integer, Integer> calculateNoteBreakdown(String atmId, BigDecimal amount) {
        int remainingAmount = amount.intValue();
        Map<Integer, Integer> breakdown = new LinkedHashMap<>();
        
        List<AtmCassette> cassettes = cassetteDao.findByAtmId(atmId);
        
        // Sort by denomination descending
        cassettes.stream()
            .filter(AtmCassette::isActive)
            .sorted((a, b) -> Integer.compare(b.getDenomination(), a.getDenomination()))
            .forEach(cassette -> {
                if (remainingAmount == 0) return;
                
                int denomination = cassette.getDenomination();
                if (denomination > remainingAmount) return;
                
                int notesNeeded = remainingAmount / denomination;
                int notesAvailable = cassette.getNoteCount();
                int notesToDispense = Math.min(notesNeeded, notesAvailable);
                
                if (notesToDispense > 0) {
                    breakdown.put(denomination, notesToDispense);
                    remainingAmount -= notesToDispense * denomination;
                }
            });
        
        if (remainingAmount > 0) {
            throw new InsufficientNotesException(
                "Cannot dispense exact amount. Remaining: ₹" + remainingAmount);
        }
        
        log.info("Calculated note breakdown for ₹{}: {}", amount, breakdown);
        return breakdown;
    }
    
    /**
     * Check if amount can be dispensed with available notes.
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
     * Execute withdrawal: deduct notes from cassettes.
     * Should be called AFTER Gateway approval.
     */
    public void dispenseNotes(String atmId, Map<Integer, Integer> breakdown, String transactionId) {
        List<AtmCassette> cassettes = cassetteDao.findByAtmId(atmId);
        Map<Integer, AtmCassette> cassetteMap = new HashMap<>();
        cassettes.forEach(c -> cassetteMap.put(c.getDenomination(), c));
        
        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            Integer denomination = entry.getKey();
            Integer count = entry.getValue();
            
            AtmCassette cassette = cassetteMap.get(denomination);
            if (cassette == null) {
                throw new IllegalStateException("No cassette for denomination: ₹" + denomination);
            }
            
            int previousCount = cassette.getNoteCount();
            cassette.dispenseNotes(count);
            cassetteDao.save(cassette);
            
            // Log transaction
            CassetteTransaction txn = new CassetteTransaction(
                null, atmId, cassette.getId(), denomination,
                CassetteTransaction.TransactionType.DISPENSE,
                count, previousCount, cassette.getNoteCount(),
                transactionId, null, null, LocalDateTime.now()
            );
            transactionDao.save(txn);
            
            log.info("Dispensed {} × ₹{} from ATM {}", count, denomination, atmId);
        }
        
        // Update total cash
        updateInventoryTotal(atmId);
        checkLowCash(atmId);
    }
    
    /**
     * Execute deposit: add notes to cassettes.
     * Should be called AFTER Gateway approval.
     */
    public void acceptNotes(String atmId, Map<Integer, Integer> breakdown, String transactionId) {
        List<AtmCassette> cassettes = cassetteDao.findByAtmId(atmId);
        Map<Integer, AtmCassette> cassetteMap = new HashMap<>();
        cassettes.forEach(c -> cassetteMap.put(c.getDenomination(), c));
        
        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            Integer denomination = entry.getKey();
            Integer count = entry.getValue();
            
            AtmCassette cassette = cassetteMap.get(denomination);
            if (cassette == null) {
                throw new IllegalStateException("No cassette for denomination: ₹" + denomination);
            }
            
            int previousCount = cassette.getNoteCount();
            cassette.acceptNotes(count);
            cassetteDao.save(cassette);
            
            // Log transaction
            CassetteTransaction txn = new CassetteTransaction(
                null, atmId, cassette.getId(), denomination,
                CassetteTransaction.TransactionType.ACCEPT,
                count, previousCount, cassette.getNoteCount(),
                transactionId, null, null, LocalDateTime.now()
            );
            transactionDao.save(txn);
            
            log.info("Accepted {} × ₹{} into ATM {}", count, denomination, atmId);
        }
        
        updateInventoryTotal(atmId);
    }
    
    /**
     * Engineer replenishes cassette.
     */
    public void replenishCassette(String atmId, Integer denomination, Integer count, String engineerId) {
        AtmCassette cassette = cassetteDao.findByAtmAndDenomination(atmId, denomination)
            .orElseThrow(() -> new IllegalArgumentException("Cassette not found"));
        
        int previousCount = cassette.getNoteCount();
        cassette.replenish(count);
        cassetteDao.save(cassette);
        
        // Log transaction
        CassetteTransaction txn = new CassetteTransaction(
            null, atmId, cassette.getId(), denomination,
            CassetteTransaction.TransactionType.REPLENISH,
            count, previousCount, cassette.getNoteCount(),
            null, engineerId, "Engineer replenishment", LocalDateTime.now()
        );
        transactionDao.save(txn);
        
        updateInventoryTotal(atmId);
        log.info("Replenished {} × ₹{} by engineer {} in ATM {}", count, denomination, engineerId, atmId);
    }
    
    /**
     * Get inventory for dashboard display.
     */
    public AtmCashInventory getInventory(String atmId) {
        return inventoryDao.findById(atmId)
            .map(inv -> {
                inv.setCassettes(cassetteDao.findByAtmId(atmId));
                return inv;
            })
            .orElseThrow(() -> new IllegalArgumentException("ATM not found: " + atmId));
    }
    
    /**
     * Get all low-cash cassettes.
     */
    public List<AtmCassette> getLowCassettes(String atmId) {
        return cassetteDao.findLowCassettes(atmId);
    }
    
    /**
     * Get transaction history.
     */
    public List<CassetteTransaction> getTransactionHistory(String atmId, int limit) {
        return transactionDao.findByAtmId(atmId, limit);
    }
    
    // Private helpers
    
    private void updateInventoryTotal(String atmId) {
        AtmCashInventory inventory = inventoryDao.findById(atmId).orElseThrow();
        List<AtmCassette> cassettes = cassetteDao.findByAtmId(atmId);
        inventory.setCassettes(cassettes);
        inventory.recalculateTotalCash();
        inventoryDao.save(inventory);
    }
    
    private void checkLowCash(String atmId) {
        List<AtmCassette> lowCassettes = cassetteDao.findLowCassettes(atmId);
        for (AtmCassette cassette : lowCassettes) {
            // Check if alert already exists
            boolean alertExists = alertDao.findActiveAlert(atmId, cassette.getId()).isPresent();
            if (!alertExists) {
                LowCashAlert alert = new LowCashAlert(
                    null, atmId, cassette.getId(), cassette.getDenomination(),
                    cassette.getNoteCount(), cassette.getMinThreshold(),
                    LowCashAlert.AlertStatus.ACTIVE,
                    null, null, null, LocalDateTime.now()
                );
                alertDao.save(alert);
                log.warn("LOW CASH ALERT: ATM {} denomination ₹{} has only {} notes (threshold: {})",
                    atmId, cassette.getDenomination(), cassette.getNoteCount(), cassette.getMinThreshold());
            }
        }
    }
}
```

### 3.2 Exception Classes

**Location**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/exception/`

```java
public class InsufficientNotesException extends RuntimeException {
    public InsufficientNotesException(String message) {
        super(message);
    }
}
```

---

## Phase 4: UI Layer Integration

### 4.1 Updated Withdrawal Composer

**Modify**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/WithdrawComposer.java`

```java
@Wire private Label statusLabel;
@Wire private Button withdrawBtn;

private final CashInventoryManager cashInventory;

@Listen("onClick = #withdrawBtn")
public void onWithdraw(Event event) {
    try {
        BigDecimal amount = parseAmount();
        
        // STEP 1: Check LOCAL denomination availability FIRST
        String atmId = AtmMachineContext.getInstance().getBoundAtmId();
        if (!cashInventory.canDispense(atmId, amount)) {
            statusLabel.setValue("❌ Cannot dispense exact amount. Please try different amount.");
            return;
        }
        
        // Pre-calculate breakdown
        Map<Integer, Integer> noteBreakdown = cashInventory.calculateNoteBreakdown(atmId, amount);
        
        // STEP 2: Request Gateway approval
        WithdrawResponse response = gatewayGrpcClient.withdraw(amount, pin);
        
        if (response.getStatus() == TransactionStatus.APPROVED) {
            // STEP 3: Gateway approved - NOW dispense notes locally
            try {
                cashInventory.dispenseNotes(atmId, noteBreakdown, response.getTransactionId());
                
                // Store for receipt display
                Executions.getCurrent().getSession()
                    .setAttribute("dispensedNotes", noteBreakdown);
                
                Executions.sendRedirect("/pages/receipt.zul");
                
            } catch (Exception e) {
                log.error("CRITICAL: Gateway approved but local dispense failed!", e);
                statusLabel.setValue("⚠️ Transaction approved but cash dispense failed. Contact support.");
                // TODO: Send alert to operations
            }
        } else {
            statusLabel.setValue("❌ " + response.getStatus());
        }
        
    } catch (InsufficientNotesException e) {
        statusLabel.setValue("❌ " + e.getMessage());
    }
}
```

### 4.2 Engineer Dashboard

**New File**: `bsync-atm-frontend/src/main/webapp/secure/cash-dashboard.zul`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<zk>
    <window title="💰 Cash Management Dashboard" border="normal" width="100%">
        
        <tabbox>
            <tabs>
                <tab label="Cassette Status"/>
                <tab label="Replenish Notes"/>
                <tab label="Transaction History"/>
            </tabs>
            <tabpanels>
                
                <!-- Tab 1: Cassette Status -->
                <tabpanel>
                    <grid model="@load(vm.cassettes)" emptyMessage="No cassettes found">
                        <columns>
                            <column label="Denomination"/>
                            <column label="Current Notes"/>
                            <column label="Capacity"/>
                            <column label="Status"/>
                        </columns>
                        <template name="model">
                            <row>
                                <label value="₹@{each.denomination}"/>
                                <label value="@{each.noteCount}"/>
                                <label value="@{each.maxCapacity}"/>
                                <label value="@{each.isLow() ? '🔴 Low' : '🟢 OK'}"/>
                            </row>
                        </template>
                    </grid>
                    <label value="Total Cash: ₹@{vm.inventory.totalCashValue / 100}"/>
                </tabpanel>
                
                <!-- Tab 2: Replenish -->
                <tabpanel>
                    <hbox>
                        <intbox id="denominationBox" placeholder="Denomination"/>
                        <intbox id="countBox" placeholder="Note Count"/>
                        <button label="Replenish" onClick="@command('replenish')"/>
                    </hbox>
                </tabpanel>
                
                <!-- Tab 3: History -->
                <tabpanel>
                    <grid model="@load(vm.transactions)" emptyMessage="No transactions">
                        <columns>
                            <column label="Type"/>
                            <column label="Denomination"/>
                            <column label="Count"/>
                            <column label="Time"/>
                        </columns>
                        <template name="model">
                            <row>
                                <label value="@{each.transactionType}"/>
                                <label value="₹@{each.denomination}"/>
                                <label value="@{each.noteCount}"/>
                                <label value="@{each.createdAt}"/>
                            </row>
                        </template>
                    </grid>
                </tabpanel>
                
            </tabpanels>
        </tabbox>
        
    </window>
</zk>
```

---

## Phase 5: Integration Points

### 5.1 Gateway gRPC Changes (Minimal)

**No changes to withdrawal/deposit contracts!** Only adds read-only ATM info endpoints:

**Extend**: `gateway/src/main/proto/atm_service.proto`

```protobuf
service AtmService {
  // Existing RPCs unchanged
  rpc Withdraw (WithdrawRequest) returns (WithdrawResponse);
  rpc Deposit (DepositRequest) returns (DepositResponse);
  
  // NEW: Get ATM list for binding
  rpc ListAvailableAtms (ListAvailableAtmsRequest) returns (ListAvailableAtmsResponse);
  
  // NEW: Get ATM info
  rpc GetAtmInfo (GetAtmInfoRequest) returns (GetAtmInfoResponse);
}

message AtmSummary {
  string atm_id = 1;
  string location = 2;
  string atm_type = 3;
  string ifsc_code = 4;
}

// ... (see specification for full definitions)
```

### 5.2 gRPC Client Extension

**Modify**: `bsync-atm-frontend/.../logic/service/GatewayGrpcClient.java`

Add methods:
- `listAvailableAtms()`
- `getAtmInfo(atmId)`

These are read-only - no impact on existing withdrawal/deposit.

---

## Implementation Checklist

### Week 1: Database & Domain Model
- [ ] Create H2/MySQL database schema (migration file)
- [ ] Implement `AtmCashInventory`, `AtmCassette`, `CassetteTransaction`, `LowCashAlert` POJOs
- [ ] Implement DAOs: `CashInventoryDao`, `CassetteDao`, `CassetteTransactionDao`, `LowCashAlertDao`
- [ ] Unit tests for all DAOs
- [ ] Verify schema initialization on startup

### Week 2: Service Layer
- [ ] Implement `CashInventoryManager` service
- [ ] Implement `InsufficientNotesException`
- [ ] Unit tests for denomination calculation (various amounts)
- [ ] Unit tests for note dispensing
- [ ] Integration tests with database

### Week 3: UI Integration
- [ ] Update `WithdrawComposer` with denomination check
- [ ] Update `DepositComposer` with note simulation
- [ ] Update `ReceiptComposer` to show note breakdown
- [ ] Create Engineer Dashboard ZUL & Composer
- [ ] Implement note replenishment UI
- [ ] End-to-end withdrawal flow testing

### Week 4: Operational Features
- [ ] Implement low-cash alert detection
- [ ] Create transaction history display
- [ ] Add activity log viewer
- [ ] Implement ATM state machine (separate task)
- [ ] Full system integration testing

---

## Risk Mitigation

| Risk | Mitigation |
|------|-----------|
| **Duplicate transactions** | Use reference_id (Gateway transaction_id) to idempotently track dispenses |
| **Network failure after Gateway approval** | Store pending dispense in DB, retry on reconnect |
| **Cassette capacity exceeded** | Validation in `acceptNotes()` prevents overflow |
| **Low-cash not alerted** | Automated check after every dispense creates alert |
| **Data inconsistency** | Single source of truth is database; reload from DB on startup |
| **Concurrent withdrawals** | Database-level constraints (UNIQUE keys, FK constraints) |

---

## Deployment Considerations

### Development/Demo
- Use **H2 embedded database** (`./data/atm-cash-inventory`)
- Auto-initialize schema on startup
- Pre-populated with sample ATM (ATM2001001)

### Production
- Use **persistent MySQL** on dedicated server
- Run migration: `V1__atm_cash_inventory_schema.sql`
- Backup strategy: nightly DB backups
- Monitoring: Query low-cash alerts periodically
- Operations dashboard: SQL queries for analytics

### Zero-Downtime Update Path
1. Deploy schema migrations (backward compatible)
2. Deploy new JAR with DAOs + service layer
3. Deploy new UI ZUL files
4. No existing Gateway changes required
5. Public-facing functionality unchanged during deployment

---

## Success Criteria

✅ **Functional**: Withdrawal amounts validated against note availability before Gateway call  
✅ **Reliable**: Complete audit trail of every cash movement  
✅ **Observable**: Engineer dashboard shows cassette status & low-cash alerts  
✅ **Scalable**: Database queries efficient with proper indexes  
✅ **Backward-Compatible**: No breaking changes to gRPC contracts  
✅ **Testable**: Full unit & integration test coverage  
✅ **Auditable**: every denomination transaction logged with timestamp, reference_id, engineer info  

---

## Timeline Summary

| Phase | Duration | Deliverables |
|-------|----------|--------------|
| Phase 1: DB & Schema | 3-4 days | Migration file, POJO models |
| Phase 2: Data Access | 3-4 days | JDBC DAOs, unit tests |
| Phase 3: Service Logic | 4-5 days | CashInventoryManager, all business logic |
| Phase 4: UI Integration | 5-6 days | Withdrawal/Deposit update, Engineer Dashboard |
| Phase 5: Testing & Polish | 3-4 days | End-to-end tests, documentation |
| **Total** | **~3 weeks** | **Complete system ready for production** |

---

## Next Steps

1. **Approve Architecture**: Review this document with team
2. **Setup Database**: Create H2/MySQL instance, run migrations
3. **Start Week 1**: Implement schema + DAOs
4. **Daily Standups**: Track progress against checklist
5. **Weekly Reviews**: Verify each phase deliverables
6. **Production Readiness**: Final testing, deployment plan

---

**Document Version**: 1.0  
**Last Updated**: January 3, 2026  
**Status**: Ready for Implementation
