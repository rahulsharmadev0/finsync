# ATM Binding Implementation Plan

## Frontend Migration Guide for Distributed ATM Binding

> **Goal**: Implement a race-condition-free ATM binding mechanism enforcing a strict 1:1 relationship between Physical Terminal (Machine) and Logical ATM Entity.

---

## Table of Contents

1. [Current State Analysis](#1-current-state-analysis)
2. [Architecture Overview](#2-architecture-overview)
3. [Implementation Phases](#3-implementation-phases)
   - [Phase 1: Gateway Database Schema](#phase-1-gateway-database-schema)
   - [Phase 2: Proto Definition Updates](#phase-2-proto-definition-updates)
   - [Phase 3: Gateway Backend Implementation](#phase-3-gateway-backend-implementation)
   - [Phase 4: Frontend Implementation](#phase-4-frontend-implementation)
   - [Phase 5: Stale Binding Cleanup](#phase-5-stale-binding-cleanup)
4. [File Change Summary](#4-file-change-summary)
5. [Testing & Verification](#5-testing--verification)
6. [Rollback Plan](#6-rollback-plan)

---

## 1. Current State Analysis

### 1.1 Current Frontend Architecture

```
bsync-atm-frontend/
├── src/main/java/com/finsync/bsync_atm/
│   ├── logic/
│   │   ├── config/
│   │   │   └── AtmConfig.java              # Static config from atm.properties
│   │   ├── context/
│   │   │   ├── IAtmTerminalContext.java    # Interface for terminal binding
│   │   │   └── AtmTerminalContext.java     # Session-scoped binding state
│   │   └── service/
│   │       ├── IAtmSessionManager.java     # Session manager interface
│   │       ├── AtmSessionManager.java      # Facade delegating to contexts
│   │       └── GatewayGrpcClient.java      # gRPC client to Gateway
│   └── ui/pages/
│       ├── AtmSelectionComposer.java       # ATM selection UI controller
│       └── DashboardComposer.java          # Dashboard after binding
├── src/main/resources/
│   └── atm.properties                      # Configuration file
└── src/main/webapp/
    └── secure/
        ├── atm-selection.zul               # ATM selection page
        └── dashboard.zul                   # Engineer dashboard
```

### 1.2 Current Binding Flow (PROBLEMATIC)

```
┌─────────────────────────────────────────────────────────────────────────┐
│                        CURRENT FLOW (Frontend-Only)                      │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                          │
│  Terminal A                                       Terminal B             │
│  ┌──────────────────┐                            ┌──────────────────┐   │
│  │ AtmSelection     │                            │ AtmSelection     │   │
│  │ Composer         │                            │ Composer         │   │
│  └────────┬─────────┘                            └────────┬─────────┘   │
│           │                                               │              │
│           │ onBind() - Select ATM-001                     │ onBind()    │
│           ▼                                               ▼              │
│  ┌──────────────────┐                            ┌──────────────────┐   │
│  │ AtmTerminal      │                            │ AtmTerminal      │   │
│  │ Context          │                            │ Context          │   │
│  │ (Session Scoped) │                            │ (Session Scoped) │   │
│  │                  │                            │                  │   │
│  │ boundAtmId:      │                            │ boundAtmId:      │   │
│  │   "ATM-001" ✓    │   ❌ RACE CONDITION ❌     │   "ATM-001" ✓    │   │
│  └──────────────────┘                            └──────────────────┘   │
│                                                                          │
│  ⚠️ PROBLEM: Both terminals think they own ATM-001                      │
│  ⚠️ NO server-side validation or distributed lock                       │
│                                                                          │
└─────────────────────────────────────────────────────────────────────────┘
```

### 1.3 Current Code Analysis

#### AtmSelectionComposer.java (Lines 218-248)
```java
@Listen("onClick = #confirmBtn")
public void onBind() {
    // ...
    ATMInfo atm = selected.getValue();
    
    // ❌ PROBLEM: Only sets local session state
    // ❌ NO server-side validation
    // ❌ NO distributed lock
    atmSessionManager.bindATM(
            atm.getAtmId(),
            atm.getIfscCode(),
            atm.getLocationCity() + ", " + atm.getLocationState(),
            atm.getType().name());
    
    // Redirect immediately without server confirmation
    Executions.sendRedirect("/secure/dashboard.zul");
}
```

#### AtmTerminalContext.java
```java
// Session-scoped bean - isolated per HTTP session
// No cross-session validation
public void bindATM(String atmId, String ifscCode, String location, Object metadata) {
    this.boundAtmId = atmId;
    this.isAtmBound = true;  // ❌ Only local state
}
```

#### GatewayGrpcClient.java
```java
// ❌ NO bindATM() method exists
// Only has listAvailableATMs() and getATMStatus()
```

### 1.4 Key Issues Identified

| Issue | Impact | Solution |
|-------|--------|----------|
| No server-side binding validation | Multiple terminals can claim same ATM | Database-level distributed lock |
| No `machine_id` concept | Cannot identify physical terminals | Add machine identifier |
| No heartbeat mechanism | Crashed terminals leave stale bindings | Scheduled cleanup task |
| No unbind on shutdown | Resources not released | Graceful unbind + stale cleanup |

---

## 2. Architecture Overview

### 2.1 Target Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        TARGET FLOW (Server-Validated)                        │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  Terminal A (machine_id: TERM-A)              Gateway Server                 │
│  ┌──────────────────────────┐                ┌──────────────────────────┐   │
│  │ AtmSelectionComposer     │                │ AtmManagementService     │   │
│  │                          │   BindATM()    │                          │   │
│  │ 1. User selects ATM-001  │───────────────▶│ 2. Try INSERT into       │   │
│  │                          │                │    atm_binding table     │   │
│  │                          │                │                          │   │
│  │ 4. On SUCCESS:           │◀───────────────│ 3. Return result:        │   │
│  │    Update local context  │   Response     │    - BOUND_SUCCESSFULLY  │   │
│  │    Redirect to dashboard │                │    - ATM_BOUND_TO_ANOTHER│   │
│  └──────────────────────────┘                └──────────────┬───────────┘   │
│                                                             │                │
│                                               ┌─────────────▼───────────┐   │
│  Terminal B (machine_id: TERM-B)              │ MySQL: atm_binding      │   │
│  ┌──────────────────────────┐                │                          │   │
│  │ AtmSelectionComposer     │                │ ┌──────────────────────┐ │   │
│  │                          │   BindATM()    │ │ atm_id   │ machine_id│ │   │
│  │ 1. User selects ATM-001  │───────────────▶│ ├──────────┼───────────┤ │   │
│  │                          │                │ │ ATM-001  │ TERM-A    │ │   │
│  │ 3. Show error message:   │◀───────────────│ └──────────┴───────────┘ │   │
│  │    "ATM already in use"  │   CONFLICT     │                          │   │
│  └──────────────────────────┘                │ PK(atm_id) → One binding │   │
│                                              │ UNIQUE(machine_id) →     │   │
│                                              │   One ATM per terminal   │   │
│                                              └──────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 2.2 Database Constraints

| Constraint | Purpose | Error Scenario |
|------------|---------|----------------|
| `PRIMARY KEY (atm_id)` | One ATM → One binding | Terminal B tries to bind ATM already bound to A |
| `UNIQUE (machine_id)` | One Terminal → One binding | Terminal A (bound to ATM-001) tries to bind ATM-002 |

---

## 3. Implementation Phases

### Phase 1: Gateway Database Schema

**File:** `gateway/src/main/resources/schema.sql`

Add the following table after the `atm` table definition:

```sql
-- ============================================================================
-- ATM BINDING TABLE - Distributed Terminal Lock
-- ============================================================================
-- Enforces 1:1 relationship between Physical Terminal (machine_id) and 
-- Logical ATM Entity (atm_id). Uses database-level constraints for 
-- race-condition-free binding.

CREATE TABLE IF NOT EXISTS atm_binding (
    atm_id            VARCHAR(50) PRIMARY KEY,      -- PK: One ATM → One Binding
    machine_id        VARCHAR(50) UNIQUE NOT NULL,  -- UNIQUE: One Machine → One Binding
    binding_status    ENUM('BOUND', 'UNBOUND') NOT NULL DEFAULT 'BOUND',
    bound_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_heartbeat_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    -- Foreign Key to ensure ATM exists
    CONSTRAINT fk_atm_binding_atm FOREIGN KEY (atm_id) 
        REFERENCES atm(atm_id) ON DELETE CASCADE,
    
    -- Indexes for queries
    INDEX idx_machine_id (machine_id),
    INDEX idx_binding_status (binding_status),
    INDEX idx_last_heartbeat (last_heartbeat_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 
  COMMENT='Distributed lock table for ATM terminal binding';
```

---

### Phase 2: Proto Definition Updates

**File:** `gateway/src/main/proto/atm_management_service.proto`  
**File:** `bsync-atm-frontend/src/main/proto/atm_management_service.proto`

Both files must be identical. Add the following:

```protobuf
// Add to existing service definition
service AtmManagementService {
  // ... existing RPCs ...
  
  // Bind a physical terminal to a logical ATM
  rpc BindATM (BindATMRequest) returns (BindATMResponse);
  
  // Unbind terminal from ATM (graceful shutdown)
  rpc UnbindATM (UnbindATMRequest) returns (UnbindATMResponse);
  
  // Heartbeat to maintain binding (prevents stale binding cleanup)
  rpc HeartbeatBinding (HeartbeatRequest) returns (HeartbeatResponse);
}

// ============================================================================
// BINDING MESSAGES
// ============================================================================

message BindATMRequest {
  string atm_id = 1;      // ATM to bind to
  string machine_id = 2;  // Physical terminal identifier (persistent UUID)
}

message BindATMResponse {
  bool success = 1;
  string message = 2;
  BindingStatus status = 3;
  ATMInfo atm_info = 4;   // Full ATM info on success
}

enum BindingStatus {
  BINDING_STATUS_UNSPECIFIED = 0;
  BOUND_SUCCESSFULLY = 1;           // New binding created
  ALREADY_BOUND_SAME_MACHINE = 2;   // Idempotent re-bind (same terminal)
  ATM_BOUND_TO_ANOTHER = 3;         // ATM in use by different terminal
  MACHINE_BOUND_TO_ANOTHER = 4;     // This terminal already bound to another ATM
  ATM_NOT_FOUND = 5;
  ATM_OFFLINE = 6;
}

message UnbindATMRequest {
  string atm_id = 1;
  string machine_id = 2;
}

message UnbindATMResponse {
  bool success = 1;
  string message = 2;
}

message HeartbeatRequest {
  string atm_id = 1;
  string machine_id = 2;
}

message HeartbeatResponse {
  bool valid = 1;         // true if binding still valid
  string message = 2;
}
```

---

### Phase 3: Gateway Backend Implementation

#### 3.1 Entity Class

**File:** `gateway/src/main/java/com/finsync/bankingsystem/gateway/domain/entity/AtmBinding.java`

```java
package com.finsync.bankingsystem.gateway.domain.entity;

import lombok.*;
import org.springframework.data.annotation.*;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("atm_binding")
public class AtmBinding implements Persistable<String> {
    
    @Id
    @Column("atm_id")
    private String atmId;
    
    @Column("machine_id")
    private String machineId;
    
    @Column("binding_status")
    @Builder.Default
    private BindingStatus bindingStatus = BindingStatus.BOUND;
    
    @Column("bound_at")
    private LocalDateTime boundAt;
    
    @Column("last_heartbeat_at")
    private LocalDateTime lastHeartbeatAt;
    
    @CreatedDate
    @Column("created_at")
    private LocalDateTime createdAt;
    
    @LastModifiedDate
    @Column("updated_at")
    private LocalDateTime updatedAt;
    
    @Builder.Default
    @Transient
    private boolean isNew = true;
    
    public enum BindingStatus {
        BOUND, UNBOUND
    }
    
    @Override
    public String getId() { return atmId; }
    
    @Override
    public boolean isNew() { return isNew || createdAt == null; }
    
    public void markPersisted() { this.isNew = false; }
}
```

#### 3.2 Repository Interface

**File:** `gateway/src/main/java/com/finsync/bankingsystem/gateway/domain/repository/AtmBindingRepository.java`

```java
package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.entity.AtmBinding;
import org.springframework.data.jdbc.repository.query.*;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.*;

@Repository
public interface AtmBindingRepository extends ListCrudRepository<AtmBinding, String> {
    
    Optional<AtmBinding> findByMachineId(String machineId);
    
    Optional<AtmBinding> findByAtmIdAndBindingStatus(String atmId, AtmBinding.BindingStatus status);
    
    @Query("SELECT * FROM atm_binding WHERE binding_status = 'BOUND' " +
           "AND last_heartbeat_at < :threshold")
    List<AtmBinding> findStaleBindings(LocalDateTime threshold);
    
    @Modifying
    @Query("DELETE FROM atm_binding WHERE atm_id = :atmId AND machine_id = :machineId")
    int deleteByAtmIdAndMachineId(String atmId, String machineId);
}
```

#### 3.3 Service Class

**File:** `gateway/src/main/java/com/finsync/bankingsystem/gateway/atm/service/AtmBindingService.java`

```java
package com.finsync.bankingsystem.gateway.atm.service;

import com.finsync.bankingsystem.gateway.domain.entity.*;
import com.finsync.bankingsystem.gateway.domain.repository.*;
import com.finsync.bankingsystem.gateway.grpc.atm.BindingStatus;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AtmBindingService {
    
    private final AtmBindingRepository bindingRepository;
    private final AtmRepository atmRepository;
    
    /**
     * Try-Insert-Verify pattern for race-condition-free binding.
     */
    @Transactional
    public BindATMResult bindAtm(String atmId, String machineId) {
        log.info("Bind request: atmId={}, machineId={}", atmId, machineId);
        
        // Step 1: Validate ATM exists and is ONLINE
        Atm atm = atmRepository.findById(atmId)
            .orElseThrow(() -> new AtmBindingException(BindingStatus.ATM_NOT_FOUND, 
                "ATM not found: " + atmId));
        
        if (atm.getAtmStatus() != Atm.AtmStatus.ONLINE) {
            throw new AtmBindingException(BindingStatus.ATM_OFFLINE, 
                "ATM is not online: " + atm.getAtmStatus());
        }
        
        // Step 2: Check if this MACHINE already has a different binding
        Optional<AtmBinding> existingMachineBinding = bindingRepository.findByMachineId(machineId);
        if (existingMachineBinding.isPresent() && 
            !existingMachineBinding.get().getAtmId().equals(atmId)) {
            log.warn("Machine {} already bound to ATM {}", 
                machineId, existingMachineBinding.get().getAtmId());
            throw new AtmBindingException(BindingStatus.MACHINE_BOUND_TO_ANOTHER,
                "This terminal is already bound to ATM: " + existingMachineBinding.get().getAtmId());
        }
        
        // Step 3: Try Insert
        try {
            LocalDateTime now = LocalDateTime.now();
            AtmBinding binding = AtmBinding.builder()
                .atmId(atmId)
                .machineId(machineId)
                .bindingStatus(AtmBinding.BindingStatus.BOUND)
                .boundAt(now)
                .lastHeartbeatAt(now)
                .isNew(true)
                .build();
            
            bindingRepository.save(binding);
            log.info("Binding created: atmId={}, machineId={}", atmId, machineId);
            
            return new BindATMResult(BindingStatus.BOUND_SUCCESSFULLY, atm, binding);
            
        } catch (DataIntegrityViolationException e) {
            // Step 4: Verify - Handle concurrent conflict
            return handleBindingConflict(atmId, machineId, atm);
        }
    }
    
    private BindATMResult handleBindingConflict(String atmId, String machineId, Atm atm) {
        log.warn("Binding conflict, verifying: atmId={}, machineId={}", atmId, machineId);
        
        Optional<AtmBinding> existingBinding = bindingRepository.findById(atmId);
        
        if (existingBinding.isPresent()) {
            AtmBinding binding = existingBinding.get();
            
            if (binding.getMachineId().equals(machineId)) {
                // IDEMPOTENT: Same machine re-binding
                log.info("Idempotent re-bind: atmId={}, machineId={}", atmId, machineId);
                binding.setLastHeartbeatAt(LocalDateTime.now());
                binding.setIsNew(false);
                bindingRepository.save(binding);
                return new BindATMResult(BindingStatus.ALREADY_BOUND_SAME_MACHINE, atm, binding);
            } else {
                // CONFLICT: Different machine
                log.warn("ATM {} already bound to: {}", atmId, binding.getMachineId());
                throw new AtmBindingException(BindingStatus.ATM_BOUND_TO_ANOTHER,
                    "ATM is already active on another terminal");
            }
        }
        
        throw new AtmBindingException(BindingStatus.BINDING_STATUS_UNSPECIFIED,
            "Unexpected binding error");
    }
    
    @Transactional
    public boolean unbindAtm(String atmId, String machineId) {
        log.info("Unbind request: atmId={}, machineId={}", atmId, machineId);
        int deleted = bindingRepository.deleteByAtmIdAndMachineId(atmId, machineId);
        log.info("Unbind result: deleted={}", deleted);
        return deleted > 0;
    }
    
    @Transactional
    public boolean heartbeat(String atmId, String machineId) {
        Optional<AtmBinding> binding = bindingRepository.findById(atmId);
        if (binding.isPresent() && binding.get().getMachineId().equals(machineId)) {
            binding.get().setLastHeartbeatAt(LocalDateTime.now());
            binding.get().setIsNew(false);
            bindingRepository.save(binding.get());
            return true;
        }
        return false;
    }
    
    // Result wrapper
    @Data
    @AllArgsConstructor
    public static class BindATMResult {
        private BindingStatus status;
        private Atm atm;
        private AtmBinding binding;
    }
}
```

#### 3.4 Exception Class

**File:** `gateway/src/main/java/com/finsync/bankingsystem/gateway/atm/service/AtmBindingException.java`

```java
package com.finsync.bankingsystem.gateway.atm.service;

import com.finsync.bankingsystem.gateway.grpc.atm.BindingStatus;
import lombok.Getter;

@Getter
public class AtmBindingException extends RuntimeException {
    private final BindingStatus status;
    
    public AtmBindingException(BindingStatus status, String message) {
        super(message);
        this.status = status;
    }
}
```

#### 3.5 gRPC Service Update

**File:** `gateway/src/main/java/com/finsync/bankingsystem/gateway/atm/grpc/AtmManagementServiceImpl.java`

Add the following methods to the existing class:

```java
// Add to class fields
private final AtmBindingService atmBindingService;

// Add constructor injection (if not using @RequiredArgsConstructor)
// Or ensure AtmBindingService is injected

@Override
public void bindATM(BindATMRequest request, StreamObserver<BindATMResponse> responseObserver) {
    try {
        log.info("gRPC BindATM: atmId={}, machineId={}", 
            request.getAtmId(), request.getMachineId());
        
        AtmBindingService.BindATMResult result = atmBindingService.bindAtm(
            request.getAtmId(), 
            request.getMachineId()
        );
        
        BindATMResponse response = BindATMResponse.newBuilder()
            .setSuccess(true)
            .setStatus(result.getStatus())
            .setAtmInfo(mapToAtmInfo(result.getAtm()))
            .setMessage(result.getStatus().name())
            .build();
        
        responseObserver.onNext(response);
        responseObserver.onCompleted();
        
    } catch (AtmBindingException e) {
        log.warn("BindATM failed: status={}, message={}", e.getStatus(), e.getMessage());
        
        BindATMResponse response = BindATMResponse.newBuilder()
            .setSuccess(false)
            .setStatus(e.getStatus())
            .setMessage(e.getMessage())
            .build();
        
        responseObserver.onNext(response);
        responseObserver.onCompleted();
        
    } catch (Exception e) {
        log.error("BindATM error", e);
        responseObserver.onError(Status.INTERNAL
            .withDescription("Binding failed: " + e.getMessage())
            .asRuntimeException());
    }
}

@Override
public void unbindATM(UnbindATMRequest request, StreamObserver<UnbindATMResponse> responseObserver) {
    try {
        boolean success = atmBindingService.unbindAtm(
            request.getAtmId(), 
            request.getMachineId()
        );
        
        UnbindATMResponse response = UnbindATMResponse.newBuilder()
            .setSuccess(success)
            .setMessage(success ? "Unbound successfully" : "No binding found")
            .build();
        
        responseObserver.onNext(response);
        responseObserver.onCompleted();
        
    } catch (Exception e) {
        log.error("UnbindATM error", e);
        responseObserver.onError(Status.INTERNAL
            .withDescription("Unbind failed: " + e.getMessage())
            .asRuntimeException());
    }
}

@Override
public void heartbeatBinding(HeartbeatRequest request, StreamObserver<HeartbeatResponse> responseObserver) {
    boolean valid = atmBindingService.heartbeat(
        request.getAtmId(), 
        request.getMachineId()
    );
    
    HeartbeatResponse response = HeartbeatResponse.newBuilder()
        .setValid(valid)
        .setMessage(valid ? "Heartbeat acknowledged" : "Binding not found or invalid")
        .build();
    
    responseObserver.onNext(response);
    responseObserver.onCompleted();
}
```

---

### Phase 4: Frontend Implementation

#### 4.1 Configuration Update - Add Machine ID

**File:** `bsync-atm-frontend/src/main/resources/atm.properties`

```properties
# ATM Configuration Properties
bank.fullname=HDFC
bank.shortname=HDFC

# Machine Identity (MUST BE UNIQUE per physical terminal)
# Generate once and persist: UUID.randomUUID().toString()
machine.id=TERM-HDFC-001

# Database Configuration
atm.db.url=jdbc:mysql://localhost:3306/atm_local_db?serverTimezone=UTC
atm.db.username=root
atm.db.password=password

# Gateway Connection
gateway.host=localhost
gateway.port=9090

# gRPC Connection (if different)
grpc.host=localhost
grpc.port=9091

# HSM Configuration
hsm.master-key=z836uH4oWqVKCPbWF/fYBJf3S6XPgnm0KZyrng+ejmk=
hsm.master-transaction-demo-key=p6XkW3xBVGuZ+Hz7fhawGjf2IoEvBYQwh4FuRi7iUOc=

# Heartbeat interval (milliseconds) - 60 seconds
heartbeat.interval.ms=60000
```

#### 4.2 AtmConfig.java Update

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/config/AtmConfig.java`

Add the following method:

```java
// Add to existing class

private static final String DEFAULT_MACHINE_ID = "TERM-DEFAULT-" + java.util.UUID.randomUUID().toString().substring(0, 8);

/**
 * Get the unique machine identifier for this terminal.
 * This MUST be unique per physical ATM terminal.
 */
public String getMachineId() {
    return properties.getProperty("machine.id", DEFAULT_MACHINE_ID);
}

/**
 * Get heartbeat interval in milliseconds.
 */
public long getHeartbeatIntervalMs() {
    return Long.parseLong(properties.getProperty("heartbeat.interval.ms", "60000"));
}
```

#### 4.3 GatewayGrpcClient.java Update

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/service/GatewayGrpcClient.java`

Add the following methods:

```java
// ============================================================================
// ATM Binding Operations
// ============================================================================

/**
 * Bind this terminal to an ATM.
 * Uses distributed lock via Gateway server.
 * 
 * @param atmId    The ATM to bind to
 * @param machineId This terminal's unique identifier
 * @return BindATMResponse with success/failure and status
 * @throws NetworkException if connection fails
 */
public BindATMResponse bindATM(String atmId, String machineId) throws NetworkException {
    try {
        BindATMRequest request = BindATMRequest.newBuilder()
            .setAtmId(atmId)
            .setMachineId(machineId)
            .build();
        return atmManagementStub.bindATM(request);
    } catch (StatusRuntimeException e) {
        throw new NetworkException("Failed to bind ATM: " +
            (e.getStatus().getDescription() != null ? e.getStatus().getDescription() : "Unknown error"));
    }
}

/**
 * Unbind this terminal from an ATM.
 * Should be called on graceful shutdown.
 * 
 * @param atmId    The currently bound ATM
 * @param machineId This terminal's unique identifier
 * @return UnbindATMResponse with success/failure
 * @throws NetworkException if connection fails
 */
public UnbindATMResponse unbindATM(String atmId, String machineId) throws NetworkException {
    try {
        UnbindATMRequest request = UnbindATMRequest.newBuilder()
            .setAtmId(atmId)
            .setMachineId(machineId)
            .build();
        return atmManagementStub.unbindATM(request);
    } catch (StatusRuntimeException e) {
        throw new NetworkException("Failed to unbind ATM: " +
            (e.getStatus().getDescription() != null ? e.getStatus().getDescription() : "Unknown error"));
    }
}

/**
 * Send heartbeat to maintain binding.
 * Should be called periodically from a background thread.
 * 
 * @param atmId    The currently bound ATM
 * @param machineId This terminal's unique identifier
 * @return HeartbeatResponse with validity status
 * @throws NetworkException if connection fails
 */
public HeartbeatResponse heartbeatBinding(String atmId, String machineId) throws NetworkException {
    try {
        HeartbeatRequest request = HeartbeatRequest.newBuilder()
            .setAtmId(atmId)
            .setMachineId(machineId)
            .build();
        return atmManagementStub.heartbeatBinding(request);
    } catch (StatusRuntimeException e) {
        throw new NetworkException("Heartbeat failed: " +
            (e.getStatus().getDescription() != null ? e.getStatus().getDescription() : "Unknown error"));
    }
}
```

#### 4.4 AtmSelectionComposer.java Update

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/AtmSelectionComposer.java`

Replace the `onBind()` method:

```java
@Listen("onClick = #confirmBtn")
public void onBind() {
    Listitem selected = atmListbox.getSelectedItem();
    if (selected == null) {
        Messagebox.show("Please select an ATM first", "Warning", 
            Messagebox.OK, Messagebox.EXCLAMATION);
        return;
    }

    ATMInfo atm = selected.getValue();
    if (atm == null) return;

    log.info("Attempting to bind to ATM: {}", atm.getAtmId());

    try {
        // Get machine ID from configuration
        String machineId = AtmConfig.INSTANCE.getMachineId();
        log.info("Machine ID: {}", machineId);
        
        // Call Gateway to create distributed binding
        BindATMResponse response = gatewayGrpcClient.bindATM(
            atm.getAtmId(), 
            machineId
        );
        
        log.info("Bind response: success={}, status={}", 
            response.getSuccess(), response.getStatus());
        
        if (!response.getSuccess()) {
            handleBindingError(response);
            return;
        }
        
        // SUCCESS: Update local context
        atmSessionManager.bindATM(
            atm.getAtmId(),
            atm.getIfscCode(),
            atm.getLocationCity() + ", " + atm.getLocationState(),
            response.getAtmInfo()  // Use ATMInfo from response
        );
        
        log.info("ATM bound successfully: {}", atm.getAtmId());
        
        Messagebox.show(
            "ATM " + atm.getAtmId() + " bound successfully!",
            "Success", 
            Messagebox.OK, 
            Messagebox.INFORMATION,
            event -> Executions.sendRedirect("/secure/dashboard.zul")
        );

    } catch (Exception e) {
        log.error("Failed to bind ATM", e);
        Messagebox.show(
            "Failed to bind ATM: " + e.getMessage(), 
            "Error", 
            Messagebox.OK, 
            Messagebox.ERROR
        );
    }
}

/**
 * Handle binding errors with user-friendly messages.
 */
private void handleBindingError(BindATMResponse response) {
    String message;
    String title = "Binding Failed";
    
    switch (response.getStatus()) {
        case ATM_BOUND_TO_ANOTHER:
            message = "This ATM is currently active on another terminal.\n" +
                      "Please select a different ATM or wait for the other terminal to release it.";
            break;
        case MACHINE_BOUND_TO_ANOTHER:
            message = "This terminal is already bound to a different ATM.\n" +
                      "Please unbind from the current ATM first.";
            break;
        case ATM_OFFLINE:
            message = "This ATM is currently offline or under maintenance.\n" +
                      "Please select an ONLINE ATM.";
            break;
        case ATM_NOT_FOUND:
            message = "ATM not found in the system.\n" +
                      "Please refresh the list and try again.";
            break;
        default:
            message = response.getMessage();
    }
    
    log.warn("Binding failed: status={}, message={}", response.getStatus(), message);
    Messagebox.show(message, title, Messagebox.OK, Messagebox.ERROR);
}
```

#### 4.5 AtmTerminalContext.java Update

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/context/AtmTerminalContext.java`

Add machine ID tracking:

```java
package com.finsync.bsync_atm.logic.context;

import com.finsync.bsync_atm.logic.config.AtmConfig;

/**
 * Holds the identity and configuration of the physical ATM terminal.
 * This context persists for the duration of the web session.
 */
public class AtmTerminalContext implements IAtmTerminalContext {

    private String boundAtmId;
    private String boundIfscCode;
    private String boundAtmLocation;
    private Object atmMetadata;
    private boolean isAtmBound;
    
    // NEW: Track machine ID for unbind operations
    private String machineId;

    /**
     * Bind this session to a specific ATM machine.
     * Now also stores machine ID for later unbind.
     */
    @Override
    public void bindATM(String atmId, String ifscCode, String location, Object metadata) {
        this.boundAtmId = atmId;
        this.boundIfscCode = ifscCode;
        this.boundAtmLocation = location;
        this.atmMetadata = metadata;
        this.machineId = AtmConfig.INSTANCE.getMachineId();
        this.isAtmBound = true;
    }

    @Override
    public String getBoundAtmId() {
        return boundAtmId;
    }

    @Override
    public String getBoundIfscCode() {
        return boundIfscCode;
    }

    @Override
    public String getBoundAtmLocation() {
        return boundAtmLocation;
    }

    @Override
    public Object getAtmMetadata() {
        return atmMetadata;
    }

    @Override
    public boolean isAtmBound() {
        return isAtmBound;
    }
    
    /**
     * Get the machine ID used for this binding.
     */
    public String getMachineId() {
        return machineId;
    }

    /**
     * Clear ATM binding (only used during Engineer unbinding/reset).
     */
    @Override
    public void clear() {
        boundAtmId = null;
        boundIfscCode = null;
        boundAtmLocation = null;
        atmMetadata = null;
        machineId = null;
        isAtmBound = false;
    }
}
```

#### 4.6 IAtmTerminalContext.java Update

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/context/IAtmTerminalContext.java`

Add machine ID method:

```java
package com.finsync.bsync_atm.logic.context;

/**
 * Interface for ATM Terminal Context.
 */
public interface IAtmTerminalContext {
    void bindATM(String atmId, String ifscCode, String location, Object metadata);
    String getBoundAtmId();
    String getBoundIfscCode();
    String getBoundAtmLocation();
    Object getAtmMetadata();
    boolean isAtmBound();
    String getMachineId();  // NEW
    void clear();
}
```

#### 4.7 IAtmSessionManager.java Update

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/service/IAtmSessionManager.java`

Add machine ID method:

```java
// Add to interface
String getMachineId();
```

#### 4.8 AtmSessionManager.java Update

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/service/AtmSessionManager.java`

Add machine ID delegation:

```java
// Add to ATM Binding Methods section
public String getMachineId() {
    return terminalContext.getMachineId();
}
```

#### 4.9 DashboardComposer.java - Add Unbind Functionality

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/DashboardComposer.java`

Add unbind functionality for graceful shutdown:

```java
// Add to class (wire the unbind button in ZUL)
@Wire
private Button unbindBtn;

/**
 * Unbind from current ATM and return to selection.
 */
@Listen("onClick = #unbindBtn")
public void onUnbind() {
    Messagebox.show(
        "Are you sure you want to unbind from this ATM?",
        "Confirm Unbind",
        Messagebox.YES | Messagebox.NO,
        Messagebox.QUESTION,
        event -> {
            if (Messagebox.ON_YES.equals(event.getName())) {
                performUnbind();
            }
        }
    );
}

private void performUnbind() {
    try {
        String atmId = atmSessionManager.getBoundAtmId();
        String machineId = atmSessionManager.getMachineId();
        
        log.info("Unbinding from ATM: {}", atmId);
        
        // Call Gateway to release binding
        UnbindATMResponse response = gatewayGrpcClient.unbindATM(atmId, machineId);
        
        if (response.getSuccess()) {
            // Clear local state
            atmSessionManager.clearAtmBinding();
            
            Messagebox.show(
                "ATM unbound successfully.",
                "Success",
                Messagebox.OK,
                Messagebox.INFORMATION,
                e -> Executions.sendRedirect("/secure/atm-selection.zul")
            );
        } else {
            Messagebox.show(
                "Failed to unbind: " + response.getMessage(),
                "Error",
                Messagebox.OK,
                Messagebox.ERROR
            );
        }
        
    } catch (Exception e) {
        log.error("Unbind failed", e);
        Messagebox.show(
            "Unbind failed: " + e.getMessage(),
            "Error",
            Messagebox.OK,
            Messagebox.ERROR
        );
    }
}
```

---

### Phase 5: Stale Binding Cleanup

#### 5.1 Scheduled Cleanup Task (Gateway)

**File:** `gateway/src/main/java/com/finsync/bankingsystem/gateway/atm/scheduler/AtmBindingCleanupScheduler.java`

```java
package com.finsync.bankingsystem.gateway.atm.scheduler;

import com.finsync.bankingsystem.gateway.domain.entity.AtmBinding;
import com.finsync.bankingsystem.gateway.domain.repository.AtmBindingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Scheduled task to clean up stale ATM bindings.
 * Runs every minute to detect terminals that crashed without unbinding.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AtmBindingCleanupScheduler {
    
    private final AtmBindingRepository bindingRepository;
    
    // Bindings without heartbeat for 5 minutes are considered stale
    private static final Duration STALE_THRESHOLD = Duration.ofMinutes(5);
    
    @Scheduled(fixedRate = 60000)  // Every 60 seconds
    public void cleanupStaleBindings() {
        LocalDateTime threshold = LocalDateTime.now().minus(STALE_THRESHOLD);
        
        List<AtmBinding> staleBindings = bindingRepository.findStaleBindings(threshold);
        
        if (staleBindings.isEmpty()) {
            return;  // Nothing to clean
        }
        
        for (AtmBinding binding : staleBindings) {
            log.warn("Cleaning stale binding: atmId={}, machineId={}, lastHeartbeat={}",
                binding.getAtmId(), 
                binding.getMachineId(), 
                binding.getLastHeartbeatAt());
            
            bindingRepository.delete(binding);
        }
        
        log.info("Cleaned up {} stale bindings", staleBindings.size());
    }
}
```

#### 5.2 Heartbeat Service (Frontend - Optional)

**File:** `bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/logic/service/HeartbeatService.java`

```java
package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bankingsystem.gateway.grpc.atm.HeartbeatResponse;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.*;

/**
 * Background service to send periodic heartbeats to Gateway.
 * Prevents stale binding cleanup while terminal is active.
 */
@Slf4j
public class HeartbeatService {
    
    private final GatewayGrpcClient grpcClient;
    private final IAtmSessionManager sessionManager;
    private final ScheduledExecutorService scheduler;
    private ScheduledFuture<?> heartbeatTask;
    
    public HeartbeatService(GatewayGrpcClient grpcClient, IAtmSessionManager sessionManager) {
        this.grpcClient = grpcClient;
        this.sessionManager = sessionManager;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "heartbeat-thread");
            t.setDaemon(true);
            return t;
        });
    }
    
    /**
     * Start sending heartbeats after successful binding.
     */
    public void startHeartbeat() {
        if (heartbeatTask != null) {
            heartbeatTask.cancel(false);
        }
        
        long intervalMs = AtmConfig.INSTANCE.getHeartbeatIntervalMs();
        
        heartbeatTask = scheduler.scheduleAtFixedRate(
            this::sendHeartbeat,
            intervalMs,
            intervalMs,
            TimeUnit.MILLISECONDS
        );
        
        log.info("Heartbeat started with interval: {}ms", intervalMs);
    }
    
    /**
     * Stop heartbeats (call on unbind or shutdown).
     */
    public void stopHeartbeat() {
        if (heartbeatTask != null) {
            heartbeatTask.cancel(false);
            heartbeatTask = null;
            log.info("Heartbeat stopped");
        }
    }
    
    private void sendHeartbeat() {
        try {
            if (!sessionManager.isAtmBound()) {
                log.debug("Not bound, skipping heartbeat");
                return;
            }
            
            String atmId = sessionManager.getBoundAtmId();
            String machineId = sessionManager.getMachineId();
            
            HeartbeatResponse response = grpcClient.heartbeatBinding(atmId, machineId);
            
            if (!response.getValid()) {
                log.warn("Heartbeat invalid - binding may have been cleaned up");
                // Could trigger re-bind or alert user
            } else {
                log.debug("Heartbeat acknowledged for ATM: {}", atmId);
            }
            
        } catch (Exception e) {
            log.error("Heartbeat failed", e);
        }
    }
    
    /**
     * Shutdown the scheduler (call on application shutdown).
     */
    public void shutdown() {
        stopHeartbeat();
        scheduler.shutdown();
    }
}
```

---

## 4. File Change Summary

### Gateway Project

| File | Action | Description |
|------|--------|-------------|
| `src/main/resources/schema.sql` | MODIFY | Add `atm_binding` table |
| `src/main/proto/atm_management_service.proto` | MODIFY | Add binding RPCs and messages |
| `src/main/java/.../entity/AtmBinding.java` | CREATE | New entity class |
| `src/main/java/.../repository/AtmBindingRepository.java` | CREATE | New repository interface |
| `src/main/java/.../service/AtmBindingService.java` | CREATE | Core binding logic |
| `src/main/java/.../service/AtmBindingException.java` | CREATE | Custom exception |
| `src/main/java/.../grpc/AtmManagementServiceImpl.java` | MODIFY | Add binding RPC handlers |
| `src/main/java/.../scheduler/AtmBindingCleanupScheduler.java` | CREATE | Stale cleanup task |

### Frontend Project

| File | Action | Description |
|------|--------|-------------|
| `src/main/proto/atm_management_service.proto` | MODIFY | Mirror gateway proto |
| `src/main/resources/atm.properties` | MODIFY | Add `machine.id` and heartbeat config |
| `src/main/java/.../config/AtmConfig.java` | MODIFY | Add `getMachineId()` method |
| `src/main/java/.../service/GatewayGrpcClient.java` | MODIFY | Add binding methods |
| `src/main/java/.../context/IAtmTerminalContext.java` | MODIFY | Add `getMachineId()` |
| `src/main/java/.../context/AtmTerminalContext.java` | MODIFY | Track machine ID |
| `src/main/java/.../service/IAtmSessionManager.java` | MODIFY | Add `getMachineId()` |
| `src/main/java/.../service/AtmSessionManager.java` | MODIFY | Delegate `getMachineId()` |
| `src/main/java/.../pages/AtmSelectionComposer.java` | MODIFY | Server-validated binding |
| `src/main/java/.../pages/DashboardComposer.java` | MODIFY | Add unbind functionality |
| `src/main/java/.../service/HeartbeatService.java` | CREATE | Background heartbeat (optional) |
| `src/main/webapp/secure/dashboard.zul` | MODIFY | Add unbind button |

---

## 5. Testing & Verification

### Test Scenarios

| # | Scenario | Steps | Expected Result |
|---|----------|-------|-----------------|
| 1 | **Happy Path** | Terminal A binds ATM-001 | `BOUND_SUCCESSFULLY`, DB row created |
| 2 | **Idempotency** | Terminal A binds ATM-001 again (page refresh) | `ALREADY_BOUND_SAME_MACHINE`, heartbeat updated |
| 3 | **ATM Conflict** | Terminal B tries to bind ATM-001 (bound to A) | `ATM_BOUND_TO_ANOTHER`, error message shown |
| 4 | **Machine Conflict** | Terminal A (bound to ATM-001) tries ATM-002 | `MACHINE_BOUND_TO_ANOTHER`, error message shown |
| 5 | **ATM Offline** | Bind to OFFLINE ATM | `ATM_OFFLINE`, error message shown |
| 6 | **Graceful Unbind** | Terminal A clicks Unbind button | Binding deleted, can rebind to different ATM |
| 7 | **Stale Recovery** | Terminal A crashes (no unbind) | After 5 min, Terminal B can bind ATM-001 |
| 8 | **Heartbeat** | Terminal sends heartbeat | `last_heartbeat_at` updated |

### Manual Test Checklist

```
[ ] Start Gateway server
[ ] Run database migration (create atm_binding table)
[ ] Compile proto files in both projects
[ ] Start Frontend application
[ ] Navigate to ATM Selection page
[ ] Select an ONLINE ATM and click Bind
[ ] Verify redirect to Dashboard
[ ] Check database for atm_binding record
[ ] Open second browser/incognito and try to bind same ATM
[ ] Verify error message "ATM already active on another terminal"
[ ] Click Unbind on first terminal
[ ] Verify second terminal can now bind
[ ] Stop first terminal without unbinding
[ ] Wait 5+ minutes
[ ] Verify second terminal can bind (stale cleanup)
```

---

## 6. Rollback Plan

If issues arise after deployment:

### Immediate Rollback

1. **Revert frontend code** to use local-only binding (remove gRPC call)
2. **Keep schema** - atm_binding table can remain
3. **Disable cleanup scheduler** via `@ConditionalOnProperty`

### Database Rollback

```sql
-- Only if needed
DROP TABLE IF EXISTS atm_binding;
```

### Feature Flag (Recommended)

Add to `atm.properties`:

```properties
# Set to false to disable server-side binding
binding.distributed.enabled=true
```

```java
// In AtmSelectionComposer
if (AtmConfig.INSTANCE.isDistributedBindingEnabled()) {
    // New flow with gRPC
} else {
    // Legacy local-only binding
}
```

---

## Appendix: Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           DISTRIBUTED ATM BINDING FLOW                           │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                  │
│  ┌─────────────────────────┐                    ┌─────────────────────────┐     │
│  │   TERMINAL A            │                    │      GATEWAY            │     │
│  │   (machine: TERM-A)     │                    │                         │     │
│  │                         │                    │                         │     │
│  │  ┌───────────────────┐  │    BindATM()      │  ┌─────────────────┐    │     │
│  │  │AtmSelectionComposer│──┼──────────────────▶│  │AtmManagement    │    │     │
│  │  │                   │  │    (ATM-001,      │  │ServiceImpl      │    │     │
│  │  │ 1. Select ATM-001 │  │     TERM-A)       │  └────────┬────────┘    │     │
│  │  │ 2. Click Bind     │  │                    │           │             │     │
│  │  └───────────────────┘  │                    │           ▼             │     │
│  │           │              │                    │  ┌─────────────────┐    │     │
│  │           │              │   SUCCESS          │  │AtmBindingService│    │     │
│  │           ▼              │◀──────────────────│  │                 │    │     │
│  │  ┌───────────────────┐  │   BOUND_SUCCESSFULLY│ │ Try INSERT...   │    │     │
│  │  │AtmTerminalContext │  │                    │  └────────┬────────┘    │     │
│  │  │ boundAtmId=ATM-001│  │                    │           │             │     │
│  │  │ machineId=TERM-A  │  │                    │           ▼             │     │
│  │  └───────────────────┘  │                    │  ┌─────────────────┐    │     │
│  └─────────────────────────┘                    │  │    MySQL        │    │     │
│                                                  │  │                 │    │     │
│  ┌─────────────────────────┐                    │  │ atm_binding     │    │     │
│  │   TERMINAL B            │                    │  │ ┌───────┬──────┐│    │     │
│  │   (machine: TERM-B)     │                    │  │ │atm_id │mach  ││    │     │
│  │                         │                    │  │ ├───────┼──────┤│    │     │
│  │  ┌───────────────────┐  │    BindATM()      │  │ │ATM-001│TERM-A││    │     │
│  │  │AtmSelectionComposer│──┼──────────────────▶│  │ └───────┴──────┘│    │     │
│  │  │                   │  │    (ATM-001,      │  │                 │    │     │
│  │  │ 1. Select ATM-001 │  │     TERM-B)       │  │  PK violation!  │    │     │
│  │  │ 2. Click Bind     │  │                    │  └─────────────────┘    │     │
│  │  └───────────────────┘  │                    │           │             │     │
│  │           │              │   FAILURE          │           │             │     │
│  │           ▼              │◀──────────────────│◀──────────┘             │     │
│  │  ┌───────────────────┐  │ ATM_BOUND_TO_ANOTHER                        │     │
│  │  │ Show Error:       │  │                    │                         │     │
│  │  │ "ATM is active on │  │                    │                         │     │
│  │  │  another terminal"│  │                    │                         │     │
│  │  └───────────────────┘  │                    │                         │     │
│  └─────────────────────────┘                    └─────────────────────────┘     │
│                                                                                  │
└─────────────────────────────────────────────────────────────────────────────────┘
```

---

**Document Version:** 1.0  
**Last Updated:** January 4, 2026  
**Author:** GitHub Copilot
