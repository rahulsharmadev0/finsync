# ZK Session Architecture for Multiple ATM Clients

## Single ZK Server Managing Multiple ATM Machines via Sessions

**Date:** January 3, 2026  
**Context:** ATM Cash Management System with ZK Framework  
**Audience:** Architects, Backend Developers, Frontend Developers

---

## 🎯 Core Principle

```
┌─────────────────────────────────────────────────────────────────┐
│  SINGLE ZK Server (Web Application)                             │
│  Serving Multiple ATM Physical Machines via HTTP                │
│                                                                 │
│  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐ │
│  │ Physical ATM #1 │  │ Physical ATM #2 │  │ Physical ATM #N │ │
│  │                 │  │                 │  │                 │ │
│  │ Browser Window  │  │ Browser Window  │  │ Browser Window  │ │
│  │ (Dedicated)     │  │ (Dedicated)     │  │ (Dedicated)     │ │
│  │                 │  │                 │  │                 │ │
│  │ ZK Session A    │  │ ZK Session B    │  │ ZK Session N    │ │
│  │ (Unique ID)     │  │ (Unique ID)     │  │ (Unique ID)     │ │
│  │                 │  │                 │  │                 │ │
│  │ JVM Thread #1   │  │ JVM Thread #2   │  │ JVM Thread #N   │ │
│  └─────────────────┘  └─────────────────┘  └─────────────────┘ │
│           ↓                    ↓                    ↓             │
│  ┌─────────────────────────────────────────────────────────────┐ │
│  │ ZK Framework (Servlet Container)                            │ │
│  │ - Routes HTTP requests by session ID                        │ │
│  │ - Maintains separate UI state per session                   │ │
│  │ - Thread-safe: 1 thread per session                         │ │
│  │ - Enforces 1 Desktop per session (no multi-tab)             │ │
│  └─────────────────────────────────────────────────────────────┘ │
│           ↓                    ↓                    ↓             │
│  ┌─────────────────────────────────────────────────────────────┐ │
│  │ Spring Application Context (Singleton Beans)                │ │
│  │ - AtmConfig (ATM-agnostic defaults)                         │ │
│  │ - GatewayGrpcClient (shared for all ATMs)                   │ │
│  │ - CashInventoryManager (per-ATM via session isolation)      │ │
│  │ - AtmSessionManager (per-customer within an ATM)            │ │
│  └─────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
         ↓           HTTP (REST/gRPC)           ↓
    ┌────────────────────────────────────────────┐
    │  Gateway Backend (Centralized)             │
    │  - Customer account data                   │
    │  - Card validation                         │
    │  - Transaction approval (debit/credit)     │
    │  - Session tokens (short-lived)            │
    └────────────────────────────────────────────┘
```

---

## 📋 Session Mapping in Detail

### Concept: 1 HTTP Session = 1 ATM, Multiple Desktops = Multiple Customers

| Component         | Scope                        | Lifecycle               | Isolation                               |
| ----------------- | ---------------------------- | ----------------------- | --------------------------------------- |
| **HTTP Session**  | HTTP cookies (JSESSIONID)    | ATM boot → shutdown     | 1 per ATM machine                       |
| **ZK Desktop**    | ZK UI container              | Customer login → logout | 1 per customer                          |
| **Physical ATM**  | Dedicated browser on kiosk   | ATM boot → shutdown     | Physically isolated                     |
| **Session Beans** | Spring session scope         | ATM boot → shutdown     | Shared across all customers on this ATM |
| **Desktop Beans** | Spring desktop scope         | Customer login → logout | Per-customer isolation                  |
| **Composer**      | ZK controller (page handler) | Page load → destroy     | Instantiated per page                   |

---

## 🎯 Understanding Session vs Desktop Scope in ATM Context

**Session Scope** = ATM Machine

