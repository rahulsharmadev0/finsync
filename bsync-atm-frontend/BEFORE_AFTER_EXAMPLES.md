# Code Migration Examples: Before vs After

## Example 1: Configuration Class - AtmConfig

### BEFORE (Manual Singleton)
```java
public class AtmConfig {
    
    private static AtmConfig instance;
    private Properties properties;
    
    private AtmConfig() {
        loadProperties();
    }
    
    public static synchronized AtmConfig getInstance() {
        if (instance == null) {
            instance = new AtmConfig();
        }
        return instance;
    }
    
    // ... getters ...
}
```

**Issues**:
- Singleton logic embedded in class
- Thread synchronization required
- Hard to test (can't easily replace getInstance())
- Tight coupling between callers and implementation

### AFTER (Spring Bean)
```java
public class AtmConfig {
    
    private Properties properties;
    
    public AtmConfig() {
        loadProperties();
    }
    
    // ... getters ...
}

// In BeanConfiguration.java
@Configuration
public class BeanConfiguration {
    @Bean
    public AtmConfig atmConfig() {
        return new AtmConfig();
    }
}
```

**Benefits**:
- Spring handles singleton lifecycle
- No synchronization code needed
- Easy to mock for testing
- Loose coupling through dependency injection

---

## Example 2: Service Class - HsmService

### BEFORE (Manual Singleton with Hard Dependency)
```java
public class HsmService {
    
    private static HsmService instance;
    private final HsmConfig hsmConfig;
    
    private HsmService() {
        this.hsmConfig = HsmConfig.getInstance();
    }
    
    public static synchronized HsmService getInstance() {
        if (instance == null) {
            instance = new HsmService();
        }
        return instance;
    }
    
    public String encryptPinForAtmTransaction(char[] pin, String atmId) {
        // ... implementation ...
    }
}
```

**Issues**:
- Both HsmService and HsmConfig are singletons
- HsmService creates HsmConfig via getInstance()
- Dependency is hidden (not obvious from constructor)
- No way to inject a mock HsmConfig for testing
- Hard to understand dependency chain

### AFTER (Spring Constructor Injection)
```java
public class HsmService {
    
    private final HsmConfig hsmConfig;
    
    public HsmService(HsmConfig hsmConfig) {
        this.hsmConfig = hsmConfig;
    }
    
    public String encryptPinForAtmTransaction(char[] pin, String atmId) {
        // ... implementation ...
    }
}

// In BeanConfiguration.java
@Configuration
public class BeanConfiguration {
    
    @Bean
    public HsmConfig hsmConfig() {
        return new HsmConfig();
    }
    
    @Bean
    public HsmService hsmService(HsmConfig hsmConfig) {
        return new HsmService(hsmConfig);  // Spring handles dependency
    }
}
```

**Benefits**:
- Clear dependency in constructor signature
- Spring manages both bean creation and dependency
- Easy to test: `new HsmService(mockHsmConfig)`
- Dependency chain is explicit and visible
- Spring ensures HsmConfig exists before creating HsmService

---

## Example 3: gRPC Client - GatewayGrpcClient

### BEFORE (Manual Singleton with Resource Management Issue)
```java
public class GatewayGrpcClient {

    private static GatewayGrpcClient instance;
    private final ManagedChannel channel;
    private final AtmServiceGrpc.AtmServiceBlockingStub blockingStub;

    private GatewayGrpcClient() {
        AtmConfig config = AtmConfig.getInstance();  // Hard dependency
        this.channel = ManagedChannelBuilder
                .forAddress(config.getGrpcHost(), config.getGrpcPort())
                .usePlaintext()
                .build();
        this.blockingStub = AtmServiceGrpc.newBlockingStub(channel);
    }

    public static synchronized GatewayGrpcClient getInstance() {
        if (instance == null) {
            instance = new GatewayGrpcClient();
        }
        return instance;
    }

    public void shutdown() {
        if (channel != null && !channel.isShutdown()) {
            channel.shutdown();
        }
    }
}
```

**Issues**:
- shutdown() method might not be called
- Resource leak if shutdown() is forgotten
- No automatic cleanup on application shutdown
- gRPC channel stays open indefinitely

### AFTER (Spring DisposableBean with Automatic Cleanup)
```java
public class GatewayGrpcClient implements DisposableBean {

    private final ManagedChannel channel;
    private final AtmServiceGrpc.AtmServiceBlockingStub blockingStub;

    public GatewayGrpcClient(AtmConfig config) {  // Dependency injected
        this.channel = ManagedChannelBuilder
                .forAddress(config.getGrpcHost(), config.getGrpcPort())
                .usePlaintext()
                .build();
        this.blockingStub = AtmServiceGrpc.newBlockingStub(channel);
    }

    @Override
    public void destroy() {  // Called automatically by Spring
        if (channel != null && !channel.isShutdown()) {
            channel.shutdown();
        }
    }
}

// In BeanConfiguration.java
@Configuration
public class BeanConfiguration {
    
    @Bean
    public GatewayGrpcClient gatewayGrpcClient(AtmConfig atmConfig) {
        return new GatewayGrpcClient(atmConfig);
    }
}
```

**Benefits**:
- Spring automatically calls destroy() on shutdown
- No risk of resource leak
- No manual shutdown() calls needed
- Clean, declarative resource management
- gRPC channel properly closed on application stop

---

## Example 4: UI Composer - MainMenuComposer

### BEFORE (getInstance() Scattered Throughout)
```java
public class MainMenuComposer extends SelectorComposer<Component> {
    
    @Wire
    private Label welcomeLabel;
    
    @Override
    public void doAfterCompose(Component comp) throws Exception {
        super.doAfterCompose(comp);
        
        // getInstance() calls embedded in business logic
        AtmSessionManager sessionManager = AtmSessionManager.getInstance();
        
        if (!sessionManager.isAuthenticated()) {
            Executions.sendRedirect("virtual-card-login.zul");
            return;
        }
        
        AuthInitResponse authResponse = sessionManager.getAuthResponse();
        // ... more code ...
    }
    
    @Listen("onClick = #showBalanceBtn")
    public void onShowBalance(Event event) {
        AtmSessionManager sessionManager = AtmSessionManager.getInstance();
        Double cachedBalance = sessionManager.getCachedBalance();
        // ... more code ...
    }
    
    private void performLogout() {
        AtmSessionManager sessionManager = AtmSessionManager.getInstance();
        GatewayGrpcClient client = GatewayGrpcClient.getInstance();
        // ... more code ...
    }
}
```

**Issues**:
- getInstance() calls scattered throughout the class
- Hard to see what dependencies the class needs
- Difficult to test (can't inject mocks)
- Service locator anti-pattern
- Business logic coupled to singleton pattern

### AFTER (Spring @Autowired)
```java
public class MainMenuComposer extends SelectorComposer<Component> {
    
    @Wire
    private Label welcomeLabel;
    
    // Dependencies declared at class level
    @Autowired
    private AtmSessionManager atmSessionManager;
    
    @Autowired
    private GatewayGrpcClient gatewayGrpcClient;
    
    @Override
    public void doAfterCompose(Component comp) throws Exception {
        super.doAfterCompose(comp);
        
        // Use injected field directly
        if (!atmSessionManager.isAuthenticated()) {
            Executions.sendRedirect("virtual-card-login.zul");
            return;
        }
        
        AuthInitResponse authResponse = atmSessionManager.getAuthResponse();
        // ... more code ...
    }
    
    @Listen("onClick = #showBalanceBtn")
    public void onShowBalance(Event event) {
        Double cachedBalance = atmSessionManager.getCachedBalance();
        // ... more code ...
    }
    
    private void performLogout() {
        String token = atmSessionManager.getSessionToken();
        EndSessionRequest request = EndSessionRequest.newBuilder()
                .setSessionToken(token)
                .build();
        gatewayGrpcClient.endSession(request);
        
        atmSessionManager.clearSession();
        Executions.sendRedirect("select-language.zul");
    }
}
```

**Benefits**:
- Dependencies visible at top of class
- No getInstance() calls in business logic
- Easy to test: create composer with mock dependencies
- Clear what this class needs to function
- Dependency Injection pattern (proper design)

---

## Example 5: HSM Config with Secure Cleanup

### BEFORE (Manual Singleton, No Cleanup)
```java
public class HsmConfig {
    
    private static HsmConfig instance;
    private byte[] masterTransactionDemoKey;
    
    private HsmConfig() {
        // ... load key ...
        this.masterTransactionDemoKey = HsmModule.decodeKey(transactionKeyBase64);
    }
    
    public static synchronized HsmConfig getInstance() {
        if (instance == null) {
            instance = new HsmConfig();
        }
        return instance;
    }
    
    public byte[] getMasterTransactionDemoKey() {
        return masterTransactionDemoKey;
    }
    
    public void destroy() {
        // This method exists but is NEVER CALLED automatically
        if (masterTransactionDemoKey != null) {
            Arrays.fill(masterTransactionDemoKey, (byte) 0);
        }
    }
}
```

**Issues**:
- destroy() method is optional and might be forgotten
- Keys stay in memory until app crashes
- Security vulnerability: sensitive data not wiped
- Developer must remember to call destroy() manually
- No guarantee cleanup happens

### AFTER (Spring DisposableBean, Automatic Cleanup)
```java
public class HsmConfig implements DisposableBean {
    
    private byte[] masterTransactionDemoKey;
    
    public HsmConfig() {
        // ... load key ...
        this.masterTransactionDemoKey = HsmModule.decodeKey(transactionKeyBase64);
    }
    
    public byte[] getMasterTransactionDemoKey() {
        return masterTransactionDemoKey;
    }
    
    @Override
    public void destroy() {
        // GUARANTEED to be called by Spring on application shutdown
        log.info("Wiping HSM keys from memory");
        if (masterTransactionDemoKey != null) {
            Arrays.fill(masterTransactionDemoKey, (byte) 0);
        }
    }
}

// In BeanConfiguration.java
@Configuration
public class BeanConfiguration {
    @Bean
    public HsmConfig hsmConfig() {
        return new HsmConfig();
    }
}
```

**Benefits**:
- Spring GUARANTEES destroy() is called on shutdown
- No need to remember manual cleanup
- Sensitive key material is securely wiped
- Professional resource management
- Better security posture
- Logs cleanup for audit trail

**Lifecycle**:
1. Application starts
2. Spring creates HsmConfig bean → key loaded into memory
3. Application runs → HSM operations use key
4. JVM receives shutdown signal
5. Spring detects shutdown
6. Spring calls destroy() → keys wiped from memory
7. Application exits cleanly

---

## Example 6: Test Case Comparison

### BEFORE (Testing is Difficult)
```java
@Test
public void testMainMenuComposer() {
    // IMPOSSIBLE to inject mock AtmSessionManager
    // IMPOSSIBLE to inject mock GatewayGrpcClient
    // Must use real singletons (not isolated testing)
    MainMenuComposer composer = new MainMenuComposer();
    // Test with real dependencies...
    // Can't control AtmSessionManager behavior
}
```

**Issues**:
- Can't test in isolation
- Must use real singletons
- Can't mock dependencies
- Test pollution (tests affect each other)
- Can't test error cases easily

### AFTER (Testing is Easy)
```java
@RunWith(SpringRunner.class)
@SpringBootTest
public class MainMenuComposerTest {
    
    @MockBean  // Spring creates a mock
    private AtmSessionManager mockSessionManager;
    
    @MockBean  // Spring creates a mock
    private GatewayGrpcClient mockClient;
    
    @Autowired
    private MainMenuComposer composer;  // Receives mocks
    
    @Test
    public void testAuthentication() {
        // Mock the behavior
        when(mockSessionManager.isAuthenticated()).thenReturn(false);
        
        // Composer gets mock dependencies
        composer.doAfterCompose(component);
        
        // Verify behavior
        verify(mockSessionManager).isAuthenticated();
    }
    
    @Test
    public void testLogout() {
        when(mockSessionManager.getSessionToken()).thenReturn("token123");
        
        composer.performLogout();
        
        verify(mockClient).endSession(any());
        verify(mockSessionManager).clearSession();
    }
}
```

**Benefits**:
- Test composer in isolation with mocks
- Control dependency behavior in tests
- Test all code paths (including error cases)
- No test pollution
- Fast tests (mocks instead of real I/O)
- Clear what each test validates

---

## Summary Table

| Aspect | Before (Manual Singleton) | After (Spring Bean) |
|--------|---------------------------|-------------------|
| **Instantiation** | Class manages its own instance | Spring container |
| **Synchronization** | `synchronized` keyword needed | Spring handles it |
| **Dependencies** | Hidden (via getInstance()) | Explicit (constructor/field) |
| **Testing** | Very difficult | Easy with mocks |
| **Resource Cleanup** | Manual destroy() calls | Automatic DisposableBean |
| **Decoupling** | Tightly coupled | Loosely coupled |
| **Configuration** | Hard-coded in class | Configurable beans |
| **Scalability** | Limited | Flexible |
| **Best Practices** | Anti-pattern (service locator) | Industry standard (DI) |
