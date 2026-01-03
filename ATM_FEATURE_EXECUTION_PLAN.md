# ATM Feature Implementation - Execution Plan

## 📋 Architecture Principles

### ATM Server = Stateful Edge / ATM Brain

The **bsync-atm-frontend** is NOT just a UI layer - it's the **ATM's brain** that:
- Owns the ATM runtime lifecycle & state machine
- Manages local denomination/cassette inventory
- Orchestrates UI flows and calls to Banking Gateway
- Maintains local activity logs

```
┌─────────────────────────────────────────────────────────────────────┐
│                    RESPONSIBILITY BOUNDARY                          │
├─────────────────────────────────────────────────────────────────────┤
│                                                                      │
│  ┌────────────────────────────────────────────┐                     │
│  │         ATM SERVER (Frontend)              │                     │
│  │         ════════════════════               │                     │
│  │  ✅ ATM State Machine (local)              │                     │
│  │  ✅ Denomination/Note Management (local)   │                     │
│  │  ✅ Session Ownership (1 session=1 ATM)    │                     │
│  │  ✅ UI Rendering (ZK)                      │                     │
│  │  ✅ Orchestration (collect→validate→call)  │                     │
│  │  ✅ Local Activity Logging                 │                     │
│  │  ✅ Engineer Authentication                │                     │
│  └────────────────────────────────────────────┘                     │
│                          │                                          │
│                          │ gRPC                                     │
│                          ▼                                          │
│  ┌────────────────────────────────────────────┐                     │
│  │         BANKING GATEWAY (Backend)          │                     │
│  │         ═════════════════════════          │                     │
│  │  ✅ ATM Entity (master record)             │                     │
│  │  ✅ Card/PIN Validation                    │                     │
│  │  ✅ Debit/Credit Operations                │                     │
│  │  ✅ Transaction Success/Failure            │                     │
│  │  ✅ OTP Generation                         │                     │
│  │  ✅ Mini-statement Data                    │                     │
│  │  ✅ Financial Source of Truth              │                     │
│  └────────────────────────────────────────────┘                     │
│                                                                      │
└─────────────────────────────────────────────────────────────────────┘
```

### ATM Server MUST DO:
| Responsibility | Description |
|----------------|-------------|
| **ATM State Machine** | Manage states: NOT_READY → UNBOUND → OPERATIONAL → MAINTENANCE → OUT_OF_SERVICE |
| **Session Ownership** | Enforce 1 ZK Session = 1 ATM Machine |
| **UI Rendering** | Engineer dashboard + Public ATM screens |
| **Orchestration** | Collect input → Validate format → Call Gateway → Handle response |
| **Denomination Management** | Track notes locally, dispense correctly, decline if insufficient |
| **Local Logging** | Transaction logs, card login attempts, engineer actions |

### ATM Server MUST NOT DO:
| Anti-Pattern | Belongs To |
|--------------|------------|
| ❌ Create ATM entities | Backend |
| ❌ Decide ATM ownership | Backend |
| ❌ Perform debit/credit | Backend |
| ❌ Validate PIN correctness | Backend |
| ❌ Generate OTP | Backend |
| ❌ Generate mini-statement data | Backend |
| ❌ Decide transaction success | Backend |
| ❌ Act as financial source of truth | Backend |

---

## 📋 Current System State

### Frontend (bsync-atm-frontend)
- **Framework**: ZK 10.0.0 with Spring Security 3.1.2
- **Session Enforcement**: ✅ `SingleDesktopSessionListener` (1 session = 1 ATM)
- **Security Config**: ✅ `/secure/**` → `ROLE_ENGINEER`, `/**` → Anonymous
- **Engineer Auth**: ✅ `AtmUserDetailsService` with hardcoded users
- **Card Session**: ✅ `AtmSessionManager` for customer card sessions
- **gRPC Client**: ✅ `GatewayGrpcClient` for gateway communication
- **ATM State Machine**: ❌ **MISSING** - needs implementation
- **Denomination Management**: ❌ **MISSING** - needs implementation
- **Local Activity Logs**: ❌ **MISSING** - needs implementation

### Backend (gateway)
- **ATM Entity**: ✅ Full model with status, capabilities, metadata
- **Transaction Services**: ✅ Withdraw, Deposit, Transfer, Balance, etc.
- **External Audit**: ✅ `ExternalAuditEvent` for transaction logging

---

## 🎯 Gap Analysis

