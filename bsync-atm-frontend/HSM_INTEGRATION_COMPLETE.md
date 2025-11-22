# ATM Frontend - HSM Integration Complete

## Overview
The ATM frontend now properly communicates with the banking gateway using HSM-encrypted PINs, matching the gateway's security implementation.

## Changes Implemented

### 1. Proto File Integration
- **Location**: `src/main/proto/atm_service.proto`
- Copied from gateway project to generate gRPC client stubs
- Generates all required request/response classes for ATM operations

### 2. HSM Module Integration
- **Dependency**: Added `hsm-module:2.0.0` to `pom.xml`
- Uses same HSM encryption library as the gateway
- Ensures PIN encryption/decryption compatibility

### 3. HSM Configuration
- **File**: `HsmConfig.java`
- Loads `masterTransactionDemoKey` from `atm.properties`
- **Key**: `p6XkW3xBVGuZ+Hz7fhawGjf2IoEvBYQwh4FuRi7iUOc=` (matches gateway)
- Implements singleton pattern for application-wide access

### 4. HSM Service
- **File**: `HsmService.java`
- Provides `encryptPinForAtmTransaction()` method
- Uses AES-256-GCM encryption with AAD binding
- **AAD Format**: ATM ID (e.g., "ATM0000001")

### 5. PIN Encryption Service Update
- **File**: `PinEncryptionService.java`
- **Before**: Simple Base64 encoding (insecure placeholder)
- **After**: Proper HSM encryption using HsmModule
- Security features:
  - PINs handled as char[] (wiped after use)
  - ATM ID bound as Additional Authenticated Data (AAD)
  - Compatible with gateway's decryption process

### 6. CVV Hash Implementation
- **File**: `HashUtil.java`
- Implements SHA-256 hashing for CVV validation
- Used in `VirtualCardLoginComposer` for card authentication
- Matches gateway's CVV validation mechanism

## Security Flow

### ATM → Gateway PIN Encryption
```
1. User enters PIN (e.g., "1234")
2. PinEncryptionService.encryptPin("1234")
3. HsmService.encryptPinForAtmTransaction(pin, "ATM0000001")
4. HsmModule.encryptPINBlock(masterTransactionDemoKey, pin, aad)
5. Returns: Base64(IV || AES-256-GCM-encrypted-PIN)
6. Sent to Gateway in gRPC request
```

### Gateway PIN Decryption
```
1. Gateway receives encrypted PIN from ATM
2. HsmService.decryptPinFromAtmTransaction(encryptedPin, "ATM0000001")
3. HsmModule.decryptPINBlock(masterTransactionDemoKey, encryptedPin, aad)
4. Gateway verifies decrypted PIN against stored card PIN
5. Returns transaction response
```

## Key Security Features

### 1. AES-256-GCM Encryption
- Industry-standard authenticated encryption
- 256-bit key size
- 128-bit authentication tag
- 12-byte initialization vector (IV)

### 2. Additional Authenticated Data (AAD)
- Binds ATM ID to encrypted PIN
- Prevents replay attacks from different ATMs
- Format: UTF-8 encoded ATM ID string

### 3. Memory Security
- PINs handled as char[] arrays
- Automatically wiped from memory after use
- Keys stored as byte[] for secure wiping

### 4. Key Synchronization
- ATM and Gateway share same `masterTransactionDemoKey`
- Configuration stored in `atm.properties` and `application.properties`
- Both use identical HSM module version

## Configuration

### atm.properties
```properties
# ATM Identity
atm.id=ATM0000001

# HSM Configuration (must match gateway)
hsm.master-transaction-demo-key=p6XkW3xBVGuZ+Hz7fhawGjf2IoEvBYQwh4FuRi7iUOc=
```

### gateway application.properties
```properties
# HSM Configuration (must match ATM)
hsm.master-transaction-demo-key=p6XkW3xBVGuZ+Hz7fhawGjf2IoEvBYQwh4FuRi7iUOc=
```

## Transaction Flow Example

### Balance Inquiry
1. User enters PIN on ATM
2. ATM encrypts PIN using HSM: `encryptedPin = "QSMKdQ+dnKarIdrELyd07GPeuqWMIKB0e5XsTmWV9xU="`
3. ATM creates BalanceRequest:
   ```protobuf
   {
     session_token: "7ce77170-cda9-4666-8ea2-a3ef1ad5f665"
     encrypted_pin: "QSMKdQ+dnKarIdrELyd07GPeuqWMIKB0e5XsTmWV9xU="
   }
   ```
4. Gateway receives request, decrypts PIN using ATM ID as AAD
5. Gateway validates PIN against card storage
6. Gateway returns BalanceResponse with account details

## Files Modified/Created

### Created
- `src/main/proto/atm_service.proto` - gRPC service definition
- `src/main/java/com/finsync/bsync_atm/logic/config/HsmConfig.java` - HSM configuration
- `src/main/java/com/finsync/bsync_atm/logic/service/HsmService.java` - HSM operations
- `src/main/java/com/finsync/bsync_atm/logic/util/HashUtil.java` - CVV hashing

### Modified
- `pom.xml` - Added HSM module dependency, fixed protobuf plugin
- `src/main/java/com/finsync/bsync_atm/logic/service/PinEncryptionService.java` - Implemented HSM encryption
- `src/main/java/com/finsync/bsync_atm/ui/pages/VirtualCardLoginComposer.java` - Added CVV hashing

## Testing

To test the integration:
1. Start the Gateway: `cd gateway && mvn spring-boot:run`
2. Start the ATM Frontend: `cd bsync-atm-frontend && mvn jetty:run`
3. Navigate to ATM interface
4. Enter card details and PIN
5. Verify transactions work correctly (balance, withdraw, deposit, etc.)

## Build Status
✅ **BUILD SUCCESS** - All compilation errors resolved
- Proto files compiled successfully
- HSM integration complete
- All Java classes compile without errors
- WAR file generated: `target/bsync-atm-1.0.0.war`

## Next Steps
1. Test end-to-end transactions with running gateway
2. Verify PIN encryption/decryption works correctly
3. Test all ATM operations (withdraw, deposit, transfer, PIN change)
4. Monitor logs for HSM encryption operations
