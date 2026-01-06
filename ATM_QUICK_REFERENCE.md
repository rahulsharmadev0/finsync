# ATM Transaction Flow - Quick Reference Guide

## 🚀 Quick Start for Developers

### Understanding the Flow (30 seconds)

```
Request → Service Layer → Executor Framework → Step Pipeline → Response
           (Validation)    (Orchestration)     (Execution)
```

---

## 📋 Key Classes at a Glance

### Entry Points
- **`AtmGrpcServiceImpl`** - gRPC endpoint (receives ATM requests)
- **`AtmTransactionService`** - Service facade (business logic entry)
- **`AtmAuthService`** - Authentication service (PIN verification)

### Core Framework
- **`SequenceStepExecutor`** - Orchestrates steps in sequence
- **`Step<CTX, T>`** - Interface for each business operation
- **`AtmExecutionContext`** - Carries transaction state
- **`Result<T>`** - Wraps success/failure

### Handler Components
- **`AtmIdempotencyHandler`** - Prevents duplicate processing
- **`AtmTransactionEventHandler`** - Publishes async events

---

## 🔄 How Transactions Work

### For LOCAL Cards (Internal Processing)

```java
// Service delegates to executor
internalWithdrawalExecutor.execute(null, ctx);

// Executor runs this pipeline:
Step 1: AtmAvailabilityStep
        ├─ Check ATM is ONLINE
        └─ No compensation needed

Step 2: InternalWithdrawalStep
        ├─ Debit account via TransactionService
        └─ Compensate: Credit account (refund)

Step 3: AtmCashDispenseStep
        ├─ Command ATM to dispense cash
        └─ Compensate: Return cash to hopper

Step 4: SendTransactionAlertStep
        ├─ Send email notification
        └─ No compensation (non-critical)
```

### For EXTERNAL Cards (Card Network Routing)

```java
// Service delegates to executor
externalWithdrawalExecutor.execute(null, ctx);

// Executor runs this pipeline:
Step 1: AtmAvailabilityStep
        ├─ Check ATM is ONLINE

Step 2: ExternalWithdrawalStep  ← Different!
        ├─ Call CardNetworkClient.processWithdrawal()
        ├─ Route request to issuer bank
        └─ Compensate: Not applicable (remote processing)

Step 3: AtmCashDispenseStep
        ├─ Command ATM to dispense cash

Step 4: SendTransactionAlertStep
        └─ Send notification
```

---

## 🎯 Design Patterns (Quick Reference)

| Pattern | What | Example |
|---------|------|---------|
| **Chain of Responsibility** | Steps execute sequentially | WithdrawalStep → DispenseStep → AlertStep |
| **Strategy** | Different routing logic | InternalWithdrawalStep vs ExternalWithdrawalStep |
| **Template Method** | Standard step structure | All steps implement execute() + compensate() |
| **Decorator** | Add idempotency to executor | IdempotencyHandler wraps executor |
| **Observer** | Async event notifications | Publish TransactionApproved event |
| **Factory** | Create executors | TransactionExecutorConfig creates 12 beans |
| **Saga** | Transaction with rollback | Compensate executed steps on failure |
| **Monad** | Functional error handling | Result.success() / Result.failure() |
| **Facade** | Hide complexity | AtmTransactionService hides executor details |

---

## 🛠️ Adding a New Step

### 1. Create Step Class

```java
@Component
@RequiredArgsConstructor
@Slf4j
public class MyNewStep implements Step<AtmExecutionContext, Void> {
    
    @Override
    public Result<Void> execute(AtmExecutionContext ctx) {
        try {
            String atmId = ctx.getAtmId();
            String data = ctx.get("someData");
            
            // Business logic
            doSomething(atmId, data);
            
            return Result.success(null);
        } catch (Exception e) {
            return Result.failure(e);
        }
    }
    
    @Override
    public Result<Void> compensate(
            AtmExecutionContext ctx, 
            Void outcome, 
            FailureDetail failure) {
        
        // Undo the operation if needed
        undoSomething(ctx.getAtmId());
        
        return Result.success(null);
    }
}
```

