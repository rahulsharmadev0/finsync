# ATM gRPC Service Migration Analysis & Implementation Plan

## Executive Summary

The new `atm_service.proto` introduces a **completely different authentication and transaction flow** compared to the current implementation. This document analyzes the differences and provides a detailed implementation plan.

---

## 🔍 Current Flow vs New Flow Comparison

### **Current Flow (Old Implementation)**
```
1. ATM → InitAuth(card details) → Returns card/account info with "PENDING_PIN" status
2. ATM → VerifyPin(card + pin) → Returns session_token
3. ATM → Withdraw/Deposit/Transfer(session_token, atmId, amount) → Transaction executed
4. ATM → EndSession(session_token, atmId) → Session closed
```

**Key Characteristics:**
- **Two-step authentication**: InitAuth validates card, VerifyPin creates session
- **PIN verified once** during VerifyPin, then session_token is sufficient
- **No PIN required** for subsequent transactions
- **Session stored in Redis** with 3-minute TTL
- **Separate VerifyPin RPC** exists

### **New Flow (New Proto)**
```
1. ATM → InitAuth(atm_id, card_number, expiry, cvv) → Returns session_token + masked card info
2. ATM → Withdraw/Deposit/Transfer(session_token, encrypted_pin, amount, idempotency_key)
3. ATM → GetBalance(session_token, encrypted_pin)
4. ATM → ChangePin(session_token, encrypted_old_pin, encrypted_new_pin)
5. ATM → EndSession(session_token) → Session closed
```

**Key Characteristics:**
- **Single-step authentication**: InitAuth validates card AND creates session immediately
- **PIN required for EVERY transaction** (encrypted_pin field)
- **No separate VerifyPin RPC** - PIN validation happens per-transaction
- **Session management simplified** - InitAuth returns session_token directly
- **Stronger security** - PIN must be provided for each sensitive operation

---

## 📋 Key Differences

| Aspect | Current Implementation | New Proto Contract |
|--------|----------------------|-------------------|
| **Authentication Steps** | 2-step (InitAuth → VerifyPin) | 1-step (InitAuth only) |
| **Session Creation** | During VerifyPin | During InitAuth |
| **PIN Verification** | Once at session start | Every transaction |
| **Transaction Security** | session_token only | session_token + encrypted_pin |
| **VerifyPin RPC** | Exists | **Removed** |
| **Balance Query** | No PIN required | **PIN required** |
| **InitAuth Response** | Card info + status | session_token + card info + expiry timestamp |
| **Session Expiry** | Implicit (Redis TTL) | **Explicit timestamp returned** |
| **Idempotency** | In implementation | **Built into proto** |

---

## 🗄️ Database Schema Analysis

### Current AtmSession Model (Redis-based)
```java
class AtmSession {
    String sessionId;              // ✅ Matches new flow
    String atmId;                  // ✅ Matches new flow
    String cardNumber;             // ✅ Matches new flow
    String cardExpiryDate;         // ✅ Matches new flow
    String cardCvvEncrypted;       // ⚠️ Not needed in new flow
    String validationRequestId;    // ⚠️ Remove (legacy)
    String tlsSessionId;           // ⚠️ Not in new proto
    String deviceCertThumbprint;   // ⚠️ Not in new proto
    LocalDateTime createdAt;       // ✅ Matches new flow
    LocalDateTime lastAccessTime;  // ✅ Matches new flow
    LocalDateTime expiresAt;       // ✅ Matches new flow
}
```

**Schema Changes Needed:**
- ✅ **No schema changes required** - existing AtmSession supports new flow
- ⚠️ Can remove unused fields (cardCvvEncrypted, validationRequestId, tlsSessionId, deviceCertThumbprint) for cleanup
- ✅ Redis storage is appropriate for session management

---

## 🔄 Implementation Changes Required

### 1. **AtmGrpcServiceImpl.java** - Complete Rewrite Needed

#### **A. InitAuth RPC**
**Current:**
```java
// Returns card info with "PENDING_PIN" status
// No session created
AuthInitResponse response = AuthInitResponse.newBuilder()
    .setCardHolderName(dtoResponse.getCardHolderName())
    .setAccountType(dtoResponse.getAccountType())
    .setStatus("PENDING_PIN")  // ← Status indicates waiting for PIN
    .build();
```

