# HSM Module - Hardware Security Module Simulation

A **stateless, secure, and lightweight** Java utility module for simulating HSM (Hardware Security Module) operations in banking systems. This module provides cryptographic operations for PIN encryption, decryption, and verification using AES-GCM with industry-standard security practices.

## 🔒 Key Security Features

### 1. **No Key Storage (Stateless)**
- Keys are **never stored** by the module
- Keys are provided by callers for each operation
- Perfect for distributed systems (ATM server ↔ Banking server)

### 2. **Secure Memory Handling**
- ✅ **PINs use `char[]`** instead of `String` (can be wiped from memory)
- ✅ **Keys use `byte[]`** and are zeroed after use with `Arrays.fill()`
- ✅ **Automatic cleanup** in finally blocks
- ✅ **No sensitive data in heap** after operations

### 3. **AAD (Additional Authenticated Data)**
- Supports AES-GCM with AAD for context binding
- AAD can include: card number, ATM ID, transaction ID, timestamp
- Prevents ciphertext tampering and replay attacks
- AAD mismatch automatically rejects decryption

### 4. **Zero External Dependencies**
- ✅ Uses only Java standard library
- ✅ No Spring, Jakarta, SLF4J, Lombok, etc.
- ✅ Minimal footprint (~10-15 KB JAR)
- ✅ No transitive dependencies

### 5. **Cryptographic Best Practices**
- AES-256-GCM encryption (authenticated encryption)
- Random IV for each encryption
- Constant-time PIN comparison (prevents timing attacks)
- Proper exception handling (no oracle attacks)

## 📦 Module Information

- **Group ID**: `com.banking.hsm`
- **Artifact ID**: `hsm-module`
- **Version**: `1.0.0`
- **Java Version**: 17+
- **Size**: ~10-15 KB (compiled JAR)

## 🚀 Quick Start

### Installation

Add to your `pom.xml`:
```xml
<dependency>
    <groupId>com.banking.hsm</groupId>
    <artifactId>hsm-module</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Basic Usage

```java
import com.banking.hsm.*;
import java.util.Arrays;

public class Example {
    public static void main(String[] args) throws HsmException {
        byte[] masterKey = null;
        char[] pin = null;
        char[] decryptedPin = null;
        
        try {
            // 1. Generate master key (shared between ATM & Bank)
            masterKey = HsmModule.generateMasterKey();
            
            // 2. ATM: Encrypt PIN
            pin = "1234".toCharArray();
            String encrypted = HsmModule.encryptPINBlock(masterKey, pin, null);
            
            // 3. Bank: Decrypt PIN
            decryptedPin = HsmModule.decryptPINBlock(masterKey, encrypted, null);
            
            // 4. Bank: Verify PIN
            char[] inputPin = "1234".toCharArray();
            boolean valid = HsmModule.verifyPIN(masterKey, inputPin, encrypted, null);
            System.out.println("PIN valid: " + valid);
            
            // Clean up
            Arrays.fill(inputPin, '\0');
            
        } finally {
            // ALWAYS wipe sensitive data
            if (pin != null) Arrays.fill(pin, '\0');
            if (decryptedPin != null) Arrays.fill(decryptedPin, '\0');
            if (masterKey != null) Arrays.fill(masterKey, (byte) 0);
        }
    }
}
```

### Using AAD (Recommended)

```java
byte[] masterKey = HsmModule.generateMasterKey();
char[] pin = "5678".toCharArray();

// AAD binds encryption to context
String context = "CARD-4532123456789010|ATM-NYC-001";
byte[] aad = context.getBytes();

try {
    // Encrypt with AAD
    String encrypted = HsmModule.encryptPINBlock(masterKey, pin, aad);
    
    // Decrypt with same AAD (required!)
    char[] decrypted = HsmModule.decryptPINBlock(masterKey, encrypted, aad);
    
    // Verify with AAD
    boolean valid = HsmModule.verifyPIN(masterKey, pin, encrypted, aad);
    
    // Clean up
    Arrays.fill(decrypted, '\0');
    
} finally {
    Arrays.fill(pin, '\0');
    Arrays.fill(aad, (byte) 0);
    Arrays.fill(masterKey, (byte) 0);
}
```

## 🏗️ Architecture

### Distributed System Design

```
┌─────────────┐                    ┌──────────────┐
│ ATM Server  │                    │ Bank Server  │
│             │                    │              │
│  [Master    │◄──────(shared)────►│  [Master     │
│   Key]      │                    │   Key]       │
│             │                    │              │
│  ┌────────┐ │   Encrypted PIN   │  ┌─────────┐ │
│  │ HSM    │─┼───────────────────┼─►│ HSM     │ │
│  │ Module │ │   + AAD           │  │ Module  │ │
│  └────────┘ │                    │  └─────────┘ │
│             │                    │              │
│  Encrypt    │                    │  Decrypt     │
│  PIN        │                    │  Verify PIN  │
└─────────────┘                    └──────────────┘
```

### Key Lifecycle

```
Generate Key → Encode (Base64) → Store Securely → Decode → Use → Wipe
     ↓              ↓                                ↓       ↓
  32 bytes    Base64 string                    Operations  Arrays.fill(0)