| Requirement | Current State | Gap |
|-------------|---------------|-----|
| ATM State Machine (NOT_READY/UNBOUND/OPERATIONAL...) | ❌ Missing | **CRITICAL** |
| ATM Binding Flow | ❌ Missing | **CRITICAL** |
| Local Denomination/Cassette Tracking | ❌ Missing | **CRITICAL** |
| Engineer Dashboard | ❌ Placeholder only | **MAJOR** |
| Engineer Note Replenishment UI | ❌ Missing | **MAJOR** |
| Local Activity Logging | ❌ Missing | **MAJOR** |
| ATM Status Gate for Public Screens | ❌ Missing | **MAJOR** |
| Session Ownership | ✅ Implemented | - |
| Engineer Auth | ✅ Implemented | - |

---

## 🚀 Feature-Driven Execution Plan

### Phase 1: ATM State Machine & Local State (Frontend-Only)

#### Feature 1.1: ATM State Machine Implementation
**Scope**: Implement ATM finite state machine in frontend

**Impacted Components**:
- 📁 `bsync-atm-frontend/src/main/java/.../logic/state/AtmState.java` (new enum)
- 📁 `bsync-atm-frontend/src/main/java/.../logic/state/AtmStateMachine.java` (new)
- 📁 `bsync-atm-frontend/src/main/java/.../logic/state/AtmMachineContext.java` (new)

**State Machine Definition**:
```
┌─────────────────────────────────────────────────────────────────┐
│                    ATM STATE MACHINE                            │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│    ┌───────────┐     boot      ┌───────────┐                    │
│    │ NOT_READY │ ────────────► │  UNBOUND  │                    │
│    └───────────┘               └─────┬─────┘                    │
│          ▲                           │                          │
│          │ shutdown                  │ bind ATM                 │
│          │                           ▼                          │
│    ┌─────┴─────┐               ┌───────────────┐                │
│    │           │ ◄──────────── │  OPERATIONAL  │◄─────┐         │
│    │           │   unbind      └───────┬───────┘      │         │
│    │           │                       │              │         │
│    │           │              set maint│       resume │         │
│    │           │                       ▼              │         │
│    │           │               ┌─────────────┐       │          │
│    │           │               │ MAINTENANCE │───────┘          │
│    │           │               └──────┬──────┘                  │
│    │           │                      │                         │
│    │           │             set OOS  │                         │
│    │           │                      ▼                         │
│    │           │            ┌────────────────┐                  │
│    │           │ ◄───────── │ OUT_OF_SERVICE │                  │
│    └───────────┘   recover  └────────────────┘                  │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

**States**:
| State | Description | Public UI | Engineer UI |
|-------|-------------|-----------|-------------|
| `NOT_READY` | ATM booting, not initialized | ❌ Blocked | ❌ Blocked |
| `UNBOUND` | Running but not linked to bank ATM record | ❌ Blocked | ✅ Show binding page |
| `OPERATIONAL` | Normal operation | ✅ Full access | ✅ Full dashboard |
| `MAINTENANCE` | Engineer performing maintenance | ❌ Blocked (show message) | ✅ Full dashboard |
| `OUT_OF_SERVICE` | Major issue, needs recovery | ❌ Blocked (show message) | ✅ Limited dashboard |

**Implementation**:
```java
// AtmState.java
public enum AtmState {
    NOT_READY,
    UNBOUND,
    OPERATIONAL,
    MAINTENANCE,
    OUT_OF_SERVICE
}

// AtmStateMachine.java
public class AtmStateMachine {
    private AtmState currentState = AtmState.NOT_READY;
    
    public synchronized boolean transition(AtmStateEvent event) {
        AtmState nextState = getNextState(currentState, event);
        if (nextState != null) {
            AtmState oldState = currentState;
            currentState = nextState;
            notifyListeners(oldState, nextState, event);
            persistState(); // Save to local file for restart recovery
            return true;
        }
        return false;
    }
    
    private AtmState getNextState(AtmState current, AtmStateEvent event) {
        return switch (current) {
            case NOT_READY -> event == AtmStateEvent.BOOT_COMPLETE ? AtmState.UNBOUND : null;
            case UNBOUND -> event == AtmStateEvent.BIND_SUCCESS ? AtmState.OPERATIONAL : null;
            case OPERATIONAL -> switch (event) {
                case SET_MAINTENANCE -> AtmState.MAINTENANCE;
                case SET_OUT_OF_SERVICE -> AtmState.OUT_OF_SERVICE;
                case UNBIND -> AtmState.UNBOUND;
                default -> null;
            };
            case MAINTENANCE -> switch (event) {
                case RESUME_OPERATIONAL -> AtmState.OPERATIONAL;
                case SET_OUT_OF_SERVICE -> AtmState.OUT_OF_SERVICE;
                default -> null;
            };
            case OUT_OF_SERVICE -> event == AtmStateEvent.RECOVER ? AtmState.OPERATIONAL : null;
        };
    }
}
```

**Verification Strategy**:
- ✅ Unit test: all state transitions
- ✅ Unit test: invalid transitions rejected
- ✅ Observable: state persisted to file, survives restart

---

#### Feature 1.2: ATM Machine Context (Local State Container)
**Scope**: Singleton to hold all ATM local state

**Impacted Components**:
- 📁 `bsync-atm-frontend/src/main/java/.../logic/state/AtmMachineContext.java` (new)
- 📁 `bsync-atm-frontend/src/main/java/.../logic/config/AtmConfig.java` (extend)

**Implementation**:
```java
// AtmMachineContext.java - THE ATM BRAIN
public class AtmMachineContext {
    private static AtmMachineContext instance;
    
