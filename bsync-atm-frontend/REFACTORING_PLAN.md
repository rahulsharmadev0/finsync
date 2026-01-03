# Spring Singleton Bean Refactoring Plan

## Current State Analysis

### Project Overview
- **Framework**: ZK 10.0.0 + Spring Security 3.1.2 + Java 17
- **Build Tool**: Maven
- **Architecture**: Web application with ZK UI components and Spring Security integration

### Current Singleton Pattern Usage
The following classes use the traditional Java singleton pattern with `private static instance`:

1. **AtmSessionManager** - Manages ATM session state
   - Usage: 11+ occurrences across UI composers
   - Dependencies: None

2. **GatewayGrpcClient** - gRPC client for banking backend
   - Usage: 9+ occurrences
   - Dependencies: `AtmConfig.getInstance()`

3. **HsmService** - PIN encryption service
   - Usage: Needs to be added to composers
   - Dependencies: `HsmConfig.getInstance()`

4. **AtmConfig** - Configuration manager
   - Usage: 2+ occurrences
   - Dependencies: Loads from atm.properties

5. **HsmConfig** - HSM configuration
   - Usage: Accessed by `HsmService.getInstance()`
   - Dependencies: Loads from atm.properties

### UI Composers Using Singletons
- BalanceInquiryComposer
- BaseComposer
- DepositComposer
- FundTransferComposer
- MainMenuComposer
- MiniStatementComposer
- PinChangeComposer
- ReceiptComposer
- VirtualCardLoginComposer
- WithdrawComposer
- Footer (macro)

## Transformation Plan

### Phase 1: Create Spring Configuration Classes
- Create `@Configuration` class to define singleton beans
- Use `@Bean` methods with proper lifecycle management

### Phase 2: Refactor Singleton Classes
Each class will be transformed as follows:
1. Remove `private static instance` field
2. Remove `getInstance()` static method
3. Remove private constructor (make class normal POJO)
4. Add `@Component` or configure via XML bean
5. Add `DisposableBean` for cleanup (HSM)

### Phase 3: Update Dependency Injection
All UI composers will:
1. Add `@Autowired` fields for dependencies
2. Replace `XxxClass.getInstance()` with injected field
3. Use dependency injection in `doAfterCompose()` if needed

### Phase 4: Update Spring Configuration
- Update `applicationContext.xml` with bean definitions
- Configure property placeholders for `atm.properties`
- Add HSM key destruction listener for security

## Benefits of This Refactoring
✓ Spring lifecycle management
✓ Better testability with mocks
✓ Cleaner dependency management
✓ Thread-safe by default via Spring
✓ Easier configuration override for different environments
✓ Proper resource cleanup with `DisposableBean`
✓ Better integration with Spring Security

## Files to be Modified
1. src/main/webapp/WEB-INF/applicationContext.xml
2. src/main/java/com/finsync/bsync_atm/logic/config/AtmConfig.java
3. src/main/java/com/finsync/bsync_atm/logic/config/HsmConfig.java
4. src/main/java/com/finsync/bsync_atm/logic/service/GatewayGrpcClient.java
5. src/main/java/com/finsync/bsync_atm/logic/service/HsmService.java
6. src/main/java/com/finsync/bsync_atm/logic/service/AtmSessionManager.java
7. All UI Composer classes (11 files)
