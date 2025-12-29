# StepExecutor Framework Refactoring Plan

## Executive Summary

This document outlines the comprehensive plan to refactor the **StepExecutor Framework** from its current location at `com.finsync.bankingsystem.gateway.atm.execution` to a generic, reusable core module at `com.finsync.bankingsystem.gateway.core.executor`.

The primary goal is to create a **domain-agnostic execution framework** that can be utilized across multiple domains:
- ATM Transactions (current)
- Account Operations (future)
- Customer Operations (future)
- Other REST API flows (future)

---

## Current Architecture Analysis

### 1. Package Structure (Current)

```
com.finsync.bankingsystem.gateway.atm.execution/
├── Step.java                    # Core step interface
├── StepExecutor.java           # Executor interface
├── SequenceStepExecutor.java   # Sequential step executor implementation
├── StepExecutorContext.java    # ATM-specific execution context (NEEDS REFACTORING)
├── Result.java                 # Monad-like result wrapper
├── FailureDetail.java          # Failure information holder
├── TransactionExecutorConfig.java  # ATM-specific Spring config
└── steps/                      # ATM-specific step implementations
    ├── AtmAvailabilityStep.java
    ├── InternalWithdrawalStep.java
    ├── ExternalWithdrawalStep.java
    └── ... (22 step implementations)
```

### 2. Component Analysis

#### 2.1 `Step<CTX, T>` Interface - ✅ Already Generic
```java
public interface Step<CTX, T> {
    Result<T> execute(CTX ctx);
    default Result<Void> compensate(CTX ctx, T outcome, FailureDetail failure);
}
```
- **Status**: Already type-parameterized with `CTX` (context type)
- **Action Required**: Move to core package, no changes needed

#### 2.2 `StepExecutor<REQ, RESP>` Interface - ✅ Already Generic
```java
public interface StepExecutor<REQ, RESP> {
    Result<RESP> execute(REQ request, StepExecutorContext ctx);
}
```
- **Status**: Generic except for hardcoded `StepExecutorContext`
- **Action Required**: Make context type-parameterized

#### 2.3 `Result<T>` - ✅ Fully Generic
```java
public final class Result<T> {
    // Success/Failure monad pattern
}
```
- **Status**: Fully generic, domain-agnostic
- **Action Required**: Move to core package

#### 2.4 `FailureDetail` - ✅ Generic
```java
public class FailureDetail {
    private final String code;
    private final String message;
    private final Exception exception;
}
```
- **Status**: Generic failure representation
- **Action Required**: Move to core package

#### 2.5 `StepExecutorContext` - ❌ ATM-SPECIFIC (NEEDS MAJOR REFACTORING)
```java
public class StepExecutorContext {
    private final String txnId;           // ATM-specific
    private final String idempotencyKey;  // ATM-specific
    private final String atmId;           // ATM-specific
    private final Map<String, Object> data;
    private Route route;                  // ATM-specific enum
}
```
- **Status**: Tightly coupled to ATM domain
- **Action Required**: Create abstract generic base + ATM-specific extension

#### 2.6 `SequenceStepExecutor` - ⚠️ Partially Coupled
```java
@Component
public class SequenceStepExecutor<REQ, RESP> implements StepExecutor<REQ, RESP> {
    // Uses TransactionEvents (ATM-specific events)
    // Uses IdempotencyService (could be generic)
}
```
- **Status**: Has ATM-specific event publishing logic
- **Action Required**: Extract event handling to pluggable strategy

---

## Proposed Architecture

### 3. New Package Structure

```
com.finsync.bankingsystem.gateway.core.executor/
├── Step.java                       # Core step interface
├── StepExecutor.java              # Generic executor interface
├── SequenceStepExecutor.java      # Generic sequential executor
├── Result.java                    # Result monad
├── FailureDetail.java             # Failure details
├── ExecutionContext.java          # ⭐ NEW: Generic base context interface
├── BaseExecutionContext.java      # ⭐ NEW: Abstract base implementation
├── ExecutionEventHandler.java     # ⭐ NEW: Pluggable event handling
├── IdempotencyHandler.java        # ⭐ NEW: Pluggable idempotency interface
└── support/
    └── NoOpIdempotencyHandler.java  # Default no-op implementation

com.finsync.bankingsystem.gateway.atm.execution/
├── AtmExecutionContext.java       # ⭐ ATM-specific context (extends BaseExecutionContext)
├── AtmTransactionEventHandler.java # ATM-specific event publisher
├── TransactionExecutorConfig.java # ATM Spring configuration
└── steps/                         # ATM step implementations (unchanged)
    └── ... (all 22 steps)
```

