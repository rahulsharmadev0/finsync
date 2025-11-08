# ATM Service Refactoring Plan

**Date**: November 8, 2025  
**Purpose**: Clean up duplicate/messy logic and properly integrate Card Network

---

## Problem Statement

Current implementation has duplicate/messy logic across:

1. **`AtmTransactionService`** - Contains old implementation with direct DB calls
2. **`CardNetworkClient`** - Contains Card Network gRPC integration but not used
3. **Disconnect** - ATM transactions don't flow through Card Network as per ATM_FLOW.md

### Current Flow (INCORRECT):
```
ATM → AtmTransactionService → Direct DB Update
```

### Required Flow (per ATM_FLOW.md):
```
ATM → AtmTransactionService → CardNetworkClient → Card Network → Issuer Bank
```

---

## Solution: New Clean AtmTransactionService

I've prepared a new clean implementation that:

✅ **Follows ATM_FLOW.md correctly**  
✅ **Uses CardNetworkClient for all transactions**  
✅ **Removes duplicate logic**  
✅ **Maintains idempotency and session validation**  
✅ **Keeps all existing features**

---

## Key Changes

### 1. **Withdrawal Flow** (New Implementation)

```java
@Transactional
public WithdrawResponse withdraw(WithdrawRequest request, String idempotencyKey) {
    // 1. Validate session
    AtmSession session = atmAuthService.validateSession(request.getSessionToken(), request.getAtmId());

    // 2. Validate ATM
    Atm atm = validateAtmForWithdrawal(request.getAtmId(), request.getAmount());

    // 3. Check idempotency
    IdempotencyRecord existing = checkIdempotency(request.getAtmId(), idempotencyKey, session.getSessionId());
    if (existing != null) {
        return deserializeResponse(existing.getResponse(), WithdrawResponse.class);
    }

    // 4. Get card details
    Card card = cardRepository.findByCardNumber(session.getCardNumber())
            .orElseThrow(() -> new RuntimeException("Card not found"));

    // 5. **NEW: Send to Card Network instead of direct DB update**
    try {
        TransactionResponse networkResponse = cardNetworkClient.processWithdrawal(
                card.getCardNumber(),
                card.getHsmPin(), // Encrypted PIN for HSM
                request.getAmount().doubleValue(),
                request.getAtmId(),
                "INR"
        );

        // 6. If Card Network approves, update locally
        if (networkResponse.getSuccess()) {
            return executeWithdrawalLocally(request, session, atm, card, 
                    idempotencyKey, networkResponse.getTransactionId());
        } else {
            throw new RuntimeException("Withdrawal declined: " + networkResponse.getResponseMessage());
        }

    } catch (CardNetworkClient.CardNetworkException e) {
        markIdempotencyFailed(request.getAtmId(), idempotencyKey, e);
        throw new RuntimeException("Card Network unavailable");
    }
}
```

### 2. **Deposit Flow** (New Implementation)

```java
@Transactional
public DepositResponse deposit(DepositRequest request, String idempotencyKey) {
    // Similar pattern:
    // 1. Validate session
    // 2. Validate ATM
    // 3. Check idempotency
    // 4. Get card
    // 5. **Send to Card Network**
    TransactionResponse networkResponse = cardNetworkClient.processDeposit(...);
    
    // 6. Update locally after approval
    if (networkResponse.getSuccess()) {
        return executeDepositLocally(...);
    }
}
```

### 3. **Transfer Flow** (New Implementation)

```java
@Transactional
public TransferResponse transfer(TransferRequest request, String idempotencyKey) {
    // Similar pattern:
    // 1. Validate session
    // 2. Check idempotency
    // 3. Get sender and receiver accounts
    // 4. **Send to Card Network for inter-bank coordination**
    TransactionResponse networkResponse = cardNetworkClient.processFundTransfer(
            card.getCardNumber(),
            card.getHsmPin(),
            request.getToAccountNumber(),
            recipientBankId, // For inter-bank routing
            request.getAmount().doubleValue(),
            "INR",
            request.getAtmId(),
            request.getRemarks()
    );
    
    // 5. Update both accounts locally after approval
    if (networkResponse.getSuccess()) {
        return executeTransferLocally(...);
    }
}
```

---

## Benefits of New Implementation

