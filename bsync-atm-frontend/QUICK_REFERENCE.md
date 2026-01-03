# Spring Singleton Bean Refactoring - Quick Reference Guide

## What Was Changed

### Problem
Traditional Java singleton pattern with `private static` instances:
```java
public class AtmSessionManager {
    private static AtmSessionManager instance;
    public static synchronized AtmSessionManager getInstance() { ... }
}
```

### Solution
Spring-managed singleton beans with dependency injection:
```java
@Autowired
private AtmSessionManager atmSessionManager;
```

## Files Created

### 1. BeanConfiguration.java
**Location**: `src/main/java/com/finsync/bsync_atm/logic/config/BeanConfiguration.java`

Spring configuration class that defines all singleton beans:
- `atmConfig()` → Creates AtmConfig bean
- `hsmConfig()` → Creates HsmConfig bean
- `hsmService(HsmConfig)` → Creates HsmService with HsmConfig dependency
- `gatewayGrpcClient(AtmConfig)` → Creates GatewayGrpcClient with AtmConfig dependency
- `atmSessionManager()` → Creates AtmSessionManager bean

## Files Modified

### Service Classes (All @Autowired compatible now)
| File | Changes |
|------|---------|
| `AtmConfig.java` | Removed static instance, getInstance() |
| `HsmConfig.java` | Removed static instance, added DisposableBean |
| `HsmService.java` | Constructor injection of HsmConfig |
| `GatewayGrpcClient.java` | Constructor injection of AtmConfig, added DisposableBean |
| `AtmSessionManager.java` | Removed static instance, getInstance() |

### UI Composers (Updated to use @Autowired)
| File | Added Autowired Fields |
|------|------------------------|
| `BaseComposer.java` | atmSessionManager |
| `MainMenuComposer.java` | atmSessionManager, gatewayGrpcClient |
| `BalanceInquiryComposer.java` | atmSessionManager, gatewayGrpcClient |
| `WelcomeComposer.java` | atmSessionManager |
| `VirtualCardLoginComposer.java` | atmConfig, atmSessionManager, gatewayGrpcClient |
| `Footer.java` (macro) | atmSessionManager |

### Configuration
| File | Changes |
|------|---------|
| `applicationContext.xml` | Added component-scan, Spring context namespace |

## How to Complete Remaining Composers

Remaining files that need updates:
- DepositComposer.java
- WithdrawComposer.java
- FundTransferComposer.java
- PinChangeComposer.java
- MiniStatementComposer.java
- ReceiptComposer.java
- SelectLanguageComposer.java

### Quick Update Pattern

**Step 1:** Add imports
```java
import org.springframework.beans.factory.annotation.Autowired;
```

**Step 2:** Add autowired fields (in class body)
```java
@Autowired
private AtmSessionManager atmSessionManager;

@Autowired
private GatewayGrpcClient gatewayGrpcClient;
```

**Step 3:** Replace getInstance() calls
```java
// BEFORE
AtmSessionManager mgr = AtmSessionManager.getInstance();
GatewayGrpcClient client = GatewayGrpcClient.getInstance();

// AFTER
atmSessionManager.method();
gatewayGrpcClient.method();
```

### Using IDE Find & Replace
1. **Find**: `AtmSessionManager\.getInstance\(\)`
2. **Replace**: `atmSessionManager`
3. **Find**: `GatewayGrpcClient\.getInstance\(\)`
4. **Replace**: `gatewayGrpcClient`

## Key Spring Annotations

### @Configuration
Marks a class as a Spring configuration class
```java
@Configuration
public class BeanConfiguration { ... }
```

### @Bean
Defines a bean factory method
```java
@Bean
public AtmConfig atmConfig() {
    return new AtmConfig();
}
```

### @Autowired
Injects a dependency
```java
@Autowired
private AtmSessionManager atmSessionManager;
```