---

## Detailed Design

### 4. Generic ExecutionContext Design

#### 4.1 `ExecutionContext` Interface (Core)
```java
package com.finsync.bankingsystem.gateway.core.executor;

/**
 * Generic execution context interface for the step executor framework.
 * Provides common operations for storing/retrieving data during step execution.
 * 
 * <p>Implementations should extend this interface to add domain-specific context fields.</p>
 * 
 * @see BaseExecutionContext for a base implementation
 */
public interface ExecutionContext {
    
    /**
     * Returns the unique identifier for this execution.
     * Used for logging, tracing, and correlation.
     */
    String getExecutionId();
    
    /**
     * Returns the idempotency key for duplicate detection.
     * Can be null if idempotency is not required.
     */
    String getIdempotencyKey();
    
    /**
     * Store a value in the context's data store.
     * @param key the key to store under
     * @param value the value to store
     */
    void store(String key, Object value);
    
    /**
     * Retrieve a value from the context's data store.
     * @param key the key to retrieve
     * @param <T> the expected type
     * @return the value, or null if not found
     */
    <T> T get(String key);
    
    /**
     * Check if a key exists in the data store.
     */
    boolean hasKey(String key);
    
    /**
     * Store the final response of the execution.
     */
    void setResponse(Object response);
    
    /**
     * Retrieve the final response.
     */
    <T> T getResponse();
}
```

#### 4.2 `BaseExecutionContext` Abstract Class (Core)
```java
package com.finsync.bankingsystem.gateway.core.executor;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Base implementation of ExecutionContext providing common functionality.
 * 
 * <p>Domain-specific contexts should extend this class and add their specific fields.</p>
 * 
 * <p>Example usage for ATM:</p>
 * <pre>
 * public class AtmExecutionContext extends BaseExecutionContext {
 *     private final String atmId;
 *     private Route route;
 *     // ATM-specific methods...
 * }
 * </pre>
 */
public abstract class BaseExecutionContext implements ExecutionContext {
    
    private final String executionId;
    private final String idempotencyKey;
    private final Map<String, Object> dataStore;
    private Object response;
    
    protected BaseExecutionContext(String executionId, String idempotencyKey) {
        this.executionId = Objects.requireNonNull(executionId, "executionId cannot be null");
        this.idempotencyKey = idempotencyKey;
        this.dataStore = new HashMap<>();
    }
    
    @Override
    public String getExecutionId() {
        return executionId;
    }
    
    @Override
    public String getIdempotencyKey() {
        return idempotencyKey;
    }
    
    @Override
    public void store(String key, Object value) {
        dataStore.put(key, value);
    }
    
    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(String key) {
        return (T) dataStore.get(key);
    }
    
    @Override
    public boolean hasKey(String key) {
        return dataStore.containsKey(key);
    }
    
    @Override
    public void setResponse(Object response) {
        this.response = response;
    }
    
    @Override
    @SuppressWarnings("unchecked")
    public <T> T getResponse() {
        return (T) response;
    }
    
    /**
     * Returns an unmodifiable view of all stored data.
     * Useful for debugging and logging.
     */
    public Map<String, Object> getAllData() {
        return Map.copyOf(dataStore);
    }
}
```