- Created when ATM boots up (browser opens)
- Destroyed when ATM shuts down (browser closes)
- **Shared across ALL customers using this ATM**
- Use for: `CashInventoryManager`, hardware state, ATM configuration

**Desktop Scope** = Customer Interaction

- Created when customer starts interaction (new Desktop created)
- Destroyed when customer logs out (Desktop destroyed)
- **Isolated per customer**
- Use for: Screen navigation, form wizards, per-customer UI state

**Key Insight:** One ATM = One HTTP Session, but many customers = many ZK Desktops

```
ATM Machine (HTTP Session)
├─ Customer A (Desktop 1) - created, used, destroyed
├─ Customer B (Desktop 2) - created, used, destroyed
└─ Customer C (Desktop 3) - created, used, destroyed

CashInventoryManager (session-scoped) persists across A, B, and C
```

---

## 🔄 Multi-ATM Request Flow

### Scenario: Two ATMs (ATM-001 and ATM-002) Using Same ZK Server

```
TIME  ATM-001 (Session-A)        ZK Server                ATM-002 (Session-B)
═════════════════════════════════════════════════════════════════════════════

T1    Browser sends                                      Browser waits...
      Withdrawal request
      (session_id=ABC123)
                                 ↓

                      Dispatcher servlet routes
                      by session ID (ABC123)
                                 ↓

                      Looks up thread-local
                      storage for Session-A
                                 ↓

                      CashInventoryManager.getInstance()
                      (within Session-A context)
                      checks ATM-001's ₹2000 cassette
                                 ↓

      Response:
      "Can dispense ✅"

T2                                                        Browser sends
                                                         Balance inquiry
                                                         (session_id=XYZ789)
                                 ↓

                      Dispatcher servlet routes
                      by session ID (XYZ789)
                                 ↓

                      Looks up thread-local
                      storage for Session-B
                                 ↓

                      AtmSessionManager.getInstance()
                      (within Session-B context)
                      retrieves ATM-002's customer data
                                 ↓

                                                         Response:
                                                         Balance = ₹50,000

T3    Browser sends                                      Browser waits...
      PIN change request
      (session_id=ABC123)
                                 ↓

                      Routes to Session-A
                      (different thread than T2)
                                 ↓

                      GatewayGrpcClient.changePIN()
                      with customer from Session-A
                      (ATM-001's authenticated user)
                                 ↓

      Response: "PIN changed ✅"
```

### Key Point: Isolation via Desktop Scope

ZK Framework uses **Desktop scope** to associate beans with sessions:

- HTTP request → Session ID → ZK Desktop → Desktop-scoped beans
- Spring creates scoped proxies that delegate to the correct bean instance from the Desktop context

**How Desktop Scope Works:**

```java
// When you declare a desktop-scoped bean:
@Component
@Scope("session")  // SESSION SCOPE - persists across all customers on this ATM
public class CashInventoryManager {
    // Spring creates a PROXY of this class
}

// In your Composer:
@Autowired
private CashInventoryManager cashInventory; // ← This is a PROXY

// When you call methods on the proxy:
cashInventory.getAtmId();
// ↓
// 1. Proxy intercepts the call
// 2. Proxy looks up current ZK Desktop from the request
// 3. Proxy gets the REAL bean instance from that Desktop's scope
// 4. Proxy delegates the method call to the real instance
// 5. Each Desktop (session) has its own bean instance stored in it

// ZK uses ThreadLocal ONLY for the current Execution (request context),
// NOT for storing desktop-scoped bean instances.
```

**Important:** Desktop-scoped beans are stored in the ZK Desktop object (which is part of the HTTP session), not in ThreadLocal. Spring's scoped proxy pattern handles the delegation automatically.

---

## 🏗️ Current Implementation: AtmSessionManager

### How It Works Now (Per-Customer Within An ATM)

**File:** `bsync-atm-frontend/src/main/java/.../logic/service/AtmSessionManager.java`