**New (Required):**
```java
// Must return session_token + session_expires_at
AuthInitResponse response = AuthInitResponse.newBuilder()
    .setSessionToken(sessionToken)           // ← NEW: Session token
    .setSessionExpiresAt(expiresAtTimestamp) // ← NEW: Unix timestamp
    .setCardHolderName(maskedName)
    .setAccountType(accountType)
    .setMaskedCardNumber(maskedCard)         // ← NEW: Masked format
    .setExpiryDate(expiryDate)
    .setCardType(cardType)
    .setCardStatus(cardStatus)
    .setStatus(TransactionStatus.APPROVED)   // ← NEW: Use enum
    .build();
```

**Changes:**
- ✅ Validate card details (number, expiry, CVV)
- ✅ **Create session immediately** in InitAuth
- ✅ Store session in Redis with TTL
- ✅ Return `session_token` and `session_expires_at` (Unix timestamp)
- ✅ Return masked card number (e.g., "411111******1111")
- ✅ Use `TransactionStatus` enum instead of string

#### **B. VerifyPin RPC** - **REMOVE COMPLETELY**
- ❌ This RPC no longer exists in new proto
- ⚠️ Move PIN validation logic to transaction methods

#### **C. Withdraw RPC**
**Current:**
```java
WithdrawRequest {
    sessionToken, atmId, amount
}
// PIN already verified during VerifyPin
```

**New (Required):**
```java
WithdrawRequest {
    session_token,      // Validate session
    encrypted_pin,      // ← NEW: Validate PIN per transaction
    amount,             // Amount object with value + currency
    idempotency_key     // ← NEW: Built-in idempotency
}
```

**Changes:**
- ✅ Add `encrypted_pin` validation **on every withdraw**
- ✅ Use `Amount` message (value + currency) instead of BigDecimal
- ✅ Use `idempotency_key` from request (built into proto)
- ✅ Return `TransactionStatus` enum
- ✅ Return Unix `timestamp` instead of formatted string

#### **D. Deposit RPC**
**Same changes as Withdraw:**
- ✅ Add `encrypted_pin` validation
- ✅ Use `Amount` message
- ✅ Use `idempotency_key` from request
- ✅ Return proper enums and timestamps

#### **E. Transfer RPC**
**Current:**
```java
TransferRequest {
    sessionToken, atmId, recipientAccountNumber, 
    recipientBankIfsc, amount, currency
}
```

**New (Required):**
```java
TransferRequest {
    session_token,
    recipient_account_number,
    recipient_ifsc,
    amount,                  // Amount object
    remarks,                 // ← NEW: Optional remarks
    idempotency_key,         // ← NEW: Built-in idempotency
    encrypted_pin            // ← NEW: PIN required
}
```

**Changes:**
- ✅ Add `encrypted_pin` validation
- ✅ Add `remarks` field support
- ✅ Use `Amount` message
- ✅ Return `TransactionStatus` enum

#### **F. GetBalance RPC**
**Current:**
```java
BalanceRequest {
    sessionToken, atmId
}
// No PIN required
```

**New (Required):**
```java
BalanceRequest {
    session_token,
    encrypted_pin    // ← NEW: PIN required for balance inquiry
}
```

**Changes:**
- ✅ **Add PIN validation** for balance queries (enhanced security)
- ❌ Remove `atmId` from request (not in new proto)
- ✅ Session already contains atmId, retrieve from session

#### **G. ChangePin RPC**
**Current:**
```java
PinChangeRequest {
    sessionToken, atmId, oldPin, newPin
}
```

**New (Required):**
```java
PinChangeRequest {
    session_token,
    encrypted_old_pin,  // ← Changed to encrypted
    encrypted_new_pin   // ← Changed to encrypted
}
```

**Changes:**
- ✅ Use encrypted PINs instead of plain text
- ❌ Remove `atmId` from request
- ✅ Retrieve atmId from session

#### **H. EndSession RPC**
**Current:**
```java
SessionEndRequest {
    sessionToken, atmId
}
```