### 2. Add to Executor Config

```java
@Configuration
public class TransactionExecutorConfig {
    
    private final MyNewStep myNewStep;  // Inject
    
    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> 
    internalWithdrawalExecutor() {
        return new SequenceStepExecutor<>(List.of(
            atmAvailabilityStep,
            internalWithdrawalStep,
            myNewStep,  // ← Add here
            atmCashDispenseStep,
            sendTransactionAlertStep
        ), eventHandler, idempotencyHandler);
    }
}
```

### 3. Done! ✅
New step is automatically part of the pipeline.

---

## 🐛 Debugging Tips

### Enable Detailed Logging
```properties
logging.level.com.finsync.bankingsystem.gateway.atm=DEBUG
logging.level.com.finsync.bankingsystem.gateway.core.executor=DEBUG
```

### Check Execution Context
```java
// In any step:
Map<String, Object> data = ctx.getAllData();
log.info("Context data: {}", data);
```

### Trace Compensation Flow
```java
@Override
public Result<Void> compensate(
        AtmExecutionContext ctx, 
        Void outcome, 
        FailureDetail failure) {
    
    log.warn("COMPENSATING: {}", getStepName());
    log.warn("Original failure: {}", failure.getMessage());
    
    // Perform undo
    return Result.success(null);
}
```

---

## 🔍 Common Scenarios

### Scenario 1: PIN Verification Fails
```
WithdrawRequest
  ├─ AtmAuthService.validateSessionWithPin()
  │  └─ HsmModule.verifyPIN() → returns false
  └─ Throw AtmException
  
Result: Request rejected before executor
No steps executed, no compensation needed
```

### Scenario 2: Account Has Insufficient Balance
```
WithdrawRequest passes PIN check
  ├─ AtmExecutionContext created
  ├─ internalWithdrawalExecutor.execute()
  │  ├─ Step 1: AtmAvailabilityStep ✅ (passes)
  │  ├─ Step 2: InternalWithdrawalStep ❌ (fails - insufficient balance)
  │  │  └─ Deque contains: [Step 1 outcome]
  │  └─ COMPENSATION triggered
  │     └─ Compensate Step 1 (no-op)
  └─ Return failure response
```

### Scenario 3: Cash Dispense Fails
```
WithdrawRequest
  ├─ Step 1: AtmAvailabilityStep ✅
  ├─ Step 2: InternalWithdrawalStep ✅ (account debited)
  │  └─ Deque: [Step1, Step2]
  ├─ Step 3: AtmCashDispenseStep ❌ (ATM jammed)
  │  └─ COMPENSATION triggered
  │     ├─ Compensate Step 2 ✅ (credit refund)
  │     └─ Compensate Step 1 ✅ (no-op)
  └─ Return error: "Cash dispense failed"

Result: Account refunded automatically!
```

### Scenario 4: Duplicate Request (Idempotency)
```
Request 1: withdraw(amount=1000, key="123")
  ├─ IdempotencyHandler checks cache
  ├─ Cache miss → execute
  ├─ Store result in cache
  └─ Return response
  
Request 2: withdraw(amount=1000, key="123") ← Same key
  ├─ IdempotencyHandler checks cache
  ├─ Cache hit! ✅
  └─ Return cached response immediately

Result: User not charged twice!
```

---

## 📊 Executor Composition

### 12 Executors Created

```
Withdrawal:      Deposit:         Transfer:
├─ Internal      ├─ Internal      ├─ Internal
└─ External      └─ External      └─ External

PIN Change:      Balance Query:   Mini Statement:
├─ Internal      ├─ Internal      ├─ Internal
└─ External      └─ External      └─ External
```

Each follows a similar structure but with different steps.

---

## 🚨 Exception Handling

### Types of Exceptions