### @Component
Marks a class for automatic detection
```java
@Component
public class Footer extends HtmlMacroComponent { ... }
```

### DisposableBean
Interface for cleanup on application shutdown
```java
public class HsmConfig implements DisposableBean {
    @Override
    public void destroy() {
        // Secure cleanup code
    }
}
```

## Lifecycle Management

### Spring's Advantage
Spring manages bean lifecycle automatically:

**Creation Phase**
1. Class instantiated
2. Dependencies injected
3. Bean is ready

**Shutdown Phase**
1. Spring detects shutdown
2. Calls `destroy()` on DisposableBean instances
3. Application closes cleanly

**Example**: HsmConfig keys are securely wiped on shutdown
```java
@Override
public void destroy() {
    if (masterTransactionDemoKey != null) {
        Arrays.fill(masterTransactionDemoKey, (byte) 0);
    }
}
```

## How Spring Finds Beans

### Component Scanning
In `applicationContext.xml`:
```xml
<context:component-scan base-package="com.finsync.bsync_atm" />
```

This scans all classes in `com.finsync.bsync_atm.*` and sub-packages for:
- `@Configuration` classes
- `@Component` annotated classes
- `@Bean` factory methods

### Dependency Resolution
Spring automatically resolves dependencies by type:
```java
@Autowired
private AtmConfig atmConfig;  // Finds AtmConfig bean

@Autowired
private HsmService hsmService;  // Finds HsmService bean that depends on HsmConfig
```

## Benefits Summary

| Benefit | Explanation |
|---------|-------------|
| **Centralized** | All beans defined in one configuration class |
| **Testable** | Easy to create mocks and test doubles |
| **Flexible** | Easy to swap implementations |
| **Safe** | No synchronization issues with static singletons |
| **Clean** | No getInstance() method calls scattered throughout code |
| **Managed Lifecycle** | Spring handles creation and destruction |
| **Loosely Coupled** | Components don't know how to create dependencies |
| **Type-Safe** | Compile-time checking of @Autowired fields |

## Troubleshooting

### Problem: `NoSuchBeanDefinitionException`
**Cause**: Bean not found in Spring context
**Solution**: Ensure component-scan base package includes the bean class

### Problem: `@Autowired field not injected`
**Cause**: Bean doesn't exist or component not scanned
**Solution**: Check if class has `@Bean`, `@Component`, or is in scanned package

### Problem: Circular dependency
**Cause**: Bean A depends on Bean B, Bean B depends on Bean A
**Solution**: Redesign dependency structure or use @Lazy annotation

## Testing with Spring Beans

### Example Unit Test
```java
@RunWith(SpringRunner.class)
@SpringBootTest
public class AtmSessionManagerTest {
    
    @Autowired
    private AtmSessionManager atmSessionManager;
    
    @Test
    public void testAuthentication() {
        assertNotNull(atmSessionManager);
        // Test code
    }
}
```

### With Mocks
```java
@RunWith(SpringRunner.class)
@SpringBootTest
public class MainMenuComposerTest {
    
    @MockBean
    private GatewayGrpcClient gatewayGrpcClient;
    
    @Autowired
    private MainMenuComposer composer;
    
    @Test
    public void testComposer() {
        // Spring injects mock GatewayGrpcClient
    }
}
```

## Next Actions

1. **Verify Configuration**: Run application and check Spring logs
2. **Complete Remaining Composers**: Update the 7 remaining files
3. **Run Tests**: Ensure all functionality works
4. **Monitor Logs**: Verify DisposableBean.destroy() is called on shutdown
5. **Document**: Update any developer documentation

## References

- Spring Framework Documentation: https://spring.io/projects/spring-framework
- Spring Beans: https://docs.spring.io/spring-framework/docs/current/reference/html/core.html
- DisposableBean: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/beans/factory/DisposableBean.html
- Component Scanning: https://docs.spring.io/spring-framework/docs/current/reference/html/core.html#beans-classpath-scanning