#### 4.3 `AtmExecutionContext` (ATM Module) - Domain-Specific Extension
```java
package com.finsync.bankingsystem.gateway.atm.execution;

import com.finsync.bankingsystem.gateway.core.executor.BaseExecutionContext;

/**
 * ATM-specific execution context extending the generic BaseExecutionContext.
 * 
 * <p>Provides ATM-specific fields like atmId and route handling.</p>
 */
public class AtmExecutionContext extends BaseExecutionContext {
    
    private final String atmId;
    private Route route;
    
    public enum Route {
        LOCAL,    // Internal bank processing
        EXTERNAL  // Card network processing
    }
    
    private AtmExecutionContext(String txnId, String idempotencyKey, String atmId) {
        super(txnId, idempotencyKey);
        this.atmId = atmId;
    }
    
    public static AtmExecutionContext of(String txnId, String idempotencyKey, String atmId) {
        return new AtmExecutionContext(txnId, idempotencyKey, atmId);
    }
    
    public String getAtmId() {
        return atmId;
    }
    
    // Legacy method compatibility
    public String atmId() {
        return atmId;
    }
    
    // Legacy method compatibility
    public String txnId() {
        return getExecutionId();
    }
    
    // Legacy method compatibility
    public String idempotencyKey() {
        return getIdempotencyKey();
    }
    
    public void routeTo(Route route) {
        this.route = route;
    }
    
    public boolean routeIs(Route route) {
        return this.route == route;
    }
    
    public Route getRoute() {
        return route;
    }
    
    // Legacy method compatibility - delegates to parent
    public void putData(String key, Object value) {
        store(key, value);
    }
    
    // Legacy method compatibility - delegates to parent
    public <T> T getData(String key) {
        return get(key);
    }
    
    // Legacy method compatibility
    public void response(Object response) {
        setResponse(response);
    }
    
    // Legacy method compatibility
    public <T> T response() {
        return getResponse();
    }
}
```

### 5. Generic StepExecutor and Step Interfaces

#### 5.1 Updated `Step<CTX, T>` Interface
```java
package com.finsync.bankingsystem.gateway.core.executor;

/**
 * Represents a single executable step in a business workflow.
 * 
 * <p>Steps should be:</p>
 * <ul>
 *   <li>Side-effect safe on failure (or compensatable)</li>
 *   <li>Idempotent when possible</li>
 *   <li>Independent of execution order (data passed via context)</li>
 * </ul>
 * 
 * @param <CTX> The type of execution context (must extend ExecutionContext)
 * @param <T> The type of the step's output/outcome
 */
public interface Step<CTX extends ExecutionContext, T> {
    
    /**
     * Execute the business logic for this step.
     * 
     * @param ctx the execution context containing input data and state
     * @return Result wrapping the success outcome or failure
     */
    Result<T> execute(CTX ctx);
    
    /**
     * Compensate (rollback) this step if a downstream failure occurs.
     * Called in reverse order of successful execution.
     * 
     * <p>Default implementation is a no-op. Override for steps with side effects.</p>
     * 
     * @param ctx the execution context
     * @param outcome the successful outcome from execute() to potentially undo
     * @param failure details about the downstream failure that triggered compensation
     * @return Result indicating compensation success/failure
     */
    default Result<Void> compensate(CTX ctx, T outcome, FailureDetail failure) {
        return Result.success(null);
    }
    
    /**
     * Returns a human-readable name for this step.
     * Used in logging and diagnostics.
     */
    default String getStepName() {
        return this.getClass().getSimpleName();
    }
}
```

#### 5.2 Updated `StepExecutor<REQ, RESP, CTX>` Interface
```java
package com.finsync.bankingsystem.gateway.core.executor;

/**
 * Executes a sequence of steps within a given context.
 * 
 * @param <REQ> Request type (can be Void if not needed)
 * @param <RESP> Response type
 * @param <CTX> Execution context type
 */
public interface StepExecutor<REQ, RESP, CTX extends ExecutionContext> {
    
    /**
     * Execute the workflow with the given request and context.
     * 
     * @param request the input request (can be null for Void types)
     * @param ctx the execution context
     * @return Result containing success response or failure
     */
    Result<RESP> execute(REQ request, CTX ctx);
}
```

### 6. Pluggable Event Handling

#### 6.1 `ExecutionEventHandler` Interface
```java
package com.finsync.bankingsystem.gateway.core.executor;

/**
 * Handler for execution lifecycle events.
 * Implementations can publish domain-specific events (e.g., Spring events, metrics).
 */
public interface ExecutionEventHandler<CTX extends ExecutionContext> {
    
    /**
     * Called when execution starts.
     */
    void onExecutionStarted(CTX ctx);
    
    /**
     * Called when execution completes successfully.
     */
    void onExecutionCompleted(CTX ctx);
    
    /**
     * Called when execution fails.
     */
    void onExecutionFailed(CTX ctx, Exception error);
    
    /**
     * Called when compensation begins for a failed execution.
     */
    default void onCompensationStarted(CTX ctx) {}
    
    /**
     * Called when compensation completes.
     */
    default void onCompensationCompleted(CTX ctx) {}
}
```

