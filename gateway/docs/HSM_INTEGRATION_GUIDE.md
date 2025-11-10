# HSM Module Integration Guide

## ✅ HSM Module Dependency Resolved

The HSM module dependency is now successfully resolved in Maven:

```xml
<dependency>
    <groupId>com.banking.hsm</groupId>
    <artifactId>hsm-module</artifactId>
    <version>1.0.0</version>
</dependency>
```

**Installed Location**: `~/.m2/repository/com/banking/hsm/hsm-module/1.0.0/`

---

## 🔧 Current Compilation Errors

The following compilation errors exist because the code references `hsmPin` fields that need to be replaced with proper HSM integration:

### Error Summary (10 errors):
1. `Card.getHsmPin()` - doesn't exist (5 occurrences)
2. `Card.setHsmPin()` - doesn't exist (1 occurrence)
3. `WithdrawRequest.getHsmPin()` - doesn't exist (2 occurrences)
4. `TransferRequest.getHsmPin()` - doesn't exist (2 occurrences)

---

## 📦 HSM Module API Overview

The HSM module provides **stateless cryptographic operations**:

### Core Methods:

```java
// Generate a 256-bit AES master key (done once, stored securely)
byte[] masterKey = HsmModule.generateMasterKey();

// Encrypt PIN (typically on ATM/frontend)
EncryptedPinBlock encrypted = HsmModule.encryptPINBlock(
    masterKey,           // 256-bit AES key
    pin,                 // char[] PIN (e.g., "1234".toCharArray())
    aad                  // byte[] Additional Authenticated Data (card number, ATM ID)
);

// Decrypt PIN (typically on backend server)
char[] decryptedPin = HsmModule.decryptPINBlock(
    masterKey,           // Same 256-bit AES key
    encryptedPinBlock,   // EncryptedPinBlock object
    aad                  // Same AAD used during encryption
);

// Verify PIN (compare input PIN with stored encrypted PIN)
boolean valid = HsmModule.verifyPIN(
    masterKey,           // 256-bit AES key
    inputPin,            // char[] PIN to verify
    storedEncryptedPin,  // EncryptedPinBlock from database
    aad                  // Same AAD (card number)
);

// Key encoding/decoding for storage
String base64Key = HsmModule.encodeKey(masterKey);
byte[] masterKey = HsmModule.decodeKey(base64Key);
```

### EncryptedPinBlock Structure:

```java
public class EncryptedPinBlock {
    private final String ciphertext;  // Base64-encoded encrypted PIN
    private final String iv;          // Base64-encoded initialization vector
    
    // Getters
    public String getCiphertext() { ... }
    public String getIv() { ... }
}
```

---

## 🔄 Migration Strategy

### Option 1: Database Schema Changes (Recommended)

**Current Schema**:
```sql
-- Card table has plain text PIN (INSECURE)
hsmPin VARCHAR(255)  -- Currently stores plain PIN
```

**Proposed Schema**:
```sql
-- Store encrypted PIN block in database
encrypted_pin_ciphertext VARCHAR(500),  -- Base64 ciphertext
encrypted_pin_iv VARCHAR(100)           -- Base64 IV
```

**Migration Steps**:

1. **Add new columns** to `card` table
2. **Migrate existing PINs**:
   ```java
   // One-time migration script
   for (Card card : allCards) {
       char[] pin = card.getHsmPin().toCharArray();
       EncryptedPinBlock encrypted = HsmModule.encryptPINBlock(
           masterKey,
           pin,
           card.getCardNumber().getBytes()  // AAD
       );
       card.setEncryptedPinCiphertext(encrypted.getCiphertext());
       card.setEncryptedPinIv(encrypted.getIv());
       Arrays.fill(pin, '\0');  // Wipe PIN from memory
   }
   ```
3. **Drop old `hsmPin` column**
4. **Update `Card` entity** to use `EncryptedPinBlock`

### Option 2: Quick Fix (Temporary)

Keep `hsmPin` field but encrypt/decrypt on-the-fly:

