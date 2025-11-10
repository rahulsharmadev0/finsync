# HSM Module - Quick Start Guide

## Installation

### Option 1: Using Maven

Add to your `pom.xml`:

```xml
<dependency>
    <groupId>com.banking.hsm</groupId>
    <artifactId>hsm-module</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Option 2: Direct JAR

1. Build the module:
   ```bash
   mvn clean package
   ```

2. Add `target/hsm-module-1.0.0.jar` to your classpath

## Basic Usage (30 seconds)

```java
import com.banking.hsm.*;

// 1. Create HSM instance
HsmModule hsm = new HsmModule();

// 2. Generate a master key
hsm.generateMasterKey("MY_KEY");

// 3. Encrypt a PIN
EncryptedPinBlock encrypted = hsm.encryptPINBlock("MY_KEY", "1234");

// 4. Verify a PIN
boolean valid = hsm.verifyPIN("MY_KEY", "1234", encrypted);
System.out.println("PIN valid: " + valid); // true
```

## Common Use Cases

### ATM PIN Verification

```java
HsmModule hsm = new HsmModule();
hsm.generateMasterKey("ATM_MASTER_KEY");

// During card enrollment
String customerPin = "5678";
EncryptedPinBlock stored = hsm.encryptPINBlock("ATM_MASTER_KEY", customerPin);
// Store 'stored' in database

// During ATM transaction
String enteredPin = "5678";
boolean authenticated = hsm.verifyPIN("ATM_MASTER_KEY", enteredPin, stored);
if (authenticated) {
    // Proceed with transaction
}
```

### Multi-Channel Banking

```java
HsmModule hsm = new HsmModule();

// Different keys for different channels
hsm.generateMasterKey("ATM_KEY");
hsm.generateMasterKey("POS_KEY");
hsm.generateMasterKey("MOBILE_KEY");
hsm.generateMasterKey("ONLINE_KEY");

// Encrypt PINs with channel-specific keys
EncryptedPinBlock atmPin = hsm.encryptPINBlock("ATM_KEY", "1234");
EncryptedPinBlock mobilePin = hsm.encryptPINBlock("MOBILE_KEY", "5678");

// Each channel has isolated keys
```

### PIN Change Operation

```java
HsmModule hsm = new HsmModule();
hsm.generateMasterKey("MASTER_KEY");

// Get old encrypted PIN from database
EncryptedPinBlock oldEncrypted = getFromDatabase();

// Verify old PIN
if (hsm.verifyPIN("MASTER_KEY", oldPinInput, oldEncrypted)) {
    // Encrypt new PIN
    EncryptedPinBlock newEncrypted = hsm.encryptPINBlock("MASTER_KEY", newPinInput);
    // Save to database
    saveToDatabase(newEncrypted);
}
```

## API Reference

### Core Operations

| Method | Description | Returns |
|--------|-------------|---------|
| `generateMasterKey(keyId)` | Create a new 256-bit AES key | `boolean` |
| `encryptPINBlock(keyId, pin)` | Encrypt a PIN | `EncryptedPinBlock` |
| `decryptPINBlock(keyId, encrypted)` | Decrypt a PIN | `String` |
| `verifyPIN(keyId, pin, encrypted)` | Verify PIN (constant-time) | `boolean` |

### Key Management

| Method | Description | Returns |
|--------|-------------|---------|
| `keyExists(keyId)` | Check if key exists | `boolean` |
| `getKeyCount()` | Get number of keys | `int` |
| `deleteMasterKey(keyId)` | Remove a key | `boolean` |

## Error Handling

```java
try {
    hsm.generateMasterKey("MY_KEY");
    EncryptedPinBlock encrypted = hsm.encryptPINBlock("MY_KEY", "1234");
} catch (HsmException e) {
    // Handle HSM errors
    System.err.println("HSM Error: " + e.getMessage());
}
```

## Thread Safety

The module is thread-safe and can be used concurrently:

```java
HsmModule hsm = new HsmModule(); // Single instance

// Safe from multiple threads
ExecutorService executor = Executors.newFixedThreadPool(10);
for (int i = 0; i < 100; i++) {
    executor.submit(() -> {
        try {
            EncryptedPinBlock enc = hsm.encryptPINBlock("KEY", "1234");
            hsm.verifyPIN("KEY", "1234", enc);
        } catch (HsmException e) {
            e.printStackTrace();
        }
    });
}
```

## Performance

- **Encryption:** ~50-100 microseconds
- **Decryption:** ~50-100 microseconds
- **Verification:** ~100-200 microseconds
- **Throughput:** ~10,000-20,000 operations/second (single thread)

## Security Features

✅ **Key Isolation** - Keys never leave the module  
✅ **AES-256-GCM** - Authenticated encryption  
✅ **Random IVs** - Unique per encryption  
✅ **Constant-Time Comparison** - Timing-attack resistant  
✅ **No Dependencies** - Minimal attack surface  

## Limitations

⚠️ This is a **simulation** for development/testing  
⚠️ Keys stored in memory (not hardware-backed)  
⚠️ Not FIPS 140-2 certified  
⚠️ Use real HSM in production (Thales, AWS CloudHSM, etc.)  

## Running Tests

```bash
# Build and run tests
mvn test

# Run test suite directly
java -cp target/classes:target/test-classes com.banking.hsm.HsmModuleTest

# Run example
java -cp target/classes com.banking.hsm.example.HsmExample
```

## Troubleshooting

### "Key not found" Error
```java
// Always check if key exists first
if (!hsm.keyExists("MY_KEY")) {
    hsm.generateMasterKey("MY_KEY");
}
```

### "PIN block length invalid" Error
```java
// PIN must be 4-12 characters
hsm.encryptPINBlock("KEY", "1234");    // ✓ Valid
hsm.encryptPINBlock("KEY", "123");     // ✗ Too short
hsm.encryptPINBlock("KEY", "12345678901234"); // ✗ Too long
```

### Decryption Fails
```java
// Make sure to use the same key for encryption and decryption
EncryptedPinBlock enc = hsm.encryptPINBlock("KEY_A", "1234");
String dec = hsm.decryptPINBlock("KEY_A", enc); // ✓ Same key
String dec2 = hsm.decryptPINBlock("KEY_B", enc); // ✗ Wrong key
```

## Integration Example

```java
public class PinService {
    private final HsmModule hsm;
    private static final String MASTER_KEY = "BANK_MASTER_KEY";
    
    public PinService() {
        this.hsm = new HsmModule();
        try {
            if (!hsm.keyExists(MASTER_KEY)) {
                hsm.generateMasterKey(MASTER_KEY);
            }
        } catch (HsmException e) {
            throw new RuntimeException("Failed to initialize HSM", e);
        }
    }
    
    public EncryptedPinBlock encryptPin(String pin) throws HsmException {
        return hsm.encryptPINBlock(MASTER_KEY, pin);
    }
    
    public boolean verifyPin(String pin, EncryptedPinBlock stored) throws HsmException {
        return hsm.verifyPIN(MASTER_KEY, pin, stored);
    }
}
```

## Next Steps

- ✅ Read the full [README.md](README.md)
- ✅ Review [HsmModule.java](src/main/java/com/banking/hsm/HsmModule.java)
- ✅ Check [HsmExample.java](src/main/java/com/banking/hsm/example/HsmExample.java)
- ✅ Run the test suite
- ✅ Integrate into your banking application

## Support

For questions or issues, contact the development team.