```java
public class AtmSessionManager {
    // SINGLETON - One instance for the entire JVM
    private static AtmSessionManager instance;

    // But the INSTANCE STORAGE is thread-local by ZK
    private AuthInitResponse authResponse;      // Current customer
    private String encryptedPin;                 // Current session PIN
    private Double cachedBalance;                // Current balance
    private Object lastTransactionResponse;      // Current receipt

    public static synchronized AtmSessionManager getInstance() {
        if (instance == null) {
            instance = new AtmSessionManager(); // Created once
        }
        return instance;                         // Always returns same instance
    }

    public void setAuthResponse(AuthInitResponse authResponse) {
        this.authResponse = authResponse;    // Thread-local data (via ZK)
    }
}
```

**Thread Safety Model:**

- ✅ Singleton instance is created once
- ✅ Instance variables are set per-request (thread-safe because ZK handles threading)
- ✅ No synchronization needed on instance variables
- ✅ Each ZK Session has its own thread executing

---

## 💾 Implications for Cash Management (CashInventoryManager)

### Problem 1: Current AtmSessionManager Approach (WRONG)

```java
// ❌ INCORRECT for Multi-ATM:
public class CashInventoryManager {
    private static CashInventoryManager instance;  // Singleton
    private CashInventory inventory;               // Single inventory for ENTIRE SERVER

    public static CashInventoryManager getInstance() {
        if (instance == null) {
            instance = new CashInventoryManager();
        }
        return instance;  // ALL ATMs get same inventory!
    }
}
```

**Issue**: All ATM sessions share the SAME inventory instance. If:

- ATM-001's session calls `dispenseNotes(500)`
- ATM-002's session calls `getInventory()`
- Result: ATM-002 sees ATM-001's cash deducted! ❌

---

### Solution: Session-Aware CashInventoryManager (Desktop Scope)

> [!CAUTION] > **Do NOT use ThreadLocal for this!** While ZK does use ThreadLocal internally for request-scoped Execution context, ATM-wide beans should use Spring's `@Scope("session")` annotation, not manual ThreadLocal management. The ThreadLocal approach bypasses Spring's lifecycle management and is not the recommended pattern.

#### Option A: Dependency Injection with Desktop Scope (RECOMMENDED)

```java
public class CashInventoryManager {
    // Thread-local binding - ZK maintains one thread per session
    private static ThreadLocal<CashInventoryManager> threadLocal =
        ThreadLocal.withInitial(() -> new CashInventoryManager());

    private CashInventory inventory;  // Per-session data
    private String atmId;             // Bound to current ATM

    public static CashInventoryManager getInstance() {
        // Returns instance bound to CURRENT THREAD (= CURRENT SESSION)
        return threadLocal.get();
    }

    private CashInventoryManager() {
        // Load from database based on current ATM ID
        this.atmId = AtmConfig.getInstance().getAtmId();
        loadInventory();
    }

    public synchronized void dispenseNotes(Map<Integer, Integer> breakdown) {
        // Thread-safe because:
        // 1. ThreadLocal ensures this instance is for current session only
        // 2. synchronized ensures internal consistency
        // 3. ZK ensures one request at a time per session
        inventory.dispense(breakdown);
        saveToDatabase();
    }
}
```

**Pros:**

- ✅ Natural fit with ZK threading model
- ✅ Minimal code changes
- ✅ Thread-safe by design

**Cons:**

- ❌ ThreadLocal cleanup needed (potential memory leaks if not careful)
- ❌ Tied to ZK threading assumptions

---

#### Option B: XML-Based Desktop Scope Configuration