```java
// In Card entity
@Transient
private transient EncryptedPinBlock encryptedPinBlock;

// Store as JSON or delimited string in hsmPin column
public void setEncryptedPinBlock(EncryptedPinBlock block) {
    this.encryptedPinBlock = block;
    // Store as JSON: {"ciphertext":"...", "iv":"..."}
    this.hsmPin = String.format("{\"ciphertext\":\"%s\",\"iv\":\"%s\"}", 
        block.getCiphertext(), block.getIv());
}

public EncryptedPinBlock getEncryptedPinBlock() {
    if (encryptedPinBlock == null && hsmPin != null) {
        // Parse JSON from hsmPin
        // ...
    }
    return encryptedPinBlock;
}
```

---

## 🔐 Code Changes Required

### 1. Update `Card` Entity

```java
@Entity
@Table(name = "card")
public class Card {
    // Remove or deprecate
    @Deprecated
    @Column(name = "hsm_pin")
    private String hsmPin;
    
    // Add new fields
    @Column(name = "encrypted_pin_ciphertext", length = 500)
    private String encryptedPinCiphertext;
    
    @Column(name = "encrypted_pin_iv", length = 100)
    private String encryptedPinIv;
    
    // Helper method
    @Transient
    public EncryptedPinBlock getEncryptedPinBlock() {
        if (encryptedPinCiphertext == null || encryptedPinIv == null) {
            return null;
        }
        return new EncryptedPinBlock(encryptedPinCiphertext, encryptedPinIv);
    }
    
    public void setEncryptedPinBlock(EncryptedPinBlock block) {
        this.encryptedPinCiphertext = block.getCiphertext();
        this.encryptedPinIv = block.getIv();
    }
}
```

### 2. Update DTOs

**WithdrawRequest / TransferRequest**:

```java
public class WithdrawRequest {
    // Change from hsmPin to encryptedPin
    private String encryptedPinCiphertext;
    private String encryptedPinIv;
    
    // Helper
    public EncryptedPinBlock getEncryptedPinBlock() {
        return new EncryptedPinBlock(encryptedPinCiphertext, encryptedPinIv);
    }
}
```

### 3. Update PIN Validation Logic

**Before** (insecure):
```java
if (!card.getHsmPin().equals(request.getHsmPin())) {
    throw new RuntimeException("Invalid PIN!");
}
```

**After** (secure with HSM):
```java
boolean valid = HsmModule.verifyPIN(
    masterKey,                      // From secure config
    requestPin,                     // char[] from request
    card.getEncryptedPinBlock(),   // Stored encrypted PIN
    card.getCardNumber().getBytes() // AAD
);

if (!valid) {
    throw new RuntimeException("Invalid PIN!");
}
```

### 4. Update PIN Setting Logic

**In CardService.java** (line 427):

```java
// Before (insecure)
card.setHsmPin(newPin);

// After (secure with HSM)
char[] pinChars = newPin.toCharArray();
try {
    EncryptedPinBlock encrypted = HsmModule.encryptPINBlock(
        masterKey,
        pinChars,
        card.getCardNumber().getBytes()  // AAD
    );
    card.setEncryptedPinBlock(encrypted);
} finally {
    Arrays.fill(pinChars, '\0');  // Wipe PIN from memory
}
```

---

## 🔑 Master Key Management

### Storage Options:

1. **Environment Variable** (Development):
   ```properties
   # application.properties
   hsm.master.key=${HSM_MASTER_KEY}
   ```

2. **AWS Secrets Manager** (Production):
   ```java
   @Configuration
   public class HsmConfig {
       @Value("${aws.secretsmanager.hsm-key-id}")
       private String hsmKeyId;
       
       @Bean
       public byte[] hsmMasterKey() {
           // Fetch from AWS Secrets Manager
           return secretsManagerClient.getSecretBinary(hsmKeyId);
       }
   }
   ```

3. **Azure Key Vault** (Production):
   ```java
   @Bean
   public byte[] hsmMasterKey() {
       SecretClient client = new SecretClientBuilder()
           .vaultUrl("https://your-vault.vault.azure.net/")
           .credential(new DefaultAzureCredentialBuilder().build())
           .buildClient();
       return Base64.getDecoder().decode(
           client.getSecret("hsm-master-key").getValue()
       );
   }
   ```

---

## 📝 Implementation Checklist

