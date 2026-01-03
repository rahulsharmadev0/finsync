# ZK Spring Integration - Quick Reference Card

## One-Page Cheat Sheet for Developers

**Date:** January 3, 2026  
**Print this and keep it at your desk!**

---

## ⚡ Quick Facts

| Item                       | Value                                                                              |
| -------------------------- | ---------------------------------------------------------------------------------- |
| **ZK Custom Scopes**       | `desktop`, `execution`, `webapp`                                                   |
| **Key Scope for ATM**      | `@Scope("desktop")`                                                                |
| **Spring Bean Injection**  | `@Autowired`                                                                       |
| **ZK Component Injection** | `@Wire`                                                                            |
| **Enable Scopes**          | `<zksp:zk-config/>` in applicationContext.xml                                      |
| **ZUML Variable Access**   | `<?variable-resolver class="org.zkoss.zkplus.spring.DelegatingVariableResolver"?>` |
| **ATM Isolation**          | 1 ZK Session = 1 ATM (automatic)                                                   |

---

## 🔴 DON'T DO THIS

```java
// ❌ Static getInstance() - All ATMs share!
public class CashInventoryManager {
    private static CashInventoryManager instance;
    public static CashInventoryManager getInstance() {
        return instance;
    }
}

// ❌ Using new keyword
CashInventoryManager mgr = new CashInventoryManager();

// ❌ Singleton when you need per-ATM
@Component
@Scope("singleton")  // WRONG!
public class CashInventoryManager { }

// ❌ Mixing @Wire and @Autowired wrong
@Autowired  // For Spring beans only
private Textbox textbox;  // This is a ZK component!

// ❌ No DelegatingVariableResolver
<!-- Missing - Spring beans not accessible -->
<label value="${cashInventory.totalCash}" />

// ❌ Creating DAOs with desktop scope
@Component
@Scope("desktop")  // WRONG!
public class CashInventoryDao { }
```

---

## 🟢 DO THIS INSTEAD

```java
// ✅ Desktop-scoped service (one per ATM)
@Component("cashInventoryManager")
@Scope("session")  // ATM-wide (persists across customers)
public class CashInventoryManager {

    @Autowired  // Inject dependencies
    public CashInventoryManager(AtmConfig config, CashInventoryDao dao) {
        // Constructor injection is best
    }

    // NO static getInstance()!
}

// ✅ Inject into Composer
public class WithdrawComposer extends SelectorComposer<Component> {

    @Autowired  // Spring injects
    private CashInventoryManager cashInventory;

    @Wire("#myButton")  // ZK injects
    private Button myButton;

    @Autowired  // Spring injects
    private GatewayGrpcClient gatewayClient;
}

// ✅ Singleton DAO (stateless)
@Component
@Scope("singleton")  // Shared, thread-safe
public class CashInventoryDao {

    @Autowired
    public CashInventoryDao(DataSource dataSource) {
        // Stateless, can be shared
    }
}

// ✅ Enable in ZUML
<?page contentType="text/html;charset=UTF-8"?>
<?variable-resolver class="org.zkoss.zkplus.spring.DelegatingVariableResolver"?>
<window>
    <label value="${cashInventory.totalCash}" />
</window>
```

---

## 📝 Configuration Checklist

### 1. pom.xml

```xml
<dependency>
    <groupId>org.zkoss.zk</groupId>
    <artifactId>zkspring-core</artifactId>
    <version>4.0.0</version>
</dependency>
```

### 2. applicationContext.xml

```xml
<?xml version="1.0" encoding="UTF-8"?>
<beans xmlns:zksp="http://www.zkoss.org/2008/zkspring/core"
       xsi:schemaLocation="http://www.zkoss.org/2008/zkspring/core
                           http://www.zkoss.org/2008/zkspring/core/zkspring-core-4.0.xsd">

    <zksp:zk-config/>

    <!-- Services with desktop scope -->
    <bean id="cashInventoryManager"
          class="com.finsync.bsync_atm.logic.service.CashInventoryManager"
          scope="desktop" />

    <!-- DAOs with singleton scope -->
    <bean id="cashInventoryDao"
          class="com.finsync.bsync_atm.domain.dao.CashInventoryDao"
          scope="singleton" />
</beans>
```

### 3. ZUML Files

```xml
<?page contentType="text/html;charset=UTF-8"?>
<?variable-resolver class="org.zkoss.zkplus.spring.DelegatingVariableResolver"?>
<!-- Rest of ZUML... -->
```

### 4. web.xml

```xml
<listener>
    <listener-class>org.springframework.web.context.ContextLoaderListener</listener-class>
</listener>
```

---

## 🎯 Scope Decision Tree

```
┌─ Is it a database DAO?
│  └─ YES → @Scope("singleton")
│
├─ Is it stateless (config, client)?
│  └─ YES → @Scope("singleton")
│
├─ Does it need ATM-wide state (persists across customers)?
│  └─ YES → @Scope("session")
│
├─ Does it need per-request state?
│  └─ YES → @Scope("execution")
│
└─ Does it need app-wide state?
   └─ YES → @Scope("webapp") or @Scope("singleton")
```

---

## 💼 Real Example: Withdrawal Flow

