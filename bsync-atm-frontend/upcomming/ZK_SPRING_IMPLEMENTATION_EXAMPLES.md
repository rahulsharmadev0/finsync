# ZK Spring Implementation Examples
## Proper Usage per ZK Spring Documentation

**Date:** January 3, 2026  
**Reference:** ZK Spring Essentials  
**Audience:** Frontend Developers, Team Lead

---

## ✅ Proper Pattern 1: Desktop-Scoped Service with Spring Injection

### ❌ WRONG: Singleton with Static getInstance()

```java
// DON'T DO THIS
public class CashInventoryManager {
    private static CashInventoryManager instance;
    
    // Problem: All ATMs share same instance
    public static CashInventoryManager getInstance() {
        if (instance == null) {
            instance = new CashInventoryManager();
        }
        return instance;
    }
}

// Usage (WRONG)
CashInventoryManager mgr = CashInventoryManager.getInstance();
```

### ✅ CORRECT: ZK Desktop-Scoped Spring Bean

```java
/**
 * Manages LOCAL ATM cash inventory.
 * 
 * ✅ Design: Spring Component with ZK Desktop Scope
 * - One instance per ZK Session (= per ATM)
 * - Automatically created and cleaned up by Spring
 * - Thread-safe via desktop scope isolation
 */
@Component("cashInventoryManager")
@Scope("desktop")  // KEY: ZK custom scope
public class CashInventoryManager {
    
    private static final Logger log = LoggerFactory.getLogger(
        CashInventoryManager.class);
    
    // Dependencies injected by Spring
    private final AtmConfig atmConfig;
    private final CashInventoryDao inventoryDao;
    
    // ATM-specific state (loaded on init)
    private String atmId;
    private AtmCashInventory inventory;
    
    /**
     * Constructor - Invoked by Spring once per ATM session.
     * All parameters are autowired.
     */
    @Autowired
    public CashInventoryManager(
            AtmConfig atmConfig,
            CashInventoryDao inventoryDao) {
        
        this.atmConfig = atmConfig;
        this.inventoryDao = inventoryDao;
        initialize();
    }
    
    /**
     * Initialize - Called by Spring after construction.
     * Loads ATM ID and inventory from database.
     */
    private void initialize() {
        this.atmId = atmConfig.getAtmId();
        log.info("✅ Initializing CashInventoryManager for ATM: {}", atmId);
        
        Optional<AtmCashInventory> opt = inventoryDao.findByAtmId(atmId);
        this.inventory = opt.isPresent() ? 
            opt.get() : initializeDefaultInventory();
    }
    
    // Public methods...
    public String getAtmId() { return atmId; }
    public BigDecimal getTotalCash() { /* ... */ }
    public boolean canDispense(BigDecimal amount) { /* ... */ }
    
    // NO static getInstance() method!
}
```

### Usage in Composer

```java
/**
 * Withdrawal Page Composer.
 * 
 * ✅ Spring injects the desktop-scoped CashInventoryManager
 */
public class WithdrawComposer extends SelectorComposer<Component> {
    
    // Spring automatically injects the bean for this ATM's session
    @Autowired
    private CashInventoryManager cashInventory;
    
    @Override
    public void doAfterCompose(Component comp) throws Exception {
        super.doAfterCompose(comp);
        
        String atmId = cashInventory.getAtmId();  // ✅ This ATM's instance
        log.info("✅ Initialized for ATM: {}", atmId);
    }
    
    @Listen("onClick=#withdrawBtn")
    public void onWithdraw() {
        // ✅ cashInventory is THIS ATM's instance only
        if (!cashInventory.canDispense(amount)) {
            showError("Cannot dispense exact amount");
            return;
        }
        
        // Use it...
        cashInventory.dispenseNotes(breakdown);
    }
}
```

---

## ✅ Proper Pattern 2: Mixing ZK Components and Spring Beans

### ZK Component Injection with @Wire

```java
public class MyComposer extends SelectorComposer<Component> {
    
    // ✅ ZK Component injection - get ZK components from view
    @Wire("#myButton")
    private Button myButton;
    
    @Wire("#myLabel")
    private Label myLabel;
    
    @Wire
    private Window mainWindow;  // Auto-wired by id "mainWindow"
}
```

### Spring Bean Injection with @Autowired