#### 6.2 `NoOpExecutionEventHandler` (Default)
```java
package com.finsync.bankingsystem.gateway.core.executor.support;

/**
 * Default no-operation event handler.
 * Use when event publishing is not required.
 */
public class NoOpExecutionEventHandler<CTX extends ExecutionContext> 
        implements ExecutionEventHandler<CTX> {
    
    @Override
    public void onExecutionStarted(CTX ctx) { /* no-op */ }
    
    @Override
    public void onExecutionCompleted(CTX ctx) { /* no-op */ }
    
    @Override
    public void onExecutionFailed(CTX ctx, Exception error) { /* no-op */ }
}
```

#### 6.3 `AtmTransactionEventHandler` (ATM-Specific)
```java
package com.finsync.bankingsystem.gateway.atm.execution;

import com.finsync.bankingsystem.gateway.core.executor.ExecutionEventHandler;
import com.finsync.bankingsystem.gateway.feature.transaction.event.TransactionEvents;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AtmTransactionEventHandler implements ExecutionEventHandler<AtmExecutionContext> {
    
    private final ApplicationEventPublisher eventPublisher;
    
    @Override
    public void onExecutionStarted(AtmExecutionContext ctx) {
        eventPublisher.publishEvent(new TransactionEvents.TransactionInitiated(ctx.txnId()));
    }
    
    @Override
    public void onExecutionCompleted(AtmExecutionContext ctx) {
        eventPublisher.publishEvent(new TransactionEvents.TransactionApproved(ctx.txnId()));
    }
    
    @Override
    public void onExecutionFailed(AtmExecutionContext ctx, Exception error) {
        eventPublisher.publishEvent(
            new TransactionEvents.TransactionFailed(ctx.txnId(), error.getMessage()));
    }
}
```

### 7. Pluggable Idempotency Handling

#### 7.1 `IdempotencyHandler` Interface
```java
package com.finsync.bankingsystem.gateway.core.executor;

import java.util.function.Supplier;

/**
 * Handler for idempotent execution of steps.
 * Implementations can provide caching, deduplication logic.
 */
public interface IdempotencyHandler<CTX extends ExecutionContext> {
    
    /**
     * Execute the action with idempotency guarantees.
     * 
     * @param ctx execution context containing idempotency key
     * @param action the action to execute
     * @return result from action or cached result
     */
    <T> Result<T> execute(CTX ctx, Supplier<Result<T>> action);
}
```

#### 7.2 `NoOpIdempotencyHandler` (Default)
```java
package com.finsync.bankingsystem.gateway.core.executor.support;

/**
 * Default pass-through idempotency handler.
 * Simply executes the action without any idempotency checks.
 */
public class NoOpIdempotencyHandler<CTX extends ExecutionContext> 
        implements IdempotencyHandler<CTX> {
    
    @Override
    public <T> Result<T> execute(CTX ctx, Supplier<Result<T>> action) {
        return action.get();
    }
}
```

### 8. Generic SequenceStepExecutor