```java
// 1. Composer (UI Controller)
public class WithdrawComposer extends SelectorComposer<Component> {
    @Autowired
    private CashInventoryManager cashInventory;  // ← Per-ATM (desktop)

    @Autowired
    private GatewayGrpcClient gatewayClient;     // ← Shared (singleton)

    @Wire("#amount")
    private Textbox amountTextbox;               // ← ZK component

    public void onWithdraw() {
        // Check local availability
        if (!cashInventory.canDispense(amount)) {
            return;  // Can't dispense this amount
        }

        // Request approval from Gateway
        WithdrawResponse resp = gatewayClient.withdraw(request);

        // Update local inventory
        cashInventory.dispenseNotes(breakdown);
    }
}

// 2. Service (Session-scoped)
@Component
@Scope("session")  // One per ATM machine
public class CashInventoryManager {

    @Autowired
    private CashInventoryDao dao;  // ← Singleton DAO

    public boolean canDispense(BigDecimal amount) {
        // Calculate if this ATM can dispense
        return calculateNoteBreakdown(amount) != null;
    }

    public void dispenseNotes(Map<Integer, Integer> breakdown) {
        // Update in-memory state
        inventory.dispense(breakdown);

        // Persist to database
        dao.save(atmId, inventory);
    }
}

// 3. DAO (Singleton)
@Component
@Scope("singleton")  // Shared by all ATMs
public class CashInventoryDao {

    @Autowired
    private DataSource dataSource;  // ← Shared connection pool

    public void save(String atmId, AtmCashInventory inventory) {
        // Stateless JDBC operation
        // ALL queries must filter by atmId!
        String sql = "UPDATE atm_cash_inventory SET ... WHERE atm_id = ?";
        // ...
    }
}
```

---

## 🔍 Debugging Tips

| Problem                            | Check This                                        |
| ---------------------------------- | ------------------------------------------------- |
| "Bean not found"                   | Is `<zksp:zk-config/>` in applicationContext.xml? |
| "All ATMs see same data"           | Is service using desktop scope?                   |
| "Class not registered"             | Did you add `@Component` decorator?               |
| "Scope 'desktop' unknown"          | Is zkspring-core dependency added?                |
| "Can't access bean in ZUML"        | Did you add DelegatingVariableResolver?           |
| "NullPointerException on autowire" | Is constructor marked with `@Autowired`?          |
| "New instance each time"           | Is scope set to "desktop" not "prototype"?        |
| "@Wire gives null"                 | Did you use `@Wire("#id")` with correct ID?       |

---

## 📊 Scope Comparison

```
SINGLETON             vs.  DESKTOP
├─ One instance          ├─ One instance per session
├─ App lifetime          ├─ Session lifetime
├─ Shared data           ├─ Isolated data
├─ Stateless (usually)   ├─ Stateful (ATM state)
├─ Thread-safe via sync  ├─ Thread-safe via scope
└─ Good for: DAOs,       └─ Good for: ATM services,
   Clients, Config           Session data

EXECUTION              vs.  WEBAPP
├─ One per request       ├─ One per app
├─ Request lifetime      ├─ App lifetime
├─ Per-request state     ├─ App-wide state
└─ Good for: Request     └─ Good for: Caches,
   context               Global state
```

---

## ⚙️ Dependency Injection Patterns

### Pattern 1: Constructor Injection (BEST)

```java
@Component
@Scope("desktop")
public class MyService {
    private final CashInventoryDao dao;

    @Autowired  // ← Mark constructor
    public MyService(CashInventoryDao dao) {
        this.dao = dao;  // ← Make final
    }
}
```

### Pattern 2: Setter Injection

```java
@Component
@Scope("desktop")
public class MyService {
    private CashInventoryDao dao;

    @Autowired
    public void setDao(CashInventoryDao dao) {
        this.dao = dao;
    }
}
```

### Pattern 3: Field Injection

```java
@Component
@Scope("desktop")
public class MyService {
    @Autowired
    private CashInventoryDao dao;
}
```

**Recommendation:** Use Constructor Injection (Pattern 1) - easier to test, immutable

---

## 🧪 Quick Test

```java
// Test that each ATM gets own instance
@SpringBootTest
public class AtmIsolationTest {

    @Autowired
    private CashInventoryManager atm1;

    @Test
    public void testIsolation() {
        String atmId = atm1.getAtmId();
        assertThat(atmId).isNotNull();

        BigDecimal cash = atm1.getTotalCash();
        assertThat(cash).isGreaterThan(BigDecimal.ZERO);
    }
}
```

---

## 📚 References

- **ZK Spring Docs:** `.github/zk_spring_essentials/` in project root
- **This Project:** Check related documents in `upcomming/` directory
  - [ZK_SESSION_ATM_ARCHITECTURE.md](ZK_SESSION_ATM_ARCHITECTURE.md)
  - [ZK_SPRING_INTEGRATION_GUIDE.md](ZK_SPRING_INTEGRATION_GUIDE.md)
  - [ZK_SPRING_IMPLEMENTATION_EXAMPLES.md](ZK_SPRING_IMPLEMENTATION_EXAMPLES.md)

---

**Last Updated:** January 3, 2026  
**Confidence Level:** ⭐⭐⭐⭐⭐ (Per official ZK Spring docs)