```java
// In Spring configuration:
@Configuration
public class CashInventoryConfiguration {

    <!-- Enable ZK custom scopes -->
    <zksp:zk-config/>

    <bean id="cashInventoryManager"
          class="com.finsync.bsync_atm.logic.service.CashInventoryManager"
          scope="desktop">  <!-- ZK CUSTOM SCOPE -->
        <constructor-arg ref="atmConfig" />
    </bean>
</beans>

// In UI Composer:
public class WithdrawComposer extends SelectorComposer<Component> {

    @Autowired  // Spring injects desktop-scoped bean
    public CashInventoryManager cashInventoryManager(AtmConfig atmConfig) {
        String atmId = atmConfig.getAtmId();
        return new CashInventoryManager(atmId);
    }
}

// In UI Composer:
public class WithdrawComposer extends SelectorComposer<Component> {

    @Wire  // Spring injects per-request bean
    private CashInventoryManager cashInventory;

    @Listen("onClick=#withdrawBtn")
    public void onWithdraw() {
        // This cashInventory is specific to current ATM + session
        if (!cashInventory.canDispense(amount)) {
            // ...
        }
    }
}
```

**Pros:**

- ✅ Spring framework handles lifecycle
- ✅ Explicit dependency (cleaner code)
- ✅ Works with unit testing easily

**Cons:**

- ❌ Requires Spring integration annotation (@Wire)
- ❌ More infrastructure setup
- ⚠️ Scope="request" may not align perfectly with ZK Session lifecycle

---

#### Option C: Session-Scoped Spring Bean (RECOMMENDED)

```java
// In Spring configuration:
@Configuration
public class CashInventoryConfiguration {

@Component("cashInventoryManager")
@Scope("session")  // SESSION SCOPE - ATM-wide state (persists across customers)
public class CashInventoryManager {

    private final AtmConfig atmConfig;
    private final CashInventoryDao dao;

    @Autowired
    public CashInventoryManager cashInventoryManager(AtmConfig atmConfig) {
        String atmId = atmConfig.getAtmId();
        log.info("Creating CashInventoryManager for ATM: {}", atmId);
        return new CashInventoryManager(atmId);
    }
}

// In UI Composer:
@Component
public class WithdrawComposer extends SelectorComposer<Component> {

    @Autowired  // Spring injects session-scoped bean
    private CashInventoryManager cashInventory;

    @Listen("onClick=#withdrawBtn")
    public void onWithdraw() {
        // Always gets the right ATM's inventory
        if (!cashInventory.canDispense(amount)) {
            showError("Cannot dispense exact amount");
            return;
        }

        // Gateway approval...

        // Update local inventory
        cashInventory.dispenseNotes(breakdown);
    }
}
```

**Pros:**

- ✅ Perfect alignment with ZK Session = ATM mapping
- ✅ One bean instance per ATM session
- ✅ Spring framework handles cleanup
- ✅ No ThreadLocal complexity
- ✅ Works with constructor injection

**Cons:**

- ⚠️ Session scope requires special proxy handling
- ⚠️ Can't use in non-HTTP contexts (e.g., scheduled jobs)

---

## 🗄️ Database Design for Multi-ATM Cash Management

### Schema Design: ATM-Specific Inventory Tables

**Table: `atm_cash_inventory`**

```sql
CREATE TABLE atm_cash_inventory (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL UNIQUE,      -- ← KEY: Links to ATM
  total_cash_value BIGINT NOT NULL,
  last_updated TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

  FOREIGN KEY (atm_id) REFERENCES atm(atm_id)
);
```

**Table: `atm_cassette`**

```sql
CREATE TABLE atm_cassette (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,              -- ← KEY: Which ATM?
  denomination INT NOT NULL,                -- 100, 200, 500, 2000
  note_count INT NOT NULL DEFAULT 0,
  max_capacity INT NOT NULL,
  min_threshold INT NOT NULL,
  is_active BOOLEAN DEFAULT TRUE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

  UNIQUE KEY uk_atm_denomination (atm_id, denomination),
  FOREIGN KEY (atm_id) REFERENCES atm_cash_inventory(atm_id)
);
```

**Table: `cassette_transaction`** (Audit Trail)