    // State Machine
    private final AtmStateMachine stateMachine;
    
    // Binding Info (from backend, cached locally)
    private String boundAtmId;
    private AtmMetadata atmMetadata;  // Location, type, IFSC, capabilities
    
    // Denomination/Cassette Inventory (LOCAL ONLY)
    private final CassetteInventory cassetteInventory;
    
    // Local Activity Log
    private final LocalActivityLog activityLog;
    
    // Persistence path
    private final Path stateFilePath;
    
    // Initialize on startup
    public void initialize() {
        loadPersistedState();
        if (boundAtmId != null) {
            stateMachine.transition(AtmStateEvent.BOOT_COMPLETE);
            // Optionally sync with backend
        } else {
            stateMachine.transition(AtmStateEvent.BOOT_COMPLETE);
        }
    }
}
```

**Verification Strategy**:
- ✅ Unit test: state loads/saves correctly
- ✅ Integration test: survives application restart
- ✅ Observable: log shows state initialization

---

### Phase 2: Local Denomination/Cassette Management (Frontend-Only)

#### Feature 2.1: Cassette Inventory Model
**Scope**: Track note denominations locally in ATM

**Impacted Components**:
- 📁 `bsync-atm-frontend/src/main/java/.../logic/cash/Cassette.java` (new)
- 📁 `bsync-atm-frontend/src/main/java/.../logic/cash/CassetteInventory.java` (new)
- 📁 `bsync-atm-frontend/src/main/java/.../logic/cash/Denomination.java` (new enum)

**Implementation**:
```java
// Denomination.java
public enum Denomination {
    INR_100(100),
    INR_200(200),
    INR_500(500),
    INR_2000(2000);
    
    private final int value;
    Denomination(int value) { this.value = value; }
    public int getValue() { return value; }
}

// Cassette.java
public class Cassette {
    private final int slotNumber;        // Physical slot (1-4)
    private final Denomination denomination;
    private int noteCount;
    private final int maxCapacity;
    private final int minThreshold;
    
    public boolean canDispense(int count) {
        return noteCount >= count;
    }
    
    public void dispense(int count) {
        if (!canDispense(count)) throw new InsufficientNotesException();
        noteCount -= count;
    }
    
    public void replenish(int count) {
        noteCount = Math.min(noteCount + count, maxCapacity);
    }
    
    public boolean isLow() {
        return noteCount < minThreshold;
    }
}

// CassetteInventory.java
public class CassetteInventory {
    private final Map<Denomination, Cassette> cassettes;
    
    public DispenseResult calculateDispense(BigDecimal amount) {
        // Greedy algorithm: use largest denominations first
        int remaining = amount.intValue();
        Map<Denomination, Integer> breakdown = new LinkedHashMap<>();
        
        for (Denomination denom : Denomination.values().reversed()) {
            Cassette cassette = cassettes.get(denom);
            if (cassette == null) continue;
            
            int needed = remaining / denom.getValue();
            int available = cassette.getNoteCount();
            int toDispense = Math.min(needed, available);
            
            if (toDispense > 0) {
                breakdown.put(denom, toDispense);
                remaining -= toDispense * denom.getValue();
            }
        }
        
        if (remaining > 0) {
            return DispenseResult.failure("Cannot dispense exact amount");
        }
        return DispenseResult.success(breakdown);
    }
    
    public void executeDispense(Map<Denomination, Integer> breakdown) {
        for (var entry : breakdown.entrySet()) {
            cassettes.get(entry.getKey()).dispense(entry.getValue());
        }
        persistInventory();
    }
    
