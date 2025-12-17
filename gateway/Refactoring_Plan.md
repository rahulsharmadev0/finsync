# Service Layer Analysis & Refactoring Plan

## 1. Executive Summary

**Goal:** Reduce boilerplate/code volume by **70%+** in `gateway/service` classes without altering business logic.
**Scope:** All Service classes, with specific focus on `AtmTransactionService` (1400+ lines), `CardNetworkClient`, and standard CRUD services (Account, Address, etc.).
**Current State:** High repetition of logging, exception handling blocks, transaction state management, and conditional routing logic.
**Target State:** Lean, focused business logic using AOP, Generics, and Design Patterns (Strategy, Template Method).

---

## 2. Key Findings & Boilerplate Analysis

### A. The "ATM Transaction" Monolith (`AtmTransactionService`)

This single class contains over 1,400 lines. The `withdraw`, `deposit`, and `transfer` methods share ~80% identical structure:

1.  **Session & PIN Validation:** Repeated calls to `atmAuthService`.
2.  **ATM State Validation:** Checks for cash, enabled status.
3.  **Idempotency Wrapper:** Identical lambda structure.
4.  **Routing Logic:** Hardcoded `if (external) { ... } else { ... }` blocks.
5.  **Audit/Transaction State Management:** Manually creating `PENDING` transactions, updating to `APPROVED`/`FAILED` with identical try-catch blocks.
6.  **Response Construction:** Manual DTO building.

### B. The "Issuer Bank" Repeat Offender (`IssuerBankServiceImpl`)

Similar to `AtmTransactionService`, this class (700+ lines) repeats the "receive -> validate -> duplicate check -> execute -> record -> respond" pattern for every inbound gRPC method (Withdraw/Deposit/Transfer/Balance).

- **Duplicate Check:** Identical `if (exists) return ...` block in every method.
- **Error Handling:** Identical `try-catch` constructing error responses.
- **Boilerplate:** Account lookup and status validation repeated 5+ times.

### C. CRUD Boilerplate (`AccountService`, `AddressService`, etc.)

Standard services are filled with:

- **Repetitive Logging:** Every method has entry/exit logs.
- **Null-Check Updates:** `if (dto.getX() != null) entity.setX(...)` repeated for every field.
- **Exception Wrapping:** `orElseThrow(() -> CustomException.toException(...))` is verbose.

### D. gRPC Client Repetition (`CardNetworkClient`)

Every method (Withdraw, Deposit, Balance) has an identical `try-catch` block for `StatusRuntimeException` to log and rethrow `CardNetworkException`.

---

## 3. Refactoring Strategy (The "70% Reduction" Plan)

### Strategy 1: Cross-Cutting Concerns via AOP (Aspect Oriented Programming)

**Reduction Impact:** ~15-20%
**Action:** Remove all manual entry/exit logging.
**Implementation:**

- Create `@Loggable` annotation.
- Aspect automatically logs method entry (args) and exit (return value/time).

```java
// BEFORE
public Account getAccount(String id) {
    log.info("Fetching account: {}", id);
    // ... logic
    log.info("Account found");
    return account;
}

// AFTER
@Loggable
public Account getAccount(String id) {
    return accountRepository.findById(id).orElseThrow(...);
}
```

### Strategy 2: Default Methods & Generic Service

**Reduction Impact:** ~20-25%
**Action:** Abstract common CRUD operations.
**Implementation:**

- `BaseService<Entity, ID, Repository>` to handle `findById`, `exists`, `delete`.
- `EntityUpdater<Entity, DTO>` utility to handle partial updates using reflection or MapStruct.

### Strategy 3: The "Transaction Template" Pattern (Core for ATM)

**Reduction Impact:** ~40-50% (of `AtmTransactionService`)
**Action:** Unify the flow of all ATM transactions.
**Implementation:**

- Abstract the flow: `Validate -> Route -> Execute -> Audit`.
- Use **Strategy Pattern** for `LocalProcessing` vs `ExternalProcessing`.

```java
// Template Method
public <R> R processTransaction(TransactionContext ctx, TransactionStrategy<R> strategy) {
    validateSession(ctx);
    validateAtm(ctx);
    return idempotencyService.execute(ctx, () -> {
         TransactionRecord txn = auditService.createPending(ctx);
         try {
             R result = strategy.execute(ctx);
             auditService.markSuccess(txn);
             return result;
         } catch (Exception e) {
             auditService.markFailed(txn, e);
             throw e;
         }
    });
}
```

### Strategy 4: gRPC Client Template

**Reduction Impact:** ~5-10%
**Action:** Centralize gRPC error handling.
**Implementation:**

- `GrpcExecutor` functional interface to wrap calls.

```java
// BEFORE
try {
    return stub.call(req);
} catch (StatusRuntimeException e) {
    log.error(...);
    throw new CardNetworkException(...);
}

// AFTER
return GrpcClientTemplate.execute("Withdrawal", request, stub::withdraw);
```

---

## 4. Implementation Plan

### Phase 1: Foundation (Cross-Cutting & Utils)

1.  **Create AOP Aspects:** `LoggingAspect`, `PerformanceAspect`.
2.  **Create Exception Handling Utils:** Generic `findByIdOrThrow`.
3.  **Create `GrpcClientTemplate`:** Remove try-catch blocks in `CardNetworkClient`.

### Phase 2: ATM Core Refactoring (The Big Win)

1.  **Extract Strategies:** Create `AtmTransactionHandler` interface.
2.  **Implement Handlers:** `CashWithdrawalHandler`, `FundTransferHandler`.
3.  **Implement Routing:** `TransactionRouter` to select between Local/External handlers.
4.  **Refactor `AtmTransactionService`** to simply delegate to the Template + Router.

### Phase 3: Entity Service Cleanup

1.  **Refactor `AddressService` & `AccountService`:** Apply generic patterns and remove null-check blocks (use `BeanUtils` or similar).

---

## 5. Estimated Lines of Code Reduction

| Component               | Current LoC | Estimated New LoC | Reduction |
| ----------------------- | ----------- | ----------------- | --------- |
| `AtmTransactionService` | ~1440       | ~300              | **~79%**  |
| `IssuerBankServiceImpl` | ~750        | ~200              | **~73%**  |
| `CardNetworkClient`     | ~400        | ~150              | **~62%**  |
| `AccountService`        | ~290        | ~120              | **~58%**  |
| `AddressService`        | ~310        | ~100              | **~67%**  |
| **TOTAL**               | **~3190**   | **~870**          | **~73%**  |

## 6. Verification Plan

### Automated Tests

- **Unit Tests:** Existing Unit tests must pass. Since logic isn't changing, behavior must remain identical.
- **Integration Tests:** The ATM Integration Test Suite (created in previous task) is crucial here. It validates the full flow (Withdraw/Deposit/Transfer).

### Manual Verification

- Deploy to local environment.
- Perform 1 Withdrawal, 1 Deposit, 1 Transfer (Internal & External).
- Verify Logs (AOP should still produce them).
- Verify Database (Transactions recorded correctly).