```java
package com.finsync.bankingsystem.gateway.core.executor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Executes steps sequentially, supporting compensation on failure.
 * 
 * <p>Execution flow:</p>
 * <ol>
 *   <li>onExecutionStarted event</li>
 *   <li>Execute each step in order</li>
 *   <li>On success: onExecutionCompleted event</li>
 *   <li>On failure: compensate executed steps in reverse, then onExecutionFailed</li>
 * </ol>
 * 
 * @param <REQ> Request type
 * @param <RESP> Response type
 * @param <CTX> Execution context type
 */
public class SequenceStepExecutor<REQ, RESP, CTX extends ExecutionContext> 
        implements StepExecutor<REQ, RESP, CTX> {
    
    private final List<Step<CTX, ?>> steps;
    private final ExecutionEventHandler<CTX> eventHandler;
    private final IdempotencyHandler<CTX> idempotencyHandler;
    
    public SequenceStepExecutor(
            List<Step<CTX, ?>> steps,
            ExecutionEventHandler<CTX> eventHandler,
            IdempotencyHandler<CTX> idempotencyHandler) {
        this.steps = steps;
        this.eventHandler = eventHandler;
        this.idempotencyHandler = idempotencyHandler;
    }
    
    /**
     * Convenience constructor with default no-op handlers.
     */
    public SequenceStepExecutor(List<Step<CTX, ?>> steps) {
        this(steps, 
             new NoOpExecutionEventHandler<>(), 
             new NoOpIdempotencyHandler<>());
    }
    
    @Override
    public Result<RESP> execute(REQ request, CTX ctx) {
        return idempotencyHandler.execute(ctx, () -> executeInternal(request, ctx));
    }
    
    private Result<RESP> executeInternal(REQ request, CTX ctx) {
        Deque<StepExecution<?>> executedSteps = new ArrayDeque<>();
        
        eventHandler.onExecutionStarted(ctx);
        
        try {
            for (Step<CTX, ?> step : steps) {
                Result<?> result = step.execute(ctx);
                
                if (result.isFailure()) {
                    throw result.getError()
                        .orElse(new RuntimeException("Unknown step failure in: " + step.getStepName()));
                }
                
                executedSteps.push(new StepExecution<>(step, result.getValue()));
            }
            
            eventHandler.onExecutionCompleted(ctx);
            
            RESP response = ctx.getResponse();
            return Result.success(response);
            
        } catch (Exception ex) {
            compensateExecutedSteps(ctx, executedSteps, ex);
            eventHandler.onExecutionFailed(ctx, ex);
            return Result.failure(ex);
        }
    }
    
    private void compensateExecutedSteps(
            CTX ctx, 
            Deque<StepExecution<?>> executedSteps, 
            Exception originalError) {
        
        FailureDetail failure = FailureDetail.fromException(originalError);
        
        while (!executedSteps.isEmpty()) {
            try {
                StepExecution<?> execution = executedSteps.pop();
                compensateSafely(ctx, execution.step(), execution.outcome(), failure);
            } catch (Exception compensationEx) {
                // Log but continue compensating other steps
                // In production: use proper logging
            }
        }
    }
    
    @SuppressWarnings("unchecked")
    private <T> void compensateSafely(
            CTX ctx, 
            Step<CTX, T> step, 
            Object outcome, 
            FailureDetail failure) {
        step.compensate(ctx, (T) outcome, failure);
    }
    
    private record StepExecution<T>(Step<?, T> step, Object outcome) {}
}
```

---

## Migration Plan

### Phase 1: Create Core Framework (No Breaking Changes)

| Task | Files to Create | Priority |
|------|-----------------|----------|
| 1.1 | Create `core/executor/ExecutionContext.java` | High |
| 1.2 | Create `core/executor/BaseExecutionContext.java` | High |
| 1.3 | Move `Result.java` to `core/executor/` | High |
| 1.4 | Move `FailureDetail.java` to `core/executor/` | High |
| 1.5 | Create `core/executor/Step.java` (updated with CTX bound) | High |
| 1.6 | Create `core/executor/StepExecutor.java` (3-type param version) | High |
| 1.7 | Create `core/executor/ExecutionEventHandler.java` | Medium |
| 1.8 | Create `core/executor/IdempotencyHandler.java` | Medium |
| 1.9 | Create `core/executor/SequenceStepExecutor.java` (generic) | High |
| 1.10 | Create `core/executor/support/NoOpExecutionEventHandler.java` | Low |
| 1.11 | Create `core/executor/support/NoOpIdempotencyHandler.java` | Low |

### Phase 2: ATM Module Adaptation

| Task | Files to Modify/Create | Priority |
|------|------------------------|----------|
| 2.1 | Create `atm/execution/AtmExecutionContext.java` | High |
| 2.2 | Create `atm/execution/AtmTransactionEventHandler.java` | Medium |
| 2.3 | Create `atm/execution/AtmIdempotencyHandler.java` (adapter) | Medium |
| 2.4 | Update `TransactionExecutorConfig.java` - use new types | High |
| 2.5 | Delete old `atm/execution/StepExecutorContext.java` | High |
| 2.6 | Delete old `atm/execution/Step.java` | High |
| 2.7 | Delete old `atm/execution/Result.java` | High |
| 2.8 | Delete old `atm/execution/FailureDetail.java` | High |
| 2.9 | Delete old `atm/execution/StepExecutor.java` | High |
| 2.10 | Delete old `atm/execution/SequenceStepExecutor.java` | High |

### Phase 3: Update All Step Implementations

| Task | Files to Modify | Count |
|------|-----------------|-------|
| 3.1 | Update imports in all 22 step classes | 22 files |
| 3.2 | Update `Step<StepExecutorContext, T>` to `Step<AtmExecutionContext, T>` | 22 files |
| 3.3 | Update method signatures for new context type | 22 files |

### Phase 4: Update Dependent Services