### 1. **Correct ATM Flow**
- Transactions properly route through Card Network
- Card Network handles issuer bank routing
- Supports future inter-bank transactions

### 2. **Cleaner Code**
- No duplicate logic
- Single responsibility: orchestrate Card Network calls
- Clear separation: network communication vs local DB updates

### 3. **Better Error Handling**
```java
try {
    TransactionResponse response = cardNetworkClient.processWithdrawal(...);
    // ...
} catch (CardNetworkClient.CardNetworkException e) {
    // Card Network unavailable
    markIdempotencyFailed(...);
    throw new RuntimeException("Card Network unavailable");
}
```

### 4. **Maintains All Features**
✅ Idempotency (dual-layer DB + Redis)  
✅ Session validation  
✅ ATM cash management  
✅ Transaction audit trail  
✅ Concurrency control  
✅ Error handling

### 5. **Network Transaction Tracking**
```java
// Store network transaction reference
Transaction transaction = Transaction.builder()
    .remarks("ATM Withdrawal via Card Network - Network Ref: " + networkTxnId)
    .build();
```

---

## Removed Dependencies

The new implementation **removes** dependency on `CardService` from `AtmTransactionService`:

**Old** (messy):
```java
private final CardService cardService; // Used for PIN change only
private final IdempotencyRedisRepository idempotencyRepository;
private final IdempotencyJdbcRepository idempotencyJdbcRepository;
private final AccountRepository accountRepository;
// ... etc (too many dependencies)
```

**New** (clean):
```java
private final CardNetworkClient cardNetworkClient; // ← Main integration point
private final AtmAuthService atmAuthService;
private final AccountRepository accountRepository;
private final AccountJdbcRepository accountJdbcRepository;
private final TransactionRepository transactionRepository;
private final AtmRepository atmRepository;
private final CardRepository cardRepository;
private final IdempotencyJdbcRepository idempotencyJdbcRepository;
private final IdempotencyRedisRepository idempotencyRepository;
private final ObjectMapper objectMapper;
```

**Note**: PIN change should remain in `CardService` or be moved to a separate `CardPinService`. It doesn't need Card Network integration since it's a local operation.

---

## Implementation Steps

### Step 1: Update AtmTransactionController

**Remove PIN change method** (move to `CardController`):

```java
@PostMapping("/pin-change")
public ResponseEntity<?> changePIN(@RequestBody PinChangeRequest request) {
    // Move this to CardController
    // PIN change is a card management operation, not an ATM transaction
}
```

### Step 2: Replace AtmTransactionService

Replace the entire `AtmTransactionService.java` file with the new clean implementation.

The new file is ready at: `AtmTransactionService.java.backup` (rename to `.new`)

### Step 3: Update AtmAuthService (if needed)

Ensure `AtmAuthService.initAuth()` uses Card Network for card validation:

```java
public AuthInitResponse initAuth(AuthInitRequest request, String certSerial) {
    // Option 1: Call Card Network for validation
    CardValidationResponse networkResponse = cardNetworkClient.validateCard(
            request.getCardNumber(),
            request.getExpiry(),
            request.getCvv(),
            request.getAtmId()
    );
    
    if (!networkResponse.getIsValid()) {
        throw new RuntimeException("Card validation failed: " + networkResponse.getResponseMessage());
    }
    
    // Option 2: Keep current implementation (we are the issuer bank)
    // Direct validation is acceptable since we own the card data
}
```

### Step 4: Test the Integration

1. **Unit Tests**: Test each method with mocked CardNetworkClient
2. **Integration Tests**: Test with actual Card Network gRPC service
3. **End-to-End Tests**: Full ATM flow from card insert to transaction complete

---

## Card Network Integration Points

### Required gRPC Methods (Already Implemented in CardNetworkClient):

1. **`validateCard()`** - Card validation during init auth
2. **`processWithdrawal()`** - Cash withdrawal
3. **`processDeposit()`** - Cash deposit
4. **`processFundTransfer()`** - Fund transfer
5. **`getTransactionStatus()`** - Query transaction status
6. **`routeToIssuerBank()`** - Generic routing for other operations

All these methods are already implemented in `CardNetworkClient.java` ✅

---

## Proto Message Mapping