```sql
CREATE TABLE cassette_transaction (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,              -- ← KEY: Which ATM?
  denomination INT NOT NULL,
  note_count INT NOT NULL,
  transaction_type ENUM('DISPENSE', 'DEPOSIT', 'REPLENISH', 'ADJUSTMENT'),
  reference_id VARCHAR(50),                 -- Withdraw/Deposit TX ID (idempotency)
  before_count INT,
  after_count INT,
  created_by VARCHAR(20),                   -- Engineer ID or "SYSTEM"
  reason VARCHAR(255),
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

  FOREIGN KEY (atm_id) REFERENCES atm_cash_inventory(atm_id),
  INDEX idx_atm_created (atm_id, created_at)
);
```

### Isolation Pattern in Code

```java
// CashInventoryManager with Multi-ATM Support
@Component
@Scope("session")
public class CashInventoryManager {

    private String atmId;                          // Which ATM?
    private CashInventoryDao inventoryDao;
    private CassetteDao cassetteDao;
    private CassetteTransactionDao transactionDao;

    public CashInventoryManager(AtmConfig atmConfig, CashInventoryDao inventoryDao) {
        this.atmId = atmConfig.getAtmId();         // Session's ATM ID
        this.inventoryDao = inventoryDao;
        loadInventory();
    }

    private void loadInventory() {
        // Load ONLY this ATM's data from database
        Optional<AtmCashInventory> opt = inventoryDao.findByAtmId(atmId);
        if (opt.isPresent()) {
            this.inventory = opt.get();
        } else {
            initializeDefaultInventory();
        }
    }

    public synchronized void dispenseNotes(Map<Integer, Integer> breakdown) {
        // 1. Update in-memory state
        for (var entry : breakdown.entrySet()) {
            int denomination = entry.getKey();
            int count = entry.getValue();

            AtmCassette cassette = inventory.getCassetteByDenomination(denomination);
            cassette.dispenseNotes(count);
        }

        // 2. Persist to database (SCOPED TO atmId)
        inventoryDao.save(atmId, inventory);

        // 3. Log transaction (SCOPED TO atmId)
        for (var entry : breakdown.entrySet()) {
            transactionDao.save(new CassetteTransaction(
                atmId,                               // ← ATM ISOLATION
                entry.getKey(),
                entry.getValue(),
                TransactionType.DISPENSE,
                /* ... */
            ));
        }
    }

    public List<CassetteTransaction> getTransactionHistory() {
        // Load ONLY this ATM's history
        return transactionDao.findByAtmId(atmId);
    }
}
```

---

## 🔐 Security Implications

### Session Isolation Prevents Cross-ATM Issues

```
┌─────────────────────────────────────────────────────────────────┐
│ SCENARIO: Malicious Browser Attempts Cross-ATM Attack          │
└─────────────────────────────────────────────────────────────────┘

Attacker opens 2 browser tabs:
Tab-A: Connected to ATM-001 (Session-ABC)
Tab-B: Attempts to send request with ATM-002's card

Request from Tab-B with ATM-002 card:
  POST /withdraw.zul?amount=1000
  Cookie: JSESSIONID=ABC  (from Tab-A)

═══════════════════════════════════════════════════════════════════

ZK Framework Processing:

1. ✅ Verifies JSESSIONID=ABC exists and maps to ATM-001
2. ✅ Looks up Thread-local context for Session-ABC
3. ✅ Context contains ATM-001 authenticated customer (from Tab-A)
4. ✅ CashInventoryManager.getInstance()
   → Returns instance bound to ATM-001 session
5. ❌ Attempts to deduct from ATM-002 inventory
   → But Tab-B's card is ATM-002, while session is ATM-001
   → AtmSessionManager.getInstance() returns ATM-001's customer
   → PIN/Card mismatch → REQUEST REJECTED ✅

═══════════════════════════════════════════════════════════════════

Result: Automatic CSRF/Session-fixation protection via
        ZK session isolation (one session per browser window)
```