    public BigDecimal getTotalCashValue() {
        return cassettes.values().stream()
            .map(c -> BigDecimal.valueOf(c.getNoteCount() * c.getDenomination().getValue()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
```

**Verification Strategy**:
- ✅ Unit test: dispense calculation correct
- ✅ Unit test: insufficient notes detected
- ✅ Unit test: edge cases (exact amount impossible)
- ✅ Observable: cassette state persisted locally

---

#### Feature 2.2: Integrate Denomination Check into Withdrawal Flow
**Scope**: Pre-check note availability before calling backend

**Impacted Components**:
- 📁 `bsync-atm-frontend/src/main/java/.../ui/pages/WithdrawComposer.java` (modify)
- 📁 `bsync-atm-frontend/src/main/java/.../logic/service/GatewayGrpcClient.java` (no change - backend doesn't need to know)

**Flow Change**:
```
BEFORE:
User enters ₹5000 → Validate format → Call Backend → Dispense

AFTER:
User enters ₹5000 → Validate format → Check local cassettes → 
  IF sufficient notes: Call Backend → On success: Dispense & update cassettes
  IF insufficient: Show error "Cannot dispense exact amount"
```

**Implementation**:
```java
// In WithdrawComposer.onWithdraw()
@Listen("onClick = #withdrawBtn")
public void onWithdraw(Event event) {
    // ... existing validation ...
    
    // NEW: Check local denomination availability
    CassetteInventory inventory = AtmMachineContext.getInstance().getCassetteInventory();
    DispenseResult dispenseResult = inventory.calculateDispense(BigDecimal.valueOf(amount));
    
    if (!dispenseResult.isSuccess()) {
        AtmMessageBox.showError(
            "This ATM cannot dispense ₹" + amount + ". Please try a different amount.",
            "Insufficient Notes"
        );
        return;
    }
    
    // Proceed with backend call
    // ... existing gRPC call ...
    
    // On success: execute local dispense
    if (response.getStatus() == TransactionStatus.APPROVED) {
        inventory.executeDispense(dispenseResult.getBreakdown());
        
        // Store breakdown for receipt display
        sessionManager.setLastDispenseBreakdown(dispenseResult.getBreakdown());
    }
}
```

**Verification Strategy**:
- ✅ Test: withdrawal declined if cassettes empty
- ✅ Test: correct notes deducted after success
- ✅ Observable: receipt shows note breakdown

---

#### Feature 2.3: Engineer Note Replenishment UI
**Scope**: Allow engineer to add notes to cassettes

**Impacted Components**:
- 📁 `bsync-atm-frontend/src/main/webapp/secure/note-replenishment.zul` (new)
- 📁 `bsync-atm-frontend/src/main/java/.../ui/pages/NoteReplenishmentComposer.java` (new)

**UI Mockup**:
```
┌─────────────────────────────────────────────────────────────┐
│  💰 Note Replenishment                                      │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│  Cassette Status:                                           │
│  ┌────────────────────────────────────────────────────────┐ │
│  │ Slot │ Denomination │ Current │ Capacity │ Status      │ │
│  ├──────┼──────────────┼─────────┼──────────┼─────────────┤ │
│  │  1   │ ₹2000        │   150   │   500    │ 🟡 Low      │ │
│  │  2   │ ₹500         │   800   │  1000    │ 🟢 OK       │ │
│  │  3   │ ₹200         │    50   │  1000    │ 🔴 Critical │ │
│  │  4   │ ₹100         │   200   │  1500    │ 🟡 Low      │ │
│  └────────────────────────────────────────────────────────┘ │
│                                                              │
│  Total Cash: ₹7,50,000                                      │
│                                                              │
│  Add Notes:                                                  │
│  ┌─────────────────────────────────────────────────────────┐│
│  │ Denomination: [₹2000 ▼]  Count: [____]  [Add Notes]    ││
│  └─────────────────────────────────────────────────────────┘│
│                                                              │
│  [Back to Dashboard]                                         │
└─────────────────────────────────────────────────────────────┘
```

**Verification Strategy**:
- ✅ Test: add notes, count updates
- ✅ Test: cannot exceed cassette capacity
- ✅ Observable: total cash recalculates

---

### Phase 3: ATM Binding Flow

#### Feature 3.1: Backend - Minimal ATM Info Endpoints
**Scope**: Backend provides ATM list and metadata (read-only)

**Impacted Components**:
- 📁 `gateway/src/main/proto/atm_service.proto` (extend existing)
- 📁 `gateway/src/main/java/.../atm/grpc/AtmGrpcServiceImpl.java` (extend)

**Proto Addition** (minimal - just info retrieval):
```protobuf
// Add to existing AtmService
service AtmService {
  // ... existing RPCs ...
  
  // NEW: Get list of ATMs available for binding
  rpc ListAvailableAtms (ListAvailableAtmsRequest) returns (ListAvailableAtmsResponse);
  
  // NEW: Get ATM details by ID
  rpc GetAtmInfo (GetAtmInfoRequest) returns (GetAtmInfoResponse);
}

message ListAvailableAtmsRequest {
  // Filter by region/branch if needed
}

message ListAvailableAtmsResponse {
  repeated AtmSummary atms = 1;
}

message AtmSummary {
  string atm_id = 1;
  string location = 2;      // City/Area
  string atm_type = 3;      // ONSITE/OFFSITE
  string ifsc_code = 4;     // Branch IFSC
  string branch_name = 5;
}

message GetAtmInfoRequest {
  string atm_id = 1;
}

message GetAtmInfoResponse {
  string atm_id = 1;
  string location = 2;
  string atm_type = 3;
  string ifsc_code = 4;
  string branch_name = 5;
  bool cash_withdrawal_enabled = 6;
  bool cash_deposit_enabled = 7;
  bool balance_inquiry_enabled = 8;
  bool mini_statement_enabled = 9;
  bool pin_change_enabled = 10;
}
```

**Note**: Backend does NOT track binding. ATM Server owns binding decision.

**Verification Strategy**:
- ✅ Unit test: endpoints return ATM list
- ✅ Integration test: gRPC call works

---

#### Feature 3.2: Frontend - ATM Binding UI & Logic
**Scope**: Engineer selects ATM to bind this machine to

**Impacted Components**:
- 📁 `bsync-atm-frontend/src/main/webapp/secure/atm-selection.zul` (new)
- 📁 `bsync-atm-frontend/src/main/java/.../ui/pages/AtmSelectionComposer.java` (new)
- 📁 `bsync-atm-frontend/src/main/java/.../logic/state/AtmMachineContext.java` (use)

**Flow**:
1. Engineer logs in
2. State Machine is UNBOUND → redirect to atm-selection.zul
3. Page calls backend `ListAvailableAtms`
4. Engineer selects ATM
5. Frontend calls `GetAtmInfo` to fetch details
6. Frontend stores binding locally (AtmMachineContext)
7. State Machine transitions: UNBOUND → OPERATIONAL
8. Redirect to Engineer Dashboard

**Verification Strategy**:
- ✅ Test: ATM list displays
- ✅ Test: binding persists locally
- ✅ Test: state transitions to OPERATIONAL
- ✅ Observable: dashboard accessible after binding

---

#### Feature 3.3: Post-Login Routing
**Scope**: Route engineer based on ATM state

**Impacted Components**:
- 📁 `bsync-atm-frontend/src/main/webapp/secure/index.zul` (convert to router)
- 📁 `bsync-atm-frontend/src/main/java/.../ui/pages/SecureIndexComposer.java` (new)

**Implementation**:
```java
public class SecureIndexComposer extends SelectorComposer<Component> {
    @Override
    public void doAfterCompose(Component comp) throws Exception {
        super.doAfterCompose(comp);
        
        AtmMachineContext ctx = AtmMachineContext.getInstance();
        AtmState state = ctx.getStateMachine().getCurrentState();
        
        switch (state) {
            case NOT_READY:
                // Show loading/initializing message
                break;
            case UNBOUND:
                Executions.sendRedirect("/secure/atm-selection.zul");
                break;
            case OPERATIONAL:
            case MAINTENANCE:
            case OUT_OF_SERVICE:
                Executions.sendRedirect("/secure/dashboard.zul");
                break;
        }
    }
}
```

**Verification Strategy**:
- ✅ Test: UNBOUND → goes to selection
- ✅ Test: OPERATIONAL → goes to dashboard

---

### Phase 4: Engineer Dashboard

#### Feature 4.1: Dashboard - ATM Info & Status Display
**Scope**: Show ATM metadata and current state

**Impacted Components**:
- 📁 `bsync-atm-frontend/src/main/webapp/secure/dashboard.zul` (new)
- 📁 `bsync-atm-frontend/src/main/java/.../ui/pages/EngineerDashboardComposer.java` (new)

**UI Sections**:
```
┌─────────────────────────────────────────────────────────────┐
│  🏧 Engineer Dashboard                    [Logout] [Unbind] │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│  ATM Status: 🟢 OPERATIONAL           [Set Maintenance]     │
│                                        [Set Out of Service] │
│                                                              │
│  ┌─────────────────────────────────────────────────────────┐│
│  │ ATM Information                                         ││
│  │ ─────────────────                                       ││
│  │ ATM ID:     ATM-BLR-001                                 ││
│  │ Location:   Koramangala, Bangalore                      ││
│  │ Type:       ONSITE                                      ││
│  │ Branch:     IFSC0001234 - HDFC Koramangala             ││
│  └─────────────────────────────────────────────────────────┘│
│                                                              │
│  ┌─────────────────────────────────────────────────────────┐│
│  │ Capabilities                                            ││
│  │ ────────────                                            ││
│  │ ✅ Withdrawal    ✅ Balance Inquiry    ✅ PIN Change    ││
│  │ ❌ Deposit       ✅ Mini Statement                      ││
│  └─────────────────────────────────────────────────────────┘│
│                                                              │
│  ┌─────────────────────────────────────────────────────────┐│
│  │ Cash Status                            [Replenish]      ││
│  │ ───────────                                             ││
│  │ Total: ₹7,50,000                                        ││
│  │ ₹2000: 150 notes (🟡 Low)                               ││
│  │ ₹500:  800 notes (🟢 OK)                                ││
│  │ ₹200:   50 notes (🔴 Critical)                          ││
│  │ ₹100:  200 notes (🟡 Low)                               ││
│  └─────────────────────────────────────────────────────────┘│
│                                                              │
│  [View Activity Logs]                                        │
└─────────────────────────────────────────────────────────────┘
```

**Verification Strategy**:
- ✅ Test: all sections display correctly
- ✅ Test: status buttons trigger state changes
- ✅ Observable: UI reflects current state

---

#### Feature 4.2: Dashboard - Local Activity Logs
**Scope**: Display locally stored activity logs

**Impacted Components**:
- 📁 `bsync-atm-frontend/src/main/java/.../logic/log/LocalActivityLog.java` (new)
- 📁 `bsync-atm-frontend/src/main/java/.../logic/log/ActivityEntry.java` (new)
- 📁 `bsync-atm-frontend/src/main/webapp/secure/activity-logs.zul` (new)
- 📁 `bsync-atm-frontend/src/main/java/.../ui/pages/ActivityLogsComposer.java` (new)

**Log Entry Types**:
```java
public enum ActivityType {
    // Engineer actions
    ENG_LOGIN,
    ENG_LOGOUT,
    ATM_BIND,
    ATM_UNBIND,
    STATUS_CHANGE,
    NOTE_REPLENISH,
    
    // Customer actions
    CARD_LOGIN,
    CARD_LOGIN_FAILED,
    WITHDRAWAL,
    WITHDRAWAL_FAILED,
    DEPOSIT,
    DEPOSIT_FAILED,
    BALANCE_INQUIRY,
    MINI_STATEMENT,
    PIN_CHANGE,
    PIN_CHANGE_FAILED,
    SESSION_END
}
```

**Storage**: Local file (JSON/SQLite) - NOT sent to backend

**UI**:
```
┌─────────────────────────────────────────────────────────────┐
│  📋 Activity Logs                                           │
├─────────────────────────────────────────────────────────────┤
│  Filter: [All ▼]  Date: [Today ▼]           [Export CSV]    │
├──────────┬──────────────────┬───────────────────────────────┤
│ Time     │ Type             │ Details                       │
├──────────┼──────────────────┼───────────────────────────────┤
│ 14:32:15 │ WITHDRAWAL       │ Card: ****4532 | ₹5,000       │
│ 14:32:10 │ CARD_LOGIN       │ Card: ****4532                │
│ 14:15:00 │ BALANCE_INQUIRY  │ Card: ****7821                │
│ 13:45:22 │ CARD_LOGIN_FAIL  │ Card: ****9012 | Invalid CVV  │
│ 10:00:00 │ ENG_LOGIN        │ User: rahul                   │
│ 09:30:00 │ STATUS_CHANGE    │ MAINTENANCE → OPERATIONAL     │
└──────────┴──────────────────┴───────────────────────────────┘
│  [Load More]                                                 │
└─────────────────────────────────────────────────────────────┘
```

**Verification Strategy**:
- ✅ Test: logs persist locally
- ✅ Test: filter/search works
- ✅ Observable: activities appear in real-time

---

### Phase 5: ATM Status Gate for Public Screens

#### Feature 5.1: Public Screen Access Control
**Scope**: Block public ATM screens unless OPERATIONAL

**Impacted Components**:
- 📁 `bsync-atm-frontend/src/main/java/.../zk/AtmStateGuard.java` (new - ZK listener)
- 📁 `bsync-atm-frontend/src/main/webapp/WEB-INF/zk.xml` (register listener)
- 📁 `bsync-atm-frontend/src/main/webapp/out-of-service.zul` (new)
- 📁 `bsync-atm-frontend/src/main/webapp/maintenance.zul` (new)

**Implementation**:
```java
public class AtmStateGuard implements ExecutionInit {
    
    private static final Set<String> PUBLIC_PAGES = Set.of(
        "/virtual-card-login.zul", "/main-menu.zul", "/withdraw.zul",
        "/deposit.zul", "/balance-inquiry.zul", "/mini-statement.zul",
        "/pin-change.zul", "/fund-transfer.zul", "/receipt.zul"
    );
    
    @Override
    public void init(Execution exec, Execution parent) {
        String path = exec.getDesktop().getRequestPath();
        
        // Skip non-public pages (secure/*, select-language, timeout, etc.)
        if (!isPublicPage(path)) return;
        
        AtmState state = AtmMachineContext.getInstance()
            .getStateMachine().getCurrentState();
        
        switch (state) {
            case NOT_READY:
            case UNBOUND:
                exec.sendRedirect("/select-language.zul"); // Back to start
                break;
            case MAINTENANCE:
                exec.sendRedirect("/maintenance.zul");
                break;
            case OUT_OF_SERVICE:
                exec.sendRedirect("/out-of-service.zul");
                break;
            case OPERATIONAL:
                // Allow access
                break;
        }
    }
}
```

**Verification Strategy**:
- ✅ Test: MAINTENANCE → shows maintenance page
- ✅ Test: OPERATIONAL → allows access
- ✅ Observable: correct page based on state

---

#### Feature 5.2: Dynamic Menu Based on Capabilities
**Scope**: Disable menu options based on ATM capabilities

**Impacted Components**:
- 📁 `bsync-atm-frontend/src/main/java/.../ui/pages/MainMenuComposer.java` (modify)

**Implementation**:
```java
@Override
public void doAfterCompose(Component comp) throws Exception {
    super.doAfterCompose(comp);
    
    // ... existing auth check ...
    
    // NEW: Apply capability restrictions
    AtmMachineContext ctx = AtmMachineContext.getInstance();
    AtmMetadata meta = ctx.getAtmMetadata();
    
    if (!meta.isCashWithdrawalEnabled()) {
        withdrawBtn.setDisabled(true);
        withdrawBtn.setTooltiptext("Withdrawal service unavailable");
    }
    
    if (!meta.isCashDepositEnabled()) {
        depositBtn.setDisabled(true);
        depositBtn.setTooltiptext("Deposit service unavailable");
    }
    
    // Also check cassette availability for withdrawal
    CassetteInventory inventory = ctx.getCassetteInventory();
    if (inventory.getTotalCashValue().compareTo(BigDecimal.ZERO) <= 0) {
        withdrawBtn.setDisabled(true);
        withdrawBtn.setTooltiptext("ATM out of cash");
    }
    
    // ... similar for other services ...
}
```

**Verification Strategy**:
- ✅ Test: disabled capability → button disabled
- ✅ Test: empty cassettes → withdrawal disabled
- ✅ Observable: tooltips show reason

---

## 📅 Implementation Order (Revised)

```
Week 1: Core State Infrastructure (Frontend)
├── Feature 1.1: ATM State Machine (AtmState enum, AtmStateMachine class)
├── Feature 1.2: ATM Machine Context (singleton state container)
├── Feature 2.1: Cassette Inventory Model
└── Unit tests for all state management

Week 2: Denomination & Withdrawal Integration (Frontend)
├── Feature 2.2: Integrate denomination check into withdrawal
├── Feature 2.3: Engineer note replenishment UI
└── Testing denomination scenarios

Week 3: ATM Binding Flow
├── Feature 3.1: Backend ATM info endpoints (minimal)
├── Feature 3.2: Frontend ATM binding UI & logic
├── Feature 3.3: Post-login routing
└── End-to-end binding flow test

Week 4: Engineer Dashboard & Public Gates
├── Feature 4.1: Dashboard - ATM info & status display
├── Feature 4.2: Dashboard - Local activity logs
├── Feature 5.1: Public screen access control
├── Feature 5.2: Dynamic menu based on capabilities
└── Full system integration testing
```

---

## ⚠️ Key Architectural Notes

### State Ownership (Critical!)

| State/Data | Owner | Persistence |
|------------|-------|-------------|
| ATM State Machine (NOT_READY/UNBOUND/OPERATIONAL...) | **Frontend** | Local file |
| ATM Binding (which bank ATM record) | **Frontend** | Local file |
| Cassette Inventory (denomination counts) | **Frontend** | Local file |
| Activity Logs | **Frontend** | Local file/SQLite |
| ATM Entity (master record, capabilities) | **Backend** | MySQL |
| Transactions (debit/credit) | **Backend** | MySQL |
| Card/PIN Validation | **Backend** | Backend logic |

### Communication Pattern

```
Frontend (ATM Brain)                    Backend (Banking Gateway)
─────────────────────                   ──────────────────────────

1. Engineer binds ATM
   ├── Call ListAvailableAtms ────────► Return ATM list
   │
   ├── Call GetAtmInfo ───────────────► Return ATM metadata
   │
   └── Store binding LOCALLY
       (Backend doesn't know/care)

2. Customer withdrawal
   ├── Check LOCAL cassettes first
   │   └── If insufficient → DECLINE (no backend call)
   │
   ├── If sufficient → Call Withdraw ──► Process debit/credit
   │
   └── On success → Update LOCAL cassettes
       (Backend doesn't track notes)
```

### Why Frontend Owns Denomination?

The ATM machine **physically contains** the cash cassettes. The backend has no idea:
- Which denominations are loaded
- How many notes remain
- Whether exact amount can be dispensed

Only the ATM Server (frontend) can know this because it represents the **physical machine**.

---

## 📁 New Files Summary (Revised)

### Frontend (bsync-atm-frontend) - ALL State Management

```
src/main/java/com/finsync/bsync_atm/
├── logic/
│   ├── state/
│   │   ├── AtmState.java (NEW - enum)
│   │   ├── AtmStateEvent.java (NEW - enum)
│   │   ├── AtmStateMachine.java (NEW)
│   │   ├── AtmMachineContext.java (NEW - main singleton)
│   │   └── AtmMetadata.java (NEW - cached info from backend)
│   │
│   ├── cash/
│   │   ├── Denomination.java (NEW - enum)
│   │   ├── Cassette.java (NEW)
│   │   ├── CassetteInventory.java (NEW)
│   │   └── DispenseResult.java (NEW)
│   │
│   ├── log/
│   │   ├── ActivityType.java (NEW - enum)
│   │   ├── ActivityEntry.java (NEW)
│   │   └── LocalActivityLog.java (NEW)
│   │
│   └── service/
│       └── GatewayGrpcClient.java (EXTEND - add ATM info methods)
│
└── ui/
    └── pages/
        ├── SecureIndexComposer.java (NEW - post-login router)
        ├── AtmSelectionComposer.java (NEW)
        ├── EngineerDashboardComposer.java (NEW)
        ├── NoteReplenishmentComposer.java (NEW)
        ├── ActivityLogsComposer.java (NEW)
        └── MainMenuComposer.java (MODIFY - add capability checks)

src/main/webapp/
├── secure/
│   ├── atm-selection.zul (NEW)
│   ├── dashboard.zul (NEW)
│   ├── note-replenishment.zul (NEW)
│   ├── activity-logs.zul (NEW)
│   └── index.zul (MODIFY - becomes router)
│
├── out-of-service.zul (NEW)
├── maintenance.zul (NEW)
│
└── WEB-INF/
    ├── zk.xml (MODIFY - add AtmStateGuard listener)
    └── zk-label_en.properties (EXTEND)

src/main/resources/
└── atm-state/ (NEW directory for persisted state)
    ├── machine-context.json
    └── activity-log.json
```

### Backend (gateway) - Minimal Changes

```
src/main/java/com/finsync/bankingsystem/gateway/
└── atm/
    └── grpc/
        └── AtmGrpcServiceImpl.java (EXTEND - add ListAvailableAtms, GetAtmInfo)

src/main/proto/
└── atm_service.proto (EXTEND - add ATM info messages)
```

---

## 🧪 Testing Strategy (Revised)

### Unit Tests (Frontend Focus)

| Component | Test Cases |
|-----------|------------|
| `AtmStateMachine` | All valid transitions, invalid transitions rejected |
| `CassetteInventory` | Dispense calculation, insufficient notes, edge cases |
| `LocalActivityLog` | Write/read, filtering, persistence |
| `AtmMachineContext` | Load/save state, initialization |

### Integration Tests

| Scenario | Components |
|----------|------------|
| Fresh start → UNBOUND | State machine, routing |
| Bind ATM → OPERATIONAL | gRPC client, state machine, persistence |
| Withdrawal with denomination check | Cassettes, gRPC, state update |
| Engineer status change | Dashboard, state machine |

### End-to-End Tests

| Flow | Steps |
|------|-------|
| Engineer full flow | Login → Bind → View dashboard → Replenish → Logout |
| Customer full flow | Language → Card login → Menu → Withdraw → Receipt |
| Maintenance scenario | Set maintenance → Public blocked → Resume → Public allowed |

---

## ✅ Definition of Done (Per Feature)

- [ ] Code implemented and compiles
- [ ] Unit tests written and passing
- [ ] State persists correctly across restart
- [ ] UI is accessible and renders correctly
- [ ] No regression in existing functionality
- [ ] Local logs show expected behavior
- [ ] Documentation updated (if API changes)
