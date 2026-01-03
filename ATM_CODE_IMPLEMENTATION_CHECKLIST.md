# ATM Cash Management - Detailed Code Implementation Checklist

**Date**: January 3, 2026  
**Purpose**: Step-by-step implementation guide with exact file paths and code templates  
**Status**: Ready for developers to start implementation

---

## Phase 1: Database Setup & Domain Models (Week 1)

### 1.1 Database Migration File

**File to Create**: `bsync-atm-frontend/src/main/resources/db/migration/V1__atm_cash_inventory_schema.sql`

```sql
-- ============================================================================
-- ATM Cash Inventory Management Schema - Initial Setup
-- ============================================================================

CREATE TABLE IF NOT EXISTS atm_cash_inventory (
  atm_id VARCHAR(20) PRIMARY KEY,
  last_updated TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  total_cash_value BIGINT NOT NULL DEFAULT 0,
  version INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  
  INDEX idx_last_updated (last_updated),
  INDEX idx_total_cash (total_cash_value)
) COMMENT='Aggregate root for ATM cash inventory';

CREATE TABLE IF NOT EXISTS atm_cassette (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,
  slot_number INT NOT NULL,
  denomination INT NOT NULL,
  note_count INT NOT NULL DEFAULT 0,
  max_capacity INT NOT NULL DEFAULT 2000,
  min_threshold INT NOT NULL DEFAULT 50,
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
) COMMENT='Individual cassette slots';

CREATE TABLE IF NOT EXISTS cassette_transaction (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,
  cassette_id BIGINT NOT NULL,
  denomination INT NOT NULL,
  transaction_type ENUM('DISPENSE', 'ACCEPT', 'REPLENISH', 'MANUAL_ADJUSTMENT') NOT NULL,
  note_count INT NOT NULL,
  previous_count INT NOT NULL,
  new_count INT NOT NULL,
  reference_id VARCHAR(40),
  engineer_id VARCHAR(20),
  reason VARCHAR(255),
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  
  CONSTRAINT fk_ct_atm_id FOREIGN KEY (atm_id) REFERENCES atm_cash_inventory(atm_id) ON DELETE RESTRICT,
  CONSTRAINT fk_ct_cassette_id FOREIGN KEY (cassette_id) REFERENCES atm_cassette(id) ON DELETE RESTRICT,
  
  INDEX idx_atm_id (atm_id),
  INDEX idx_cassette_id (cassette_id),
  INDEX idx_transaction_type (transaction_type),
  INDEX idx_created_at (created_at),
  INDEX idx_reference_id (reference_id)
) COMMENT='Complete audit trail';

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
) COMMENT='Low-cash alerts';

-- Initial data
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

**Checklist**:
- [ ] File created in correct location
- [ ] Schema matches specification
- [ ] Indexes defined for performance
- [ ] Initial data inserted for sample ATM
- [ ] Total cash recalculated after inserts
- [ ] Tested with H2 and MySQL

---

### 1.2 Domain Models (POJOs)

**Files to Create**:

#### `AtmCashInventory.java`
**Path**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/domain/model/AtmCashInventory.java`

```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Aggregate root representing ATM cash inventory.
 * No JPA annotations - pure POJO for JDBC mapping.
 */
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

    /**
     * Recalculate total cash from cassettes.
     */
    public void recalculateTotalCash() {
        if (cassettes == null || cassettes.isEmpty()) {
            this.totalCashValue = 0;
            return;
        }
        
        this.totalCashValue = cassettes.stream()
                .filter(AtmCassette::isActive)
                .mapToLong(c -> (long) c.getNoteCount() * c.getDenomination())
                .sum();
        this.lastUpdated = LocalDateTime.now();
    }

    @Override
    public String toString() {
        return "AtmCashInventory{" +
                "atmId='" + atmId + '\'' +
                ", totalCashValue=" + totalCashValue +
                ", cassettes=" + (cassettes != null ? cassettes.size() : 0) +
                '}';
    }
}
```