**New (Required):**
```java
EndSessionRequest {
    session_token  // Only session_token needed
}
```

**Changes:**
- ✅ Simplify to only require session_token
- ✅ Retrieve atmId from session for validation

---

### 2. **AtmAuthService.java** - Moderate Changes

#### **Merge initAuth() and verifyPin() logic**

**Current Methods:**
```java
AuthInitResponse initAuth(...)     // Validates card only
PinVerificationResponse verifyPin(...) // Validates PIN + creates session
```

**New Method (Combined):**
```java
AuthInitResponse initAuth(String atmId, String cardNumber, 
                         String expiry, String cvv) {
    // 1. Validate ATM exists and is online
    // 2. Validate card exists and is active
    // 3. Validate expiry date
    // 4. Validate CVV (via HSM in production)
    // 5. Get account and customer details
    // 6. CREATE SESSION IMMEDIATELY
    // 7. Store session in Redis with TTL
    // 8. Return session_token + masked card info + expiry timestamp
}
```

**Changes:**
- ✅ Combine InitAuth + VerifyPin logic
- ✅ Create session in InitAuth instead of separate step
- ✅ Return session_token and session_expires_at
- ✅ Return masked card number
- ❌ Remove verifyPin() method completely

#### **Add PIN validation to validateSession()**

**New Method:**
```java
AtmSession validateSessionWithPin(String sessionToken, String encryptedPin) {
    // 1. Validate session exists and not expired
    // 2. Get card from session
    // 3. Validate encrypted_pin matches card PIN
    // 4. Update last access time
    // 5. Return session
}
```

**Changes:**
- ✅ Add PIN validation logic to session validation
- ✅ Call this on every transaction (Withdraw, Deposit, Transfer, Balance)
- ✅ Integrate with HSM for PIN validation in production

---

### 3. **AtmTransactionService.java** - PIN Validation Added

#### **Core Transaction Logic - NO CHANGES**
✅ **The core transaction logic remains exactly the same:**
- ✅ Withdrawal logic (same-bank vs inter-bank)
- ✅ Deposit logic (same-bank vs inter-bank)
- ✅ Transfer logic (same-bank vs inter-bank)
- ✅ Balance inquiry logic
- ✅ Idempotency handling
- ✅ Card Network integration
- ✅ Database operations

#### **Method Signature Changes - ADD PIN PARAMETER**

**Current:**
```java
WithdrawResponse withdraw(WithdrawRequest request, String idempotencyKey) {
    AtmSession session = atmAuthService.validateSession(...);
    // Execute withdrawal
}
```

**New:**
```java
WithdrawResponse withdraw(WithdrawRequest request, String idempotencyKey) {
    // ADD PIN VALIDATION
    AtmSession session = atmAuthService.validateSessionWithPin(
        request.getSessionToken(), 
        request.getEncryptedPin()
    );
    // Execute withdrawal (SAME LOGIC)
}
```

**Changes:**
- ✅ Add `encrypted_pin` parameter to all transaction methods
- ✅ Call `validateSessionWithPin()` instead of `validateSession()`
- ✅ **Keep all business logic intact** (withdraw/deposit/transfer execution)

---

### 4. **DTOs** - Update to Match Proto

#### **Create New DTOs matching Proto Structure**

**New DTO Classes Needed:**
```java
// AuthInitDto.java
class AuthInitRequest {
    String atmId;
    String cardNumber;
    String expiry;
    String cvv;
}

class AuthInitResponse {
    String sessionToken;              // NEW
    String cardHolderName;
    String accountType;
    String accountNumber;
    String cardType;
    String cardStatus;
    String maskedCardNumber;          // NEW
    String expiryDate;
    TransactionStatus status;         // Use enum
    long sessionExpiresAt;            // NEW (Unix timestamp)
}

// Update existing DTOs
class WithdrawRequest {
    String sessionToken;
    Amount amount;                    // NEW: value + currency
    String idempotencyKey;
    String encryptedPin;              // NEW
}

// Similar updates for Deposit, Transfer, Balance, PinChange
```

---

## 🎯 Implementation Plan