```java
public class MyComposer extends SelectorComposer<Component> {
    
    // ✅ Spring Bean injection - get managed beans from Spring context
    @Autowired
    private CashInventoryManager cashInventory;
    
    @Autowired
    private GatewayGrpcClient gatewayClient;
    
    @Autowired
    private AtmSessionManager sessionManager;
}
```

### Combined Usage

```java
/**
 * PROPER PATTERN: Mix ZK and Spring injection.
 */
public class WithdrawComposer extends SelectorComposer<Component> {
    
    // ========== SPRING BEANS (via @Autowired) ==========
    @Autowired
    private CashInventoryManager cashInventory;  // Desktop-scoped
    
    @Autowired
    private GatewayGrpcClient gatewayClient;     // Singleton
    
    @Autowired
    private AtmSessionManager sessionManager;    // Desktop-scoped
    
    // ========== ZK COMPONENTS (via @Wire) ==========
    @Wire("#withdrawAmount")
    private Textbox amountInput;
    
    @Wire("#confirmBtn")
    private Button confirmButton;
    
    @Wire("#statusLabel")
    private Label statusLabel;
    
    // ========== LIFECYCLE ==========
    @Override
    public void doAfterCompose(Component comp) throws Exception {
        super.doAfterCompose(comp);
        
        // Spring beans are ready
        log.info("ATM: {}", cashInventory.getAtmId());
        
        // ZK components are ready
        confirmButton.addEventListener("onClick", this::onWithdraw);
    }
    
    // ========== EVENT HANDLERS ==========
    private void onWithdraw(Event event) {
        String atmId = cashInventory.getAtmId();  // Spring bean
        String amount = amountInput.getValue();    // ZK component
        
        // Use both!
        if (cashInventory.canDispense(new BigDecimal(amount))) {
            statusLabel.setValue("✅ Can dispense");
        }
    }
}
```

---

## ✅ Proper Pattern 3: ZUML with DelegatingVariableResolver

### Enable Spring Variable Resolution

```xml
<?page title="My Page" contentType="text/html;charset=UTF-8"?>
<?variable-resolver class="org.zkoss.zkplus.spring.DelegatingVariableResolver"?>

<window title="Example" border="normal">
    <!-- Now you can access Spring beans via ${beanName} -->
    <!-- Composer's @Autowired beans are automatically available -->
</window>
```

### Access Spring Beans in ZUML

```xml
<?page contentType="text/html;charset=UTF-8"?>
<?variable-resolver class="org.zkoss.zkplus.spring.DelegatingVariableResolver"?>

<window title="ATM Status" apply="com.finsync.bsync_atm.ui.pages.StatusComposer">
    
    <!-- Access Spring bean properties via EL -->
    <label value="ATM ID: ${cashInventory.atmId}" />
    <label value="Total Cash: ₹${cashInventory.totalCash}" />
    
    <!-- Iterate over collections from Spring beans -->
    <grid>
        <rows>
            <row forEach="${cashInventory.inventory.cassettes}">
                <label value="₹${each.denomination}" />
                <label value="${each.noteCount} notes" />
            </row>
        </rows>
    </grid>
    
    <!-- Bind form fields to Spring beans -->
    <groupbox title="Low Cash Alerts">
        <listbox rows="5">
            <listitem forEach="${cashInventory.lowCassettes}">
                <listcell label="₹${each.denomination}" />
                <listcell label="${each.noteCount} notes" />
                <listcell label="Threshold: ${each.minThreshold}" />
            </listitem>
        </listbox>
    </groupbox>
</window>
```

---

## ✅ Proper Pattern 4: Multi-ATM Isolation Verification

### Scenario: Two ATMs Running Simultaneously

**ATM-001's Session:**
```java
// Session-A thread
@Autowired
private CashInventoryManager cashInventory;  // Gets instance for ATM-001

String atmId = cashInventory.getAtmId();     // Returns "ATM2001001"
cashInventory.dispenseNotes(breakdown);      // Updates ATM-001's inventory
```

**ATM-002's Session (different thread):**
```java
// Session-B thread
@Autowired
private CashInventoryManager cashInventory;  // Gets DIFFERENT instance for ATM-002

String atmId = cashInventory.getAtmId();     // Returns "ATM2001002"
cashInventory.dispenseNotes(breakdown);      // Updates ATM-002's inventory (NOT ATM-001's)
```

**Result:**
- ✅ Each ATM's cashInventory is isolated
- ✅ No data leakage between ATMs
- ✅ Spring framework handles scoping automatically
- ✅ Thread-safe by design