---

## 📊 Scaling Considerations

### How Many ATMs Can One ZK Server Handle?

| Factor                   | Capacity      | Notes                                               |
| ------------------------ | ------------- | --------------------------------------------------- |
| **JVM Memory**           | 100-500 ATMs  | 50-100 MB per session @ 8GB heap                    |
| **Thread Pool**          | 200-1000 ATMs | ZK uses Jetty thread pool, typically 50-200 threads |
| **Database Connections** | 100-200 ATMs  | Connection pool size, typically 20-50 connections   |
| **Network I/O**          | 100+ ATMs     | Limited by network bandwidth & latency to Gateway   |
| **CPU**                  | 100-1000 ATMs | Single-core or multi-core affects throughput        |

**Recommended Deployment:**

```
For 100+ ATMs:
- Use application server clustering
- Load balance across multiple ZK servers
- Share common Gateway backend
- Use Redis/Memcached for session replication

For < 50 ATMs:
- Single server sufficient
- Local session storage OK
- No clustering needed
```

---

## 🔧 Implementation Checklist for Cash Management

### Phase 1: Session-Aware Architecture

- [ ] **Choose Scope Model**

  - [ ] ThreadLocal approach (lightweight)
  - [ ] Spring Session Scope (enterprise)
  - [ ] Document choice in architecture doc

- [ ] **Modify CashInventoryManager**

  - [ ] Remove static `getInstance()` singleton
  - [ ] Add `atmId` parameter to constructor
  - [ ] Inject via Spring or ThreadLocal
  - [ ] Load/save data per-ATM from database

- [ ] **Database Queries**

  - [ ] All queries filtered by `atm_id`
  - [ ] No queries without WHERE atm_id = ?
  - [ ] Foreign keys enforce referential integrity

- [ ] **Update Composers**
  - [ ] Inject CashInventoryManager instead of getInstance()
  - [ ] Remove hardcoded ATM assumptions
  - [ ] Test with multiple ATMs running simultaneously

### Phase 2: Multi-ATM Testing

- [ ] **Unit Tests**

  - [ ] Mock multiple ATM contexts
  - [ ] Verify isolation of inventory data
  - [ ] Test concurrent requests from different ATMs

- [ ] **Integration Tests**

  - [ ] Spin up 2+ browser sessions
  - [ ] Withdraw from ATM-001, balance inquiry from ATM-002
  - [ ] Verify cash is deducted from correct ATM

- [ ] **Load Tests**
  - [ ] Simulate 20 concurrent ATM sessions
  - [ ] Verify no data leakage
  - [ ] Monitor memory/thread consumption

---

## 📝 Example: Withdrawal Flow with Multi-ATM Awareness