### Withdrawal Request Mapping:
```java
WithdrawalRequest grpcRequest = WithdrawalRequest.newBuilder()
    .setCardNumber(card.getCardNumber())
    .setEncryptedPin(card.getHsmPin())
    .setAmount(request.getAmount().doubleValue())
    .setAtmId(request.getAtmId())
    .setCurrency("INR")
    .setRequestId(generateRequestId())
    .setTimestamp(Instant.now().toEpochMilli())
    .build();
```

### Withdrawal Response Mapping:
```java
TransactionResponse grpcResponse = cardNetworkStub.processWithdrawal(grpcRequest);

// Map to our DTO
WithdrawResponse response = WithdrawResponse.builder()
    .transactionId(localTxnId)
    .status(grpcResponse.getSuccess() ? "APPROVED" : "DECLINED")
    .amount(request.getAmount())
    .balanceAfter(balanceAfter)
    .message(grpcResponse.getResponseMessage())
    .build();
```

---

## Migration Strategy

### Option 1: Big Bang Replacement (Recommended for Dev)
1. Stop the application
2. Replace `AtmTransactionService.java`
3. Remove PIN change from `AtmTransactionController`
4. Start application
5. Test all ATM operations

### Option 2: Gradual Migration (Recommended for Production)
1. Create `AtmTransactionServiceV2` with new implementation
2. Add feature flag: `atm.use-card-network=false`
3. Route new transactions to V2 when flag is `true`
4. Monitor and compare results
5. Once stable, remove old implementation

### Feature Flag Configuration:
```properties
# application.properties
atm.use-card-network=true  # Enable Card Network integration
```

```java
@ConditionalOnProperty(name = "atm.use-card-network", havingValue = "true")
@Service
public class AtmTransactionServiceV2 implements AtmTransactionService {
    // New implementation
}
```

---

## Testing Checklist

### Unit Tests
- [ ] Test withdrawal with Card Network success
- [ ] Test withdrawal with Card Network failure
- [ ] Test withdrawal with Card Network unavailable
- [ ] Test deposit with Card Network success
- [ ] Test transfer with Card Network success
- [ ] Test idempotency (duplicate requests)
- [ ] Test session validation
- [ ] Test ATM cash management

### Integration Tests
- [ ] Test full withdrawal flow end-to-end
- [ ] Test full deposit flow end-to-end
- [ ] Test full transfer flow end-to-end
- [ ] Test Card Network error scenarios
- [ ] Test network timeout handling
- [ ] Test concurrent transaction handling

### Manual Testing
- [ ] Insert card → validate → PIN → withdraw → success
- [ ] Insert card → validate → PIN → deposit → success
- [ ] Insert card → validate → PIN → transfer → success
- [ ] Test insufficient funds scenario
- [ ] Test card blocked scenario
- [ ] Test ATM out of cash scenario

---

## Rollback Plan

If issues occur after migration:

1. **Immediate**: Restore backup
   ```bash
   cp AtmTransactionService.java.old AtmTransactionService.java
   mvn clean install
   ```

2. **Investigation**: Check logs for Card Network errors
   ```bash
   grep "Card Network" logs/application.log
   ```

3. **Fix Forward**: Update new implementation based on errors

---

## Future Enhancements

Once the new implementation is stable:

1. **Inter-Bank Transfers**: Extend `processFundTransfer` for cross-bank routing
2. **Real-time Notifications**: Notify Card Network of account updates
3. **Transaction Status Polling**: Use `getTransactionStatus` for async operations
4. **HSM Integration**: Replace PIN stubs with actual HSM calls
5. **Network Fallback**: Implement fallback for Card Network unavailability

---

## Summary

**Current State**: ❌ Messy, duplicate logic, doesn't follow ATM flow  
**Target State**: ✅ Clean, Card Network integrated, follows ATM_FLOW.md  

**Key Changes**:
- Use `CardNetworkClient` for all transactions
- Remove direct DB updates from transaction methods
- Update locally only after Card Network approval
- Cleaner code with single responsibility

**Next Steps**:
1. Review this refactoring plan
2. Backup current implementation (done ✅)
3. Apply new implementation
4. Test thoroughly
5. Deploy to dev environment
6. Monitor and iterate

---

**Document Status**: Ready for Implementation  
**Risk Level**: Medium (requires thorough testing)  
**Estimated Effort**: 2-3 hours (implementation + testing)