---

## ✅ Proper Pattern 5: Service-to-Service Injection

### Service Depending on Another Service

```java
/**
 * AtmStateMachine - Manages ATM operational state.
 * 
 * May depend on CashInventoryManager to get current status.
 */
@Component
@Scope("desktop")
public class AtmStateMachine {
    
    // Inject desktop-scoped service
    @Autowired
    private CashInventoryManager cashInventory;
    
    /**
     * Get ATM operational state.
     * Can check cash status from CashInventoryManager.
     */
    public AtmState getState() {
        if (cashInventory.getTotalCash().compareTo(BigDecimal.ZERO) == 0) {
            return AtmState.OUT_OF_SERVICE;
        }
        return AtmState.OPERATIONAL;
    }
}

// Usage in Composer
public class MainMenuComposer extends SelectorComposer<Component> {
    
    @Autowired
    private AtmStateMachine stateMachine;
    
    @Override
    public void doAfterCompose(Component comp) throws Exception {
        super.doAfterCompose(comp);
        
        // Get state - which internally uses CashInventoryManager
        AtmState state = stateMachine.getState();
    }
}
```

---

## ✅ Proper Pattern 6: DAO Injection in Services

### Stateless DAO Injected into Scoped Service

```java
/**
 * CashInventoryManager - Uses DAOs for persistence.
 * 
 * DAOs are singleton (stateless, thread-safe).
 * CashInventoryManager is desktop-scoped (per-ATM).
 */
@Component
@Scope("desktop")
public class CashInventoryManager {
    
    // Inject singleton DAO
    @Autowired
    private CashInventoryDao inventoryDao;
    
    @Autowired
    private CassetteTransactionDao transactionDao;
    
    /**
     * Dispense notes - persist via DAO.
     */
    public void dispenseNotes(Map<Integer, Integer> breakdown) {
        // Update in-memory state
        inventory.dispense(breakdown);
        
        // Persist to database via singleton DAO
        // Safe because DAO is stateless
        inventoryDao.save(atmId, inventory);
        
        // Log transaction
        transactionDao.save(tx);
    }
}
```

**Key Points:**
- ✅ DAOs are Singleton (stateless)
- ✅ CashInventoryManager is Desktop-scoped (per-ATM)
- ✅ Mix is safe because DAO has no state
- ✅ All database operations filtered by `atmId`

---

## ✅ Proper Pattern 7: Lazy Initialization

### Use ObjectProvider for Optional Dependencies

```java
/**
 * Service that may or may not need a dependency.
 */
@Component
@Scope("desktop")
public class CashInventoryManager {
    
    // Optional dependency - lazily loaded
    @Autowired(required = false)
    private NotificationService notificationService;
    
    public void dispenseNotes(Map<Integer, Integer> breakdown) {
        // ...
        
        // Only notify if service is available
        if (notificationService != null) {
            notificationService.notifyDispense(atmId, amount);
        }
    }
}
```

---

## ✅ Proper Pattern 8: Constructor vs Field Injection

### Constructor Injection (PREFERRED)

```java
/**
 * Constructor injection - better for testing and immutability.
 */
@Component
@Scope("desktop")
public class CashInventoryManager {
    
    private final AtmConfig atmConfig;
    private final CashInventoryDao inventoryDao;
    
    @Autowired  // Annotate constructor
    public CashInventoryManager(
            AtmConfig atmConfig,
            CashInventoryDao inventoryDao) {
        this.atmConfig = atmConfig;
        this.inventoryDao = inventoryDao;
    }
}
```

### Field Injection (OK for Simple Cases)

```java
/**
 * Field injection - simpler but less testable.
 */
@Component
@Scope("desktop")
public class CashInventoryManager {
    
    @Autowired
    private AtmConfig atmConfig;
    
    @Autowired
    private CashInventoryDao inventoryDao;
}
```

---

## 🚫 Common Mistakes to Avoid

### ❌ Mistake 1: Static getInstance() in Desktop-Scoped Bean

```java
// WRONG - Defeats the purpose of scoping
@Component
@Scope("desktop")
public class CashInventoryManager {
    
    private static CashInventoryManager instance;  // ❌ NO!
    
    public static CashInventoryManager getInstance() {  // ❌ NO!
        return instance;
    }
}
```

**Fix:** Remove static method, use `@Autowired` injection instead.

---

