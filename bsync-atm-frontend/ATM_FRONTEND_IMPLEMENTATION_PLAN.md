# ATM Frontend Complete Implementation Plan

## Overview
This document outlines the complete ATM frontend implementation based on the latest proto file specification.

## Proto File Changes ✅
- Updated to latest specification with enums and `Amount` message type
- Session token returned in `InitAuth` response
- All transaction operations require `encrypted_pin`
- Removed separate `VerifyPin` RPC

## Language Properties ✅
- Added comprehensive English labels in `zk-label_en.properties`
- Added comprehensive Hindi labels in `zk-label_hi.properties`

## Required Code Changes

### 1. GatewayGrpcClient.java - NEEDS UPDATE
**File**: `src/main/java/com/finsync/bsync_atm/logic/service/GatewayGrpcClient.java`

**Changes Required**:
1. Update `AuthInitResponseDTO` to include:
   - `sessionToken`, `maskedCardNumber`, `accountType`, `cardType`, `cardStatus`, `sessionExpiresAt`

2. Remove `PinVerificationRequestDTO` and `PinVerificationResponseDTO` (no longer needed)

3. Update all DTO records to match proto:
   - `BalanceRequestDTO`: Add `encryptedPin`, remove `atmId`
   - `BalanceResponseDTO`: Add `holdAmount`, `accountType`
   - `WithdrawRequestDTO`: Add `encryptedPin`, remove `atmId`
   - `WithdrawResponseDTO`: Add `accountNumber`, `withdrawnAmount`
   - `DepositRequestDTO`: Add `encryptedPin`, remove `atmId`
   - `DepositResponseDTO`: Add `accountNumber`, `depositAmount`
   - `TransferRequestDTO`: Add `encryptedPin`, remove `atmId`
   - `TransferResponseDTO`: Add `senderAccount`, `recipientAccount`, `transferredAmount`
   - `PinChangeRequestDTO`: Use `encryptedOldPin`, `encryptedNewPin` (no `atmId`)
   - `SessionEndRequestDTO`: Remove `atmId`

4. Update method implementations to:
   - Use `Amount.newBuilder().setValue().setCurrency("INR")` for all amount fields
   - Check `TransactionStatus` enum instead of boolean `success` field
   - Extract values from `Amount` objects using `.getValue()`

### 2. AtmSessionManager.java - NEEDS UPDATE
**File**: `src/main/java/com/finsync/bsync_atm/logic/service/AtmSessionManager.java`

**Changes Required**:
```java
// Store full auth response
private String sessionToken;
private String cardHolderName;
private String accountNumber;
private String maskedCardNumber;
private String accountType;
private String cardType;
private String cardStatus;
private long sessionExpiresAt;

// Store card details for operations
private String cardNumber;
private String cardExpiry;
private String cardCvv;
```

### 3. Page Flow

```
1. virtual-card-login.zul (Card Entry)
   ↓ InitAuth() → Get session_token
   ↓
2. main-menu.zul (Dashboard with all operations)
   ↓ User selects operation
   ↓
3a. withdraw.zul → PIN entry → Withdraw()
3b. deposit.zul → PIN entry → Deposit()
3c. fund-transfer.zul → PIN entry → Transfer()
3d. balance-inquiry.zul → PIN entry → GetBalance()
3e. pin-change.zul → Old/New PIN → ChangePin()
   ↓
4. receipt.zul (Transaction Receipt)
   ↓
5. Back to main-menu or EndSession()
```

## Required ZUL Pages

### ✅ Existing Pages (Need Updates)
1. **virtual-card-login.zul** - Card number, expiry, CVV entry
   - Composer: VirtualCardLoginComposer
   - Update to use new AuthInitResponseDTO

2. **welcome.zul** - Rename to **main-menu.zul**
   - Show card holder name, account number
   - Display balance (hidden by default)
   - 5 operation buttons

3. **fund-transfer.zul** - Transfer funds
   - Add amount and PIN fields
   - Use Transfer() with encrypted_pin

### ❌ New Pages Required

4. **withdraw.zul** - Cash withdrawal
   - Quick amount buttons (₹100, ₹200, ₹500, ₹1000, ₹2000, ₹5000, Other)
   - Custom amount entry
   - PIN entry with numpad
   - Confirmation dialog
   - Composer: WithdrawComposer

5. **deposit.zul** - Cash deposit
   - Amount entry with numpad
   - PIN entry
   - Confirmation dialog
   - Composer: DepositComposer

6. **balance-inquiry.zul** - Check balance
   - PIN entry
   - Display available, total, and hold amounts
   - Account type display
   - Composer: BalanceInquiryComposer

7. **pin-change.zul** - Change PIN
   - Old PIN entry
   - New PIN entry
   - Confirm new PIN entry
   - Composer: PinChangeComposer

8. **receipt.zul** - Transaction receipt
   - Transaction ID, date/time, type
   - Amount, balance, account number
   - ATM ID, status
   - Print/Done buttons
   - Composer: ReceiptComposer

## Implementation Priority

### Phase 1: Core Infrastructure (CURRENT)
1. ✅ Update proto file
2. ✅ Update language properties  
3. ⏳ Fix GatewayGrpcClient.java
4. ⏳ Update AtmSessionManager.java
5. ⏳ Compile and test proto generation

### Phase 2: Authentication Flow
1. Update VirtualCardLoginComposer to use new DTOs
2. Create MainMenuComposer (rename from WelcomeComposer)
3. Update session management flow

### Phase 3: Transaction Pages
1. Create WithdrawComposer and withdraw.zul
2. Create DepositComposer and deposit.zul
3. Update FundTransferComposer and fund-transfer.zul
4. Create BalanceInquiryComposer and balance-inquiry.zul
5. Create PinChangeComposer and pin-change.zul

### Phase 4: Receipt and Polish
1. Create ReceiptComposer and receipt.zul
2. Add proper error handling
3. Add loading indicators
4. Test complete flow

## HSM Integration for PIN Encryption

All PIN fields should be encrypted using HSM before sending to backend:

```java
// In composers, before calling gRPC
String encryptedPin = HsmPinEncryptor.encrypt(pinValue);
```

## Key Design Patterns

### 1. Numpad Integration
- All amount and PIN entry fields use the shared Numpad component
- Numpad automatically switches target based on textbox focus
- Format validation in composers (e.g., card number formatting)

### 2. Session Management
- Session token stored after InitAuth
- All operations use stored session token
- Session expires after timeout → redirect to login
- EndSession() called on exit

### 3. Error Handling
- Network errors → Show user-friendly message
- Authentication errors → Redirect to login  
- Validation errors → Show inline error messages
- Transaction failures → Show failure reason from backend

### 4. Idempotency
- Generate unique idempotency key for each transaction
- Use UUID or timestamp-based key
- Prevents duplicate transactions

## Testing Checklist

- [ ] Proto compilation successful
- [ ] All gRPC calls work correctly
- [ ] Card authentication flow
- [ ] Withdrawal transaction
- [ ] Deposit transaction
- [ ] Fund transfer
- [ ] Balance inquiry
- [ ] PIN change
- [ ] Session management
- [ ] Error handling
- [ ] Multi-language support
- [ ] Numpad functionality
- [ ] Receipt generation

## Next Steps

1. First, compile the project to generate proto classes
2. Fix all compilation errors in GatewayGrpcClient
3. Update AtmSessionManager
4. Create/update all ZUL pages and composers
5. Test complete flow end-to-end