| Task | Files to Modify |
|------|-----------------|
| 4.1 | Update `AtmTransactionService.java` imports and context creation |
| 4.2 | Update `IdempotencyService.java` to use generic types |
| 4.3 | Update test files in `test/java/com/finsync/bankingsystem/gateway/execution/` |

---

## Files Summary

### Files to CREATE in `core/executor/`:
1. `ExecutionContext.java`
2. `BaseExecutionContext.java`
3. `Step.java`
4. `StepExecutor.java`
5. `SequenceStepExecutor.java`
6. `Result.java` (moved)
7. `FailureDetail.java` (moved)
8. `ExecutionEventHandler.java`
9. `IdempotencyHandler.java`
10. `support/NoOpExecutionEventHandler.java`
11. `support/NoOpIdempotencyHandler.java`

### Files to CREATE in `atm/execution/`:
1. `AtmExecutionContext.java`
2. `AtmTransactionEventHandler.java`
3. `AtmIdempotencyHandler.java`

### Files to DELETE from `atm/execution/`:
1. `StepExecutorContext.java`
2. `Step.java`
3. `StepExecutor.java`
4. `SequenceStepExecutor.java`
5. `Result.java`
6. `FailureDetail.java`

### Files to MODIFY:
1. `TransactionExecutorConfig.java`
2. `AtmTransactionService.java`
3. `IdempotencyService.java`
4. All 22 step implementations in `atm/execution/steps/`
5. Test files

---

## Backward Compatibility

### Strategy: Provide Legacy Method Aliases

The `AtmExecutionContext` includes legacy method aliases to minimize changes in existing step implementations:

| Legacy Method | New Method | Notes |
|---------------|------------|-------|
| `txnId()` | `getExecutionId()` | Alias provided |
| `idempotencyKey()` | `getIdempotencyKey()` | Alias provided |
| `atmId()` | `getAtmId()` | Keep as-is |
| `putData(key, value)` | `store(key, value)` | Alias provided |
| `getData(key)` | `get(key)` | Alias provided |
| `response()` | `getResponse()` | Alias provided |
| `response(obj)` | `setResponse(obj)` | Alias provided |

This allows existing step implementations to continue working with minimal changes.

---

## Future Extensibility Examples

### Example: Account Service Context
```java
public class AccountExecutionContext extends BaseExecutionContext {
    private final String accountId;
    private final String customerId;
    
    // Account-specific fields and methods...
}
```

### Example: Customer Onboarding Context
```java
public class OnboardingExecutionContext extends BaseExecutionContext {
    private final String applicationId;
    private final String customerId;
    private OnboardingStage currentStage;
    
    // Onboarding-specific fields and methods...
}
```

---

## Testing Strategy

1. **Unit Tests**: 
   - Test `BaseExecutionContext` data store operations
   - Test `SequenceStepExecutor` with mock steps
   - Test compensation flow

2. **Integration Tests**:
   - Test ATM flow end-to-end with new architecture
   - Verify backward compatibility with existing step implementations

3. **Regression Tests**:
   - Run all existing ATM transaction tests after migration

---

## Risk Mitigation

| Risk | Mitigation |
|------|------------|
| Breaking existing ATM flows | Legacy method aliases, comprehensive testing |
| Import conflicts during migration | Phase approach, update imports systematically |
| Performance regression | No significant logic changes, just structure |
| IDE/compile errors | Clear migration guide, update one module at a time |

---

## Estimated Effort

| Phase | Estimated Time |
|-------|----------------|
| Phase 1: Core Framework | 2-3 hours |
| Phase 2: ATM Adaptation | 1-2 hours |
| Phase 3: Step Updates | 2-3 hours |
| Phase 4: Service Updates | 1-2 hours |
| Testing & Validation | 2-3 hours |
| **Total** | **8-13 hours** |

---

## Conclusion

This refactoring transforms the ATM-specific StepExecutor framework into a **generic, reusable execution engine** suitable for any multi-step business workflow. The key design decisions are:

1. **Type-parameterized context** (`ExecutionContext` interface + `BaseExecutionContext` base class)
2. **Pluggable event handling** (decoupled from Spring events)
3. **Pluggable idempotency** (domain-specific implementations)
4. **Backward compatibility** via legacy method aliases
5. **Clear separation** between core framework and domain-specific extensions

This design enables future use in Account, Customer, and other REST API flows without modification to the core framework.