### **Phase 1: Core Service Refactoring**
1. ✅ Update `AuthInitDto` to match new proto structure
2. ✅ Merge `initAuth()` and `verifyPin()` in `AtmAuthService`
3. ✅ Add `validateSessionWithPin()` method
4. ✅ Update `AtmSession` model (remove unused fields)

### **Phase 2: Transaction Service Updates**
5. ✅ Add `encrypted_pin` parameter to all transaction methods
6. ✅ Update method calls to use `validateSessionWithPin()`
7. ✅ Update DTOs to include `Amount` message structure
8. ✅ Ensure idempotency keys are used from requests

### **Phase 3: gRPC Service Implementation**
9. ✅ Rewrite `InitAuth` RPC handler
10. ❌ Remove `VerifyPin` RPC handler
11. ✅ Update `Withdraw` RPC handler (add PIN validation)
12. ✅ Update `Deposit` RPC handler (add PIN validation)
13. ✅ Update `Transfer` RPC handler (add PIN validation)
14. ✅ Update `GetBalance` RPC handler (add PIN validation)
15. ✅ Update `ChangePin` RPC handler (use encrypted PINs)
16. ✅ Update `EndSession` RPC handler (simplify)

### **Phase 4: Response Mapping**
17. ✅ Update all response builders to use enums
18. ✅ Add Unix timestamp conversion for expiry
19. ✅ Add masked card number generation
20. ✅ Update `Amount` message conversion

### **Phase 5: Testing & Validation**
21. ✅ Test InitAuth flow (session creation)
22. ✅ Test transactions with PIN validation
23. ✅ Test balance inquiry with PIN
24. ✅ Test PIN change flow
25. ✅ Test session expiry handling
26. ✅ Test idempotency with new keys

---

## ⚠️ Breaking Changes Summary

| Change | Impact | Action Required |
|--------|--------|----------------|
| **VerifyPin RPC removed** | High | Clients must call InitAuth only |
| **PIN required per transaction** | High | All clients must send encrypted_pin |
| **InitAuth returns session_token** | High | Clients must handle session in InitAuth response |
| **Balance requires PIN** | Medium | Balance queries now require PIN |
| **Amount message structure** | Medium | Update to use {value, currency} |
| **TransactionStatus enum** | Low | Use enum instead of string |
| **atmId removed from requests** | Low | atmId retrieved from session |

---

## 🔒 Security Improvements

The new flow provides **stronger security**:

1. ✅ **PIN validated on every transaction** - prevents session hijacking
2. ✅ **Balance queries require PIN** - prevents unauthorized balance checks
3. ✅ **Explicit session expiry** - client knows exact expiry time
4. ✅ **CVV validation in InitAuth** - stronger initial authentication
5. ✅ **Encrypted PINs only** - no plain text PINs in transit

---

## 📦 Code Reusability

**Components that remain unchanged:**
- ✅ Core transaction logic (withdraw/deposit/transfer)
- ✅ Card Network integration
- ✅ Idempotency handling (DB + Redis)
- ✅ Database operations
- ✅ Account balance management
- ✅ ATM cash balance tracking
- ✅ Redis session storage
- ✅ Exception handling

**Only authentication flow changes - business logic intact!**

---

## 🚀 Next Steps

1. **Start with Phase 1** - Refactor authentication services
2. **Update DTOs** - Create new structures matching proto
3. **Rewrite gRPC handlers** - Implement new flow
4. **Test thoroughly** - Ensure all operations work with PIN validation
5. **Update documentation** - Document new flow for clients

---

## 📝 Notes

- **Database schema requires NO changes** - existing AtmSession supports new flow
- **Core transaction logic remains identical** - only authentication wrapper changes
- **Redis session management unchanged** - same TTL and storage mechanism
- **HSM integration required** - for proper PIN encryption/validation in production
- **Backward compatibility impossible** - this is a breaking change requiring client updates

---

## Summary

The new proto introduces a **simpler, more secure authentication flow** with **PIN validation per transaction**. While this requires significant changes to the gRPC service layer and authentication logic, the **core business logic for transactions remains completely unchanged**. The migration is primarily about **reorganizing the authentication flow** rather than rewriting transaction processing.