```

## 📚 API Reference

### Core Methods

#### `generateMasterKey()`
```java
public static byte[] generateMasterKey() throws HsmException
```
Generates a new AES-256 master key (32 bytes).

#### `encryptPINBlock(masterKey, pin, aad)`
```java
public static String encryptPINBlock(
    byte[] masterKey,  // 256-bit key
    char[] pin,        // PIN (4-12 chars) - WILL BE WIPED
    byte[] aad         // Optional context data
) throws HsmException
```
Encrypts a PIN with optional AAD. Returns Base64-encoded combined IV and ciphertext.

#### `decryptPINBlock(masterKey, encryptedPinBlock, aad)`
```java
public static char[] decryptPINBlock(
    byte[] masterKey,
    String encryptedPinBlock,  // Base64-encoded IV+ciphertext
    byte[] aad  // Must match encryption AAD
) throws HsmException
```
Decrypts a PIN block. **Caller must wipe returned char[] after use!**

#### `verifyPIN(masterKey, inputPin, encryptedPinBlock, aad)`
```java
public static boolean verifyPIN(
    byte[] masterKey,
    char[] inputPin,              // WILL BE WIPED internally
    String encryptedPinBlock,     // Base64-encoded IV+ciphertext
    byte[] aad
) throws HsmException
```
Verifies if a PIN matches the encrypted block. Uses constant-time comparison.

#### `encodeKey(masterKey)` / `decodeKey(encodedKey)`
```java
public static String encodeKey(byte[] masterKey)
public static byte[] decodeKey(String encodedKey)
```
Base64 encoding/decoding for key storage and transmission.

## ⚠️ Security Best Practices

### ✅ DO

1. **Always use `char[]` for PINs**, never `String`
   ```java
   char[] pin = "1234".toCharArray();  // ✅ Good
   String pin = "1234";                 // ❌ Bad
   ```

2. **Always wipe sensitive data** after use
   ```java
   try {
       char[] pin = getPIN();
       // Use pin...
   } finally {
       Arrays.fill(pin, '\0');  // ✅ Wipe from memory
   }
   ```

3. **Use AAD for context binding**
   ```java
   String context = cardNumber + "|" + atmId + "|" + timestamp;
   byte[] aad = context.getBytes();
   ```

4. **Store keys securely**
   ```java
   String encoded = HsmModule.encodeKey(masterKey);
   // Store in secure key vault, HSM, or encrypted config
   ```

### ❌ DON'T

1. **Don't use String for PINs** (can't be wiped from memory)
2. **Don't forget to wipe keys/PINs** after use
3. **Don't log sensitive data** (keys, PINs, decrypted values)
4. **Don't ignore AAD mismatches** (indicates tampering)
5. **Don't reuse IVs** (module handles this automatically)

## 🧪 Testing

### Run Tests
```bash
mvn test-compile
java -cp "target/test-classes:target/classes" com.banking.hsm.HsmModuleTest
```

### Run Example
```bash
mvn compile
java -cp "target/classes" com.banking.hsm.example.HsmExample
```

### Build JAR
```bash
mvn clean package
ls -lh target/hsm-module-1.0.0.jar  # ~10-15 KB
```

## 📊 Performance

- **Key Generation**: ~1-5 ms
- **Encryption**: ~1-2 ms per operation
- **Decryption**: ~1-2 ms per operation
- **Verification**: ~2-4 ms per operation
- **Memory**: Minimal heap usage, all sensitive data wiped

## 🔐 Cryptographic Details

- **Algorithm**: AES-256-GCM
- **Key Size**: 256 bits (32 bytes)
- **IV Size**: 96 bits (12 bytes, random per encryption)
- **GCM Tag**: 128 bits (provides authentication)
- **PIN Length**: 4-12 characters
- **Encoding**: UTF-8 for PIN, Base64 for keys

## 📄 License

MIT License - See LICENSE file for details

## 🤝 Contributing

1. Fork the repository
2. Create a feature branch
3. Commit your changes
4. Push to the branch
5. Create a Pull Request

## 📞 Support

For issues, questions, or suggestions:
- Open an issue on GitHub
- Contact: rahulsharmadev0@gmail.com

---

**Made with 🔒 for Banking Security**