**Checklist**:
- [ ] Class created in `domain/model/`
- [ ] No JPA annotations
- [ ] All getters/setters implemented
- [ ] `recalculateTotalCash()` method works correctly
- [ ] Unit tested: calculates zero when cassettes empty
- [ ] Unit tested: calculates sum correctly when cassettes have notes

#### `AtmCassette.java`
**Path**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/domain/model/AtmCassette.java`

```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;

/**
 * Represents a single cassette (denomination slot) in the ATM.
 * Encapsulates note count and business rules.
 */
public class AtmCassette {
    private Long id;
    private String atmId;
    private Integer slotNumber;      // 1-4
    private Integer denomination;    // 100, 200, 500, 2000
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

    // Getters
    public Long getId() { return id; }
    public String getAtmId() { return atmId; }
    public Integer getSlotNumber() { return slotNumber; }
    public Integer getDenomination() { return denomination; }
    public Integer getNoteCount() { return noteCount; }
    public Integer getMaxCapacity() { return maxCapacity; }
    public Integer getMinThreshold() { return minThreshold; }
    public Boolean isActive() { return isActive != null && isActive; }
    public LocalDateTime getLastDispensedAt() { return lastDispensedAt; }
    public LocalDateTime getLastReplenishedAt() { return lastReplenishedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    // Setters
    public void setId(Long id) { this.id = id; }
    public void setAtmId(String atmId) { this.atmId = atmId; }
    public void setSlotNumber(Integer slotNumber) { this.slotNumber = slotNumber; }
    public void setDenomination(Integer denomination) { this.denomination = denomination; }
    public void setNoteCount(Integer noteCount) { this.noteCount = noteCount; }
    public void setMaxCapacity(Integer maxCapacity) { this.maxCapacity = maxCapacity; }
    public void setMinThreshold(Integer minThreshold) { this.minThreshold = minThreshold; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    public void setLastDispensedAt(LocalDateTime lastDispensedAt) { this.lastDispensedAt = lastDispensedAt; }
    public void setLastReplenishedAt(LocalDateTime lastReplenishedAt) { this.lastReplenishedAt = lastReplenishedAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    // Business Logic
    
    /**
     * Check if cassette has sufficient notes for dispense.
     */
    public boolean hasNotes(int count) {
        return isActive() && noteCount >= count;
    }

    /**
     * Check if cassette is running low.
     */
    public boolean isLow() {
        return isActive() && noteCount < minThreshold;
    }

    /**
     * Get total rupees value in this cassette.
     */
    public long getAvailableValue() {
        return (long) noteCount * denomination;
    }

    /**
     * Dispense notes - reduces note count.
     * @throws IllegalStateException if insufficient notes
     */
    public void dispenseNotes(int count) {
        if (!hasNotes(count)) {
            throw new IllegalStateException(
                "Insufficient notes. Available: " + noteCount + ", Requested: " + count);
        }
        this.noteCount -= count;
        this.lastDispensedAt = LocalDateTime.now();
    }

    /**
     * Accept deposited notes - increases note count.
     * @throws IllegalStateException if capacity exceeded
     */
    public void acceptNotes(int count) {
        if (noteCount + count > maxCapacity) {
            throw new IllegalStateException(
                "Capacity exceeded. Current: " + noteCount + ", Adding: " + count + 
                ", Max: " + maxCapacity);
        }
        this.noteCount += count;
    }

    /**
     * Replenish cassette (engineer action).
     */
    public void replenish(int count) {
        acceptNotes(count);
        this.lastReplenishedAt = LocalDateTime.now();
    }

    @Override
    public String toString() {
        return "AtmCassette{" +
                "id=" + id +
                ", denomination=" + denomination +
                ", noteCount=" + noteCount +
                ", isLow=" + isLow() +
                '}';
    }
}
```

**Checklist**:
- [ ] Class created in `domain/model/`
- [ ] All fields mapped correctly to DB columns
- [ ] `hasNotes()` validates availability
- [ ] `isLow()` checks threshold
- [ ] `dispenseNotes()` throws exception if insufficient
- [ ] `acceptNotes()` throws exception if exceeds capacity
- [ ] Unit tested: all business logic methods

#### `CassetteTransaction.java`
**Path**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/domain/model/CassetteTransaction.java`

```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;

/**
 * Audit trail entry - every cash movement is logged here.
 */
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
    private Integer noteCount;           // Count involved in this transaction
    private Integer previousCount;       // Count before transaction
    private Integer newCount;            // Count after transaction
    private String referenceId;          // Gateway transaction_id for idempotency
    private String engineerId;           // Who performed replenish/adjustment
    private String reason;               // Why (e.g., "Low cash alert")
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

    // Getters (all read-only - immutable audit log)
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

    @Override
    public String toString() {
        return "CassetteTransaction{" +
                "transactionType=" + transactionType +
                ", denomination=" + denomination +
                ", noteCount=" + noteCount +
                ", previousCount=" + previousCount +
                ", newCount=" + newCount +
                ", createdAt=" + createdAt +
                '}';
    }
}
```

**Checklist**:
- [ ] Class created in `domain/model/`
- [ ] Enum `TransactionType` defined
- [ ] All fields match DB schema
- [ ] Immutable (no setters - audit trail)
- [ ] `referenceId` field allows idempotency
- [ ] Unit tested: object creation

#### `LowCashAlert.java`
**Path**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/domain/model/LowCashAlert.java`

```java
package com.finsync.bsync_atm.domain.model;

import java.time.LocalDateTime;

/**
 * Operational alert when cassette runs low on notes.
 */
public class LowCashAlert {
    
    public enum AlertStatus {
        ACTIVE,         // Alert triggered, waiting for action
        ACKNOWLEDGED,   // Engineer acknowledged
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

    // Getters
    public Long getId() { return id; }
    public String getAtmId() { return atmId; }
    public Long getCassetteId() { return cassetteId; }
    public Integer getDenomination() { return denomination; }
    public Integer getCurrentCount() { return currentCount; }
    public Integer getMinThreshold() { return minThreshold; }
    public AlertStatus getAlertStatus() { return alertStatus; }
    public String getAcknowledgedBy() { return acknowledgedBy; }
    public LocalDateTime getAcknowledgedAt() { return acknowledgedAt; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    // Setters
    public void setId(Long id) { this.id = id; }
    public void setAlertStatus(AlertStatus alertStatus) { this.alertStatus = alertStatus; }
    public void setAcknowledgedBy(String acknowledgedBy) { this.acknowledgedBy = acknowledgedBy; }
    public void setAcknowledgedAt(LocalDateTime acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }

    // Business Logic
    
    public void acknowledge(String engineerId) {
        this.acknowledgedBy = engineerId;
        this.acknowledgedAt = LocalDateTime.now();
        this.alertStatus = AlertStatus.ACKNOWLEDGED;
    }
    
    public void resolve() {
        this.resolvedAt = LocalDateTime.now();
        this.alertStatus = AlertStatus.RESOLVED;
    }

    @Override
    public String toString() {
        return "LowCashAlert{" +
                "atmId='" + atmId + '\'' +
                ", denomination=" + denomination +
                ", currentCount=" + currentCount +
                ", alertStatus=" + alertStatus +
                ", createdAt=" + createdAt +
                '}';
    }
}
```

**Checklist**:
- [ ] Class created in `domain/model/`
- [ ] Enum `AlertStatus` defined with all states
- [ ] `acknowledge()` and `resolve()` methods work
- [ ] Unit tested: status transitions

---

## Phase 2: Data Access Layer (JDBC) (Week 2)

### 2.1 Exception Class

**File**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/exception/InsufficientNotesException.java`

```java
package com.finsync.bsync_atm.logic.exception;

/**
 * Thrown when ATM cannot dispense exact amount due to insufficient note denominations.
 */
public class InsufficientNotesException extends RuntimeException {
    public InsufficientNotesException(String message) {
        super(message);
    }
    
    public InsufficientNotesException(String message, Throwable cause) {
        super(message, cause);
    }
}
```

**Checklist**:
- [ ] Exception class created
- [ ] Extends RuntimeException (unchecked)
- [ ] Constructor with message
- [ ] Can be thrown by CashInventoryManager

### 2.2 DAO Classes (Pure JDBC - No ORM)

**Base Files**: (See ATM_IMPLEMENTATION_STRATEGY_UPDATED.md for full implementations)

- [ ] `CashInventoryDao.java` - Find/save inventory
- [ ] `CassetteDao.java` - CRUD for cassettes
- [ ] `CassetteTransactionDao.java` - Log transactions
- [ ] `LowCashAlertDao.java` - Manage alerts

**Each DAO**:
- [ ] Uses `javax.sql.DataSource` for connections
- [ ] Manual SQL writing (no Hibernate)
- [ ] ResultSet → POJO mapping
- [ ] Proper exception handling & logging
- [ ] PreparedStatement for SQL injection safety
- [ ] Connection pooling via DataSource

**Testing**:
- [ ] Unit test: find by ID
- [ ] Unit test: save creates new record
- [ ] Unit test: update modifies existing
- [ ] Integration test: all DAOs work together

---

## Phase 3: Service Layer (Week 2)

### 3.1 CashInventoryManager Service

**File**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/service/CashInventoryManager.java`

Core methods to implement:

```java
public class CashInventoryManager {
    
    @Service
    public class CashInventoryManager {
    
    // Core methods
    public Map<Integer, Integer> calculateNoteBreakdown(String atmId, BigDecimal amount)
    public boolean canDispense(String atmId, BigDecimal amount)
    public void dispenseNotes(String atmId, Map<Integer, Integer> breakdown, String transactionId)
    public void acceptNotes(String atmId, Map<Integer, Integer> breakdown, String transactionId)
    public void replenishCassette(String atmId, Integer denomination, Integer count, String engineerId)
    
    // Query methods
    public AtmCashInventory getInventory(String atmId)
    public List<AtmCassette> getLowCassettes(String atmId)
    public List<CassetteTransaction> getTransactionHistory(String atmId, int limit)
    public List<LowCashAlert> getActiveAlerts(String atmId)
}
```

**Unit Tests**:
- [ ] Test: Calculate breakdown for ₹5000 with mixed cassettes
- [ ] Test: Calculate breakdown for amount NOT possible (throws exception)
- [ ] Test: Dispense updates cassette counts
- [ ] Test: Dispense creates audit log entry
- [ ] Test: Accept updates cassette counts
- [ ] Test: Replenish creates alert if low

**Integration Tests**:
- [ ] Full withdrawal flow: calculate → approve → dispense
- [ ] Full deposit flow: simulate notes → approve → accept
- [ ] Low cash scenario: dispense → alert created
- [ ] Engineer replenishment: acknowledge → replenish → resolve alert

---

## Phase 4: UI Integration (Week 3)

### 4.1 Update WithdrawComposer

**File to Modify**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/WithdrawComposer.java`

**Key Changes**:
1. Inject `CashInventoryManager`
2. Add denomination check before Backend call
3. Store breakdown in session for receipt

```java
@Wire private Button withdrawBtn;
@Wire private Label statusLabel;

@org.springframework.beans.factory.annotation.Autowired
private CashInventoryManager cashInventory;

@Listen("onClick = #withdrawBtn")
public void onWithdraw(Event event) {
    try {
        BigDecimal amount = parseAmount();
        String atmId = AtmMachineContext.getInstance().getBoundAtmId();
        
        // STEP 1: Check LOCAL denomination availability
        if (!cashInventory.canDispense(atmId, amount)) {
            statusLabel.setValue("❌ Cannot dispense exact amount. Please try a different amount.");
            return;
        }
        
        // Pre-calculate breakdown (used if Gateway approves)
        Map<Integer, Integer> noteBreakdown = cashInventory.calculateNoteBreakdown(atmId, amount);
        
        // STEP 2: Call Gateway for approval
        WithdrawResponse response = gatewayGrpcClient.withdraw(...);
        
        if (response.getStatus() == TransactionStatus.APPROVED) {
            // STEP 3: Gateway approved → execute local dispense
            try {
                cashInventory.dispenseNotes(atmId, noteBreakdown, response.getTransactionId());
                
                // Store for receipt
                Executions.getCurrent().getSession()
                    .setAttribute("dispensedNotes", noteBreakdown);
                
                Executions.sendRedirect("/pages/receipt.zul");
                
            } catch (Exception e) {
                // Critical: Gateway approved but local dispense failed
                log.error("CRITICAL: Gateway approved but local dispense failed!", e);
                statusLabel.setValue("⚠️ Transaction approved but dispense failed. Contact support.");
            }
        } else {
            statusLabel.setValue("❌ " + response.getStatus());
        }
        
    } catch (InsufficientNotesException e) {
        statusLabel.setValue("❌ " + e.getMessage());
    }
}
```

**Testing**:
- [ ] Withdraw with sufficient notes → approves and dispenses
- [ ] Withdraw with exact amount not possible → declines before Backend
- [ ] Withdraw that Gateway denies → shows error

### 4.2 Update ReceiptComposer

**File to Modify**: `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/ReceiptComposer.java`

**Key Changes**:
1. Retrieve `dispensedNotes` from session
2. Display note breakdown on receipt

```java
@Override
public void doAfterCompose(Component comp) throws Exception {
    super.doAfterCompose(comp);
    
    @SuppressWarnings("unchecked")
    Map<Integer, Integer> dispensedNotes = (Map<Integer, Integer>) 
        Executions.getCurrent().getSession().getAttribute("dispensedNotes");
    
    if (dispensedNotes != null && !dispensedNotes.isEmpty()) {
        StringBuilder breakdown = new StringBuilder("Notes Dispensed:\n");
        long total = 0;
        
        for (Map.Entry<Integer, Integer> entry : dispensedNotes.entrySet()) {
            long lineTotal = (long) entry.getKey() * entry.getValue();
            breakdown.append(String.format("  ₹%,d × %d = ₹%,d\n", 
                entry.getKey(), entry.getValue(), lineTotal));
            total += lineTotal;
        }
        
        breakdown.append(String.format("Total: ₹%,d", total));
        noteBreakdownLabel.setValue(breakdown.toString());
    }
}
```

**Testing**:
- [ ] Receipt shows note breakdown
- [ ] Total matches withdrawal amount

### 4.3 Create Engineer Dashboard

**New File**: `bsync-atm-frontend/src/main/webapp/secure/cash-dashboard.zul`

Tabs for:
1. **Cassette Status** - Grid showing all cassettes with counts & status
2. **Replenish Notes** - Form to add notes to cassettes
3. **Transaction History** - List of all cash movements

**New Composer**: `CashDashboardComposer.java`

Methods:
- `loadCassettes()` - Get all cassettes for display
- `onReplenish()` - Call service to add notes
- `loadTransactionHistory()` - Get recent transactions

**Testing**:
- [ ] Dashboard loads cassette data
- [ ] Replenish button updates note counts
- [ ] Transaction history shows all movements

---

## Phase 5: Integration & Testing (Week 4)

### 5.1 End-to-End Tests

**Test Suite**: `bsync-atm-frontend/src/test/java/com/finsync/bsync_atm/integration/`

```java
@SpringBootTest
public class WithdrawalIntegrationTest {
    
    @Test
    public void testWithdrawal_Approved_DispensingCorrectNotes() {
        // Setup: ATM with mixed cassettes
        // Action: User withdraws ₹5000
        // Assert: Correct notes calculated & dispense called
    }
    
    @Test
    public void testWithdrawal_InsufficientNotes_Declined() {
        // Setup: ATM has only ₹2000 notes
        // Action: User tries to withdraw ₹1500
        // Assert: Declined with message about note availability
    }
    
    @Test
    public void testDeposit_CorrectNotes_InventoryUpdated() {
        // Setup: User deposits ₹3000 (simulated as 1×₹2000 + 2×₹500)
        // Assert: Cassettes updated & transaction logged
    }
    
    @Test
    public void testLowCashAlert_Triggered_OnDispense() {
        // Setup: ₹2000 cassette has 60 notes (threshold=50)
        // Action: Dispense 20 notes
        // Assert: Alert created with ACTIVE status
    }
    
    @Test
    public void testReplenishment_Engineer_UpdatesInventory() {
        // Setup: Engineer adds 500 notes to ₹2000 cassette
        // Assert: Count updated & transaction logged with engineerId
    }
}
```

**Testing Checklist**:
- [ ] All withdrawal scenarios covered
- [ ] All deposit scenarios covered
- [ ] Low-cash alert triggering tested
- [ ] Engineer replenishment flows tested
- [ ] Boundary conditions tested (exact amounts, max capacity, etc.)

### 5.2 Performance Testing

- [ ] Calculate breakdown for ₹50000 (large amount) - should complete in < 10ms
- [ ] Load 1000 transactions history - should load in < 100ms
- [ ] Database query indexes verified - EXPLAIN ANALYZE for slow queries

### 5.3 Documentation

- [ ] README updated with database setup instructions
- [ ] API documentation for CashInventoryManager
- [ ] DAO documentation with example queries
- [ ] Deployment guide (H2 vs MySQL)

---

## File Structure Summary

```
bsync-atm-frontend/
├── src/main/
│   ├── java/com/finsync/bsync_atm/
│   │   ├── domain/
│   │   │   ├── model/
│   │   │   │   ├── AtmCashInventory.java (NEW)
│   │   │   │   ├── AtmCassette.java (NEW)
│   │   │   │   ├── CassetteTransaction.java (NEW)
│   │   │   │   └── LowCashAlert.java (NEW)
│   │   │   └── dao/
│   │   │       ├── CashInventoryDao.java (NEW)
│   │   │       ├── CassetteDao.java (NEW)
│   │   │       ├── CassetteTransactionDao.java (NEW)
│   │   │       └── LowCashAlertDao.java (NEW)
│   │   ├── logic/
│   │   │   ├── exception/
│   │   │   │   └── InsufficientNotesException.java (NEW)
│   │   │   └── service/
│   │   │       └── CashInventoryManager.java (NEW)
│   │   └── ui/pages/
│   │       ├── WithdrawComposer.java (MODIFY)
│   │       ├── ReceiptComposer.java (MODIFY)
│   │       └── CashDashboardComposer.java (NEW)
│   ├── resources/
│   │   ├── application.yml (ADD datasource config)
│   │   └── db/migration/
│   │       └── V1__atm_cash_inventory_schema.sql (NEW)
│   └── webapp/
│       └── secure/
│           └── cash-dashboard.zul (NEW)
└── src/test/
    └── java/.../integration/
        └── WithdrawalIntegrationTest.java (NEW)
```

---

## Week-by-Week Breakdown

### Week 1
- **Monday**: Database schema review & migration file creation
- **Tuesday**: Domain model classes implemented & tested
- **Wednesday**: DAO classes implemented with JDBC
- **Thursday**: Integration tests for DAOs
- **Friday**: Code review & fixes

### Week 2
- **Monday**: Service layer CashInventoryManager implemented
- **Tuesday**: Service layer unit tests
- **Wednesday**: WithdrawComposer integration
- **Thursday**: ReceiptComposer update
- **Friday**: End-to-end withdrawal test

### Week 3
- **Monday**: Engineer Dashboard ZUL & Composer
- **Tuesday**: Replenishment UI implementation
- **Wednesday**: Transaction history display
- **Thursday**: Low-cash alert functionality
- **Friday**: Dashboard testing

### Week 4
- **Monday**: Integration testing
- **Tuesday**: Performance testing & optimization
- **Wednesday**: Documentation & deployment guide
- **Thursday**: Staging deployment
- **Friday**: Production readiness review

---

## Success Criteria Checklist

- [ ] All database tables created and indexed
- [ ] All domain models implemented and tested
- [ ] All DAOs working with pure JDBC
- [ ] CashInventoryManager fully functional
- [ ] Withdrawal flow includes denomination check
- [ ] Receipt shows note breakdown
- [ ] Engineer Dashboard operational
- [ ] Replenishment working
- [ ] Low-cash alerts triggered
- [ ] Transaction history logged
- [ ] End-to-end tests passing
- [ ] Performance tests passing
- [ ] Documentation complete
- [ ] Zero breaking changes to existing APIs
- [ ] Ready for production deployment

---

**Document Version**: 1.0  
**Last Updated**: January 3, 2026  
**Status**: Ready for Developer Implementation