```java
// In WithdrawComposer.java (runs in ATM-001's session)

@Component
public class WithdrawComposer extends SelectorComposer<Component> {

    @Autowired  // Spring injects session-scoped bean for ATM-001
    private CashInventoryManager cashInventory;

    @Autowired
    private GatewayGrpcClient gatewayClient;

    @Wire
    private Label statusLabel;

    @Listen("onClick=#withdrawBtn")
    public void onWithdraw() {
        BigDecimal amount = getWithdrawAmount();  // e.g., ₹5000
        String atmId = cashInventory.getAtmId();   // ATM-001

        log.info("Withdrawal request: ATM={}, Amount={}", atmId, amount);

        // STEP 1: Check LOCAL cash availability
        // *** This checks ONLY ATM-001's cassettes ***
        if (!cashInventory.canDispense(amount)) {
            statusLabel.setValue(
                "❌ ATM-" + atmId + " does not have exact denomination for ₹" + amount);
            return;
        }

        // Pre-calculate which notes to dispense
        Map<Integer, Integer> breakdown = cashInventory.calculateNoteBreakdown(amount);
        log.info("Calculated breakdown for ATM-{}: {}", atmId, breakdown);

        // STEP 2: Request Gateway approval
        // *** Gateway checks customer account balance ***
        WithdrawResponse response = gatewayClient.withdraw(WithdrawRequest.newBuilder()
                .setSessionToken(sessionManager.getSessionToken())
                .setAmount(amount)
                /* ... */
                .build());

        if (response.getStatus() != TransactionStatus.SUCCESS) {
            statusLabel.setValue("❌ Bank declined withdrawal: " + response.getError());
            return;
        }

        // STEP 3: Gateway approved - NOW update LOCAL inventory
        // *** This updates ONLY ATM-001's cassettes ***
        try {
            cashInventory.dispenseNotes(breakdown);
            log.info("✅ Dispensed from ATM-{}: {}", atmId, breakdown);
        } catch (Exception e) {
            log.error("Failed to update inventory for ATM-" + atmId, e);
            // Should rollback with Gateway, but for now log error
            statusLabel.setValue("⚠️ Dispensed but inventory update failed");
            return;
        }

        statusLabel.setValue("✅ Withdrawal successful!");
    }
}
```

**At Same Time, in ATM-002's Session:**

```java
// Different JVM thread, different session-scoped beans

@Component
public class BalanceInquiryComposer extends SelectorComposer<Component> {

    @Autowired  // Spring injects session-scoped bean for ATM-002
    private CashInventoryManager cashInventory;  // DIFFERENT INSTANCE!

    @Wire
    private Label balanceLabel;

    @Listen("onClick=#checkBalance")
    public void onCheckBalance() {
        String atmId = cashInventory.getAtmId();  // ATM-002 (different!)

        // This reads ONLY ATM-002's inventory
        BigDecimal total = cashInventory.getTotalCash();

        balanceLabel.setValue("Available: ₹" + total);
    }
}
```

---

## 🎓 Key Takeaways

| Concept                    | Impact                                          | Action Item                                           |
| -------------------------- | ----------------------------------------------- | ----------------------------------------------------- |
| **1 ZK Session = 1 ATM**   | Session isolation is automatic                  | Rely on ZK framework for thread safety                |
| **Singleton Anti-Pattern** | getInstance() no longer works for per-ATM state | Use Spring scoped beans or ThreadLocal                |
| **Database Queries**       | Must be filtered by `atm_id`                    | Add WHERE clause to ALL queries                       |
| **Cash Inventory**         | Can't share instance across ATMs                | Scope CashInventoryManager to session                 |
| **Thread Safety**          | ZK guarantees one thread per session            | No additional synchronization needed at session level |
| **Multi-ATM Testing**      | Easy to test isolation                          | Open multiple browser windows                         |
| **Scaling**                | Limited by JVM memory & connections             | Plan for 100-200 ATMs per server                      |

---

## 📚 Related Documents

- [ATM_CASH_MANAGEMENT_ANALYSIS.md](ATM_CASH_MANAGEMENT_ANALYSIS.md) - Detailed cash management gap analysis
- [ATM_IMPLEMENTATION_STRATEGY_UPDATED.md](ATM_IMPLEMENTATION_STRATEGY_UPDATED.md) - Full implementation strategy
- [ATM_CODE_IMPLEMENTATION_CHECKLIST.md](ATM_CODE_IMPLEMENTATION_CHECKLIST.md) - Phase-by-phase code tasks
- [Contract.md](Contract.md) - System contract specification
- [ATM_FEATURE_EXECUTION_PLAN.md](ATM_FEATURE_EXECUTION_PLAN.md) - Feature-driven execution plan

---

**Questions?** Review the architectural diagrams and session isolation patterns above. The key insight is that ZK framework's session management automatically provides the isolation needed for multi-ATM scenarios—you just need to avoid singleton anti-patterns in your service layer.