1. **Before Executor** (Service Layer)
   ```
   - PIN verification failure
   - Session timeout
   - Card not found
   → Request rejected immediately
   ```

2. **During Execution** (Step Failure)
   ```
   - Account locked
   - Balance insufficient
   - Database unavailable
   → Automatic compensation triggered
   ```

3. **During Compensation** (Rollback Failure)
   ```
   - Refund transaction fails
   - Notification service down
   → Logged, continues with other compensations
   ```

---

## 💾 Context Storage Pattern

### Standard Keys Used

```java
// In service:
ctx.store("accountId", accountId);
ctx.store("amount", amount);
ctx.store("cardNumber", cardNumber);
ctx.store("encryptedPin", encryptedPin);

// In steps:
String accountId = ctx.get("accountId");
BigDecimal amount = ctx.get("amount");

// Store results:
ctx.store("transactionResponse", response);
ctx.store("externalAuditTxnId", txnId);

// Final response:
ctx.response(responseDto);
RESP response = ctx.getResponse();
```

---

## 📈 Performance Characteristics

| Operation | Time | Notes |
|-----------|------|-------|
| PIN verification | ~5-10 ms | HSM module |
| Local withdrawal | ~50-100 ms | Database + business logic |
| External withdrawal | ~500-2000 ms | Card Network call (network latency) |
| Compensation | ~20-50 ms | Reverse operations |
| Idempotency check | <1 ms | Cache lookup |

---

## 🔐 Security Considerations

### PIN Handling
- ✅ Use `char[]` not `String`
- ✅ Wipe after use: `Arrays.fill(pin, '\0')`
- ✅ Use HSM for verification, never store plaintext

### Session Management
- ✅ 180-second timeout (3 minutes)
- ✅ Session token validated before each transaction
- ✅ Encrypted PIN verified via HSM

### Card Network Calls
- ✅ TLS/SSL encryption
- ✅ gRPC mutual authentication
- ✅ Request signing with certificates

---

## 🧪 Testing Tips

### Unit Testing a Step
```java
@Test
public void testMyNewStep() {
    AtmExecutionContext ctx = new AtmExecutionContext(
        "txn-123", "key-456", "ATM-789");
    ctx.store("amount", new BigDecimal("1000"));
    
    Result<Void> result = myNewStep.execute(ctx);
    
    assertTrue(result.isSuccess());
    assertEquals("expected", ctx.get("result"));
}
```

### Integration Testing
```java
@Test
public void testWithdrawalFlow() {
    WithdrawRequestDto request = new WithdrawRequestDto(...);
    WithdrawResponseDto response = service.withdraw(request, "key");
    
    assertTrue(response.getStatus().equals("SUCCESS"));
    assertEquals(expectedAmount, response.getAmount());
}
```

---

## 📚 Related Files

- [ATM_TRANSACTION_FLOW_ANALYSIS.md](ATM_TRANSACTION_FLOW_ANALYSIS.md) - Full deep analysis
- [HSM Module README](hsm-module/README.md) - PIN encryption details
- [Card Network Documentation](gateway/docs/card-network.md) - External routing
- [Database Schema](gateway/docs/schema.md) - Data models

---

## 🤔 Frequently Asked Questions

**Q: How do I add support for a new card network?**  
A: Create new steps (e.g., `NewNetworkWithdrawalStep`) and compose into executors.

**Q: What happens if compensation fails?**  
A: Executor logs error but continues with other compensations. Transaction marked as FAILED with error details.

**Q: How long can a session last?**  
A: 180 seconds (3 minutes). Exceeding this requires re-authentication.

**Q: Can I modify step order at runtime?**  
A: No, order is fixed in `TransactionExecutorConfig`. Create new executor bean if needed.

**Q: What if idempotency cache fails?**  
A: Executor continues without caching. Request may be processed twice (degraded mode).

**Q: How are events published?**  
A: Via Spring's `ApplicationEventPublisher` - async, non-blocking.

---

**Last Updated**: January 6, 2026  
**Version**: 1.0