- [ ] **Generate Master Key** (one-time):
  ```bash
  # Run once to generate key, store securely
  java -cp hsm-module-1.0.0.jar com.banking.hsm.example.HsmExample
  ```

- [ ] **Database Migration**:
  - [ ] Add `encrypted_pin_ciphertext` column
  - [ ] Add `encrypted_pin_iv` column
  - [ ] Migrate existing PINs
  - [ ] Drop `hsm_pin` column (after verification)

- [ ] **Update Entities**:
  - [ ] `Card.java` - Add encrypted PIN fields
  - [ ] Remove/deprecate `hsmPin` field

- [ ] **Update DTOs**:
  - [ ] `WithdrawRequest` - Change to encrypted PIN
  - [ ] `DepositRequest` - If needed
  - [ ] `TransferRequest` - Change to encrypted PIN
  - [ ] `PinChangeRequest` - Change to encrypted PIN

- [ ] **Update Services**:
  - [ ] `AtmTransactionService.java` (6 locations)
  - [ ] `CardService.java` (1 location)
  - [ ] `InternalTransferStrategy.java` (1 location)
  - [ ] `ExternalTransferStrategy.java` (1 location)

- [ ] **Configuration**:
  - [ ] Add HSM master key to secure config
  - [ ] Create `HsmService` Spring bean
  - [ ] Update application.properties

- [ ] **Testing**:
  - [ ] Unit tests for HSM integration
  - [ ] Integration tests for PIN validation
  - [ ] Test PIN change flow
  - [ ] Test withdrawal/transfer flows

---

## 🚀 Quick Start - Minimal Changes

For immediate compilation fix without full migration:

### 1. Create HsmService Bean

```java
@Service
public class HsmService {
    private final byte[] masterKey;
    
    public HsmService(@Value("${hsm.master.key}") String base64Key) {
        this.masterKey = HsmModule.decodeKey(base64Key);
    }
    
    public EncryptedPinBlock encryptPin(String pin, String cardNumber) throws HsmException {
        char[] pinChars = pin.toCharArray();
        try {
            return HsmModule.encryptPINBlock(
                masterKey,
                pinChars,
                cardNumber.getBytes()
            );
        } finally {
            Arrays.fill(pinChars, '\0');
        }
    }
    
    public boolean verifyPin(String inputPin, EncryptedPinBlock stored, String cardNumber) {
        char[] pinChars = inputPin.toCharArray();
        try {
            return HsmModule.verifyPIN(
                masterKey,
                pinChars,
                stored,
                cardNumber.getBytes()
            );
        } catch (HsmException e) {
            return false;
        } finally {
            Arrays.fill(pinChars, '\0');
        }
    }
}
```

### 2. Temporary: Keep hsmPin as plain text

For now, keep `hsmPin` as String but add deprecation warning:

```java
// In Card.java
@Deprecated(forRemoval = true)
@Column(name = "hsm_pin")
private String hsmPin;  // TODO: Migrate to encrypted PIN
```

This allows compilation while you plan the full migration.

---

## 📚 Next Steps

1. **Review this guide** and decide on migration strategy
2. **Generate master key** and store securely
3. **Plan database migration** (Option 1 recommended)
4. **Create HsmService** Spring bean
5. **Update code** file by file
6. **Test thoroughly** before deployment

---

## 🔗 Resources

- HSM Module README: `../hsm-module/README.md`
- HSM Module Quickstart: `../hsm-module/QUICKSTART.md`
- HSM Module Examples: `../hsm-module/src/main/java/com/banking/hsm/example/`

---

## ⚠️ Security Best Practices

1. **Never log PINs** (plain or encrypted)
2. **Use char[] for PINs** in memory (can be wiped)
3. **Wipe sensitive data** after use with `Arrays.fill()`
4. **Use AAD** (Additional Authenticated Data) for context binding
5. **Rotate master key** periodically (with re-encryption plan)
6. **Monitor HSM operations** for anomalies
7. **Use secure key storage** (AWS Secrets Manager, Azure Key Vault)
8. **Never commit master key** to version control

---

**Status**: ✅ HSM Module dependency resolved, ready for integration
**Next**: Implement migration strategy and update code