### ❌ Mistake 2: Creating Instances with `new` Keyword

```java
// WRONG - Bypasses Spring container
public class WithdrawComposer extends SelectorComposer<Component> {
    
    @Override
    public void doAfterCompose(Component comp) throws Exception {
        super.doAfterCompose(comp);
        
        CashInventoryManager mgr = new CashInventoryManager();  // ❌ NO!
    }
}
```

**Fix:** Use `@Autowired` to let Spring manage the bean.

---

### ❌ Mistake 3: Wrong Scope for Shared Resources

```java
// WRONG - DataSource should be singleton
@Component
@Scope("desktop")  // ❌ WRONG SCOPE
public class CashInventoryDao {
    
    @Autowired
    private DataSource dataSource;  // Should be singleton!
}
```

**Fix:**
```java
// CORRECT
@Component
@Scope("singleton")  // ✅ RIGHT SCOPE
public class CashInventoryDao {
    
    @Autowired
    private DataSource dataSource;
}
```

---

### ❌ Mistake 4: Missing `@Autowired` Constructor

```java
// WRONG - Spring doesn't know how to inject
@Component
@Scope("desktop")
public class CashInventoryManager {
    
    private final CashInventoryDao dao;
    
    // NO @Autowired - Spring skips this!
    public CashInventoryManager(CashInventoryDao dao) {
        this.dao = dao;
    }
}
```

**Fix:** Add `@Autowired` to constructor.

```java
// CORRECT
@Component
@Scope("desktop")
public class CashInventoryManager {
    
    private final CashInventoryDao dao;
    
    @Autowired  // ✅ Tell Spring to use this
    public CashInventoryManager(CashInventoryDao dao) {
        this.dao = dao;
    }
}
```

---

### ❌ Mistake 5: Forgetting DelegatingVariableResolver in ZUML

```xml
<!-- WRONG - Can't access Spring beans -->
<?page title="My Page" contentType="text/html;charset=UTF-8"?>
<!-- Missing variable resolver! -->

<window>
    <!-- This won't work -->
    <label value="${cashInventory.totalCash}" />
</window>
```

**Fix:** Add variable resolver declaration.

```xml
<!-- CORRECT -->
<?page title="My Page" contentType="text/html;charset=UTF-8"?>
<?variable-resolver class="org.zkoss.zkplus.spring.DelegatingVariableResolver"?>

<window>
    <!-- Now this works -->
    <label value="${cashInventory.totalCash}" />
</window>
```

---

## 🧪 Testing Desktop-Scoped Beans

### Unit Test with Spring Test Framework

```java
/**
 * Test CashInventoryManager in isolation.
 */
@SpringBootTest
@RunWith(SpringRunner.class)
public class CashInventoryManagerTest {
    
    @Autowired
    private CashInventoryManager cashInventory;
    
    @Test
    public void testCanDispense() {
        // This gets injected by Spring
        assertTrue(cashInventory.canDispense(new BigDecimal("1000")));
    }
}
```

### Multi-Session Integration Test

```java
/**
 * Test isolation between two ATM sessions.
 */
@SpringBootTest
public class MultiAtmIntegrationTest {
    
    @Autowired
    private ApplicationContext context;
    
    @Test
    public void testAtmIsolation() {
        // Create two separate desktop scopes
        // (In real scenario, these are separate ZK sessions)
        
        // ATM-001 session
        CashInventoryManager atm1 = context.getBean(CashInventoryManager.class);
        String atmId1 = atm1.getAtmId();
        
        // ATM-002 session (would be different in real ZK scenario)
        // For unit test, we'd mock the session context
        
        assertEquals("ATM2001001", atmId1);
        assertNotNull(atm1.getTotalCash());
    }
}
```

---

## ✅ Verification Checklist

- [ ] `@Component` on service class
- [ ] `@Scope("desktop")` on ATM-specific services
- [ ] `@Scope("singleton")` on DAOs and config
- [ ] `@Autowired` on constructor or fields
- [ ] NO `static getInstance()` method
- [ ] NO `new` keyword for Spring beans
- [ ] `@Wire` for ZK components, `@Autowired` for Spring beans
- [ ] `DelegatingVariableResolver` in ZUML files
- [ ] `<zksp:zk-config/>` in applicationContext.xml
- [ ] Dependency injection flows from top (Composers) to bottom (DAOs)

---

**All examples follow ZK Spring Essentials documentation for proper integration.**
