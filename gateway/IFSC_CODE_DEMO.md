# IfscCode Class - Super Smooth Implementation 🚀

## Overview
Created a type-safe, immutable value object for IFSC (Indian Financial System Code) validation and parsing.

## Features

### ✅ **Type Safety**
```java
// Before: String-based (error-prone)
String ifsc = "SBIN0123456";  // No validation, could be anything

// After: Type-safe with automatic validation
IfscCode ifsc = IfscCode.of("SBIN0123456");  // Validated on creation
```

### ✅ **Automatic Validation**
- **Length**: Exactly 11 characters
- **Format**: AAAA0BBBBBB (4 letters + '0' + 6 alphanumeric)
- **Reserved char**: 5th position must be '0'
- **Case normalization**: Automatically converts to uppercase
- **Whitespace trimming**: Handles user input gracefully

### ✅ **Clear Error Messages**
```java
// Invalid length
IfscCode.of("SBIN01234");
// ❌ "IFSC code must be exactly 11 characters. Provided: 'SBIN01234' (9 characters)"

// Missing reserved zero
IfscCode.of("SBIN1123456");
// ❌ "IFSC code 5th character must be '0'. Provided: 'SBIN1123456' (5th char: '1')"

// Invalid format
IfscCode.of("SB1N@123456");
// ❌ "Invalid IFSC code format. Expected: AAAA0BBBBBB (4 letters + '0' + 6 alphanumeric). Provided: 'SB1N@123456'"
```

### ✅ **Structured Data Access**
```java
IfscCode ifsc = IfscCode.of("SBIN0123456");

ifsc.getCode();       // "SBIN0123456" (full code)
ifsc.getBankCode();   // "SBIN" (State Bank of India)
ifsc.getBranchCode(); // "123456" (specific branch)

// Formatted output
ifsc.toFormattedString();
// "SBIN-0-123456 (Bank: SBIN, Branch: 123456)"
```

### ✅ **Validation Without Object Creation**
```java
// Quick validation check
if (IfscCode.isValid("HDFC0001234")) {
    // Process transfer
}

if (!IfscCode.isValid(userInput)) {
    return "Invalid IFSC code";
}
```

### ✅ **Immutable & Thread-Safe**
```java
IfscCode ifsc = IfscCode.of("SBIN0123456");
// Cannot be modified after creation
// Safe to share across threads
// Can be used as Map keys
```

## Usage Examples

### Example 1: Transfer Request
```java
// DTO automatically validates IFSC
TransferRequest request = TransferRequest.builder()
    .recipientAccountNumber("1234567890")
    .recipientBankIfsc("HDFC0001234")  // String input
    .amount(new BigDecimal("5000"))
    .build();

// Service layer gets validated object
IfscCode ifsc = request.getRecipientIfsc();  // Throws if invalid
System.out.println("Sending to bank: " + ifsc.getBankCode());
```

### Example 2: Service Layer Processing
```java
// AtmTransactionService.java
IfscCode recipientIfsc = request.getRecipientIfsc();  // Validated

if (recipientIfsc == null) {
    throw new RuntimeException("IFSC code required for inter-bank transfers");
}

log.info("Inter-bank transfer: Bank={}, Branch={}", 
    recipientIfsc.getBankCode(), 
    recipientIfsc.getBranchCode());

// Pass to Card Network
cardNetworkClient.processFundTransfer(
    cardNumber,
    pin,
    accountNumber,
    recipientIfsc.getCode(),  // Clean, validated string
    amount,
    currency,
    atmId,
    remarks
);
```

### Example 3: Audit Trail
```java
String auditMessage = String.format(
    "Transfer to Bank: %s, Branch: %s - Network Ref: %s",
    ifsc.getBankCode(),
    ifsc.getBranchCode(),
    networkRefId
);
// "Transfer to Bank: SBIN, Branch: 123456 - Network Ref: TXN-ABC123"
```

### Example 4: User Input Handling
```java
// Handles common user input issues
IfscCode.of("  sbin0123456  ");  // ✅ Normalized to "SBIN0123456"
IfscCode.of("SBIN0123456");       // ✅ Valid
IfscCode.of("hdfc0ABC123");       // ✅ Alphanumeric branch code OK

// Rejects invalid input with clear messages
IfscCode.of("SBIN-0-123456");     // ❌ Invalid format (hyphens)
IfscCode.of("SBIN123456");        // ❌ Too short
IfscCode.of("12340123456");       // ❌ Numbers in bank code
```

## Major Indian Banks Supported
```java
IfscCode.of("SBIN0123456");  // State Bank of India
IfscCode.of("HDFC0001234");  // HDFC Bank
IfscCode.of("ICIC0001234");  // ICICI Bank
IfscCode.of("PUNB0123456");  // Punjab National Bank
IfscCode.of("BARB0123456");  // Bank of Baroda
IfscCode.of("AXIS0001234");  // Axis Bank
IfscCode.of("KKBK0001234");  // Kotak Mahindra Bank
IfscCode.of("YESB0001234");  // Yes Bank
// ... and all other Indian banks
```

## Benefits

### 1. **Fail Fast**
```java
// Error caught at request parsing, not deep in business logic
IfscCode ifsc = IfscCode.of(userInput);  // Immediate validation
```

### 2. **Self-Documenting Code**
```java
// Before
public void transfer(String accountNumber, String bankId) { ... }

// After - much clearer intent
public void transfer(String accountNumber, IfscCode recipientBank) { ... }
```

### 3. **No Duplicate Validation**
```java
// Before - validation scattered everywhere
if (ifsc == null || ifsc.length() != 11 || ifsc.charAt(4) != '0') { ... }

// After - validate once at creation
IfscCode ifsc = IfscCode.of(input);  // All validation in one place
```

### 4. **Equality & Hashing Work Correctly**
```java
IfscCode ifsc1 = IfscCode.of("sbin0123456");
IfscCode ifsc2 = IfscCode.of("SBIN0123456");

ifsc1.equals(ifsc2);  // ✅ true (normalized)

// Can be used in collections
Set<IfscCode> uniqueBanks = new HashSet<>();
uniqueBanks.add(ifsc1);
uniqueBanks.add(ifsc2);  // Only stored once
```

## Integration Points

### Proto File
```protobuf
message FundTransferRequest {
  string sender_card_number = 1;
  string encrypted_pin = 2;
  string recipient_account_number = 3;
  string recipient_bank_ifsc = 4;  // String over the wire
  // ...
}
```

### DTO
```java
public static class TransferRequest {
    private String recipientBankIfsc;  // Raw string from API
    
    public IfscCode getRecipientIfsc() {
        return recipientBankIfsc != null 
            ? IfscCode.of(recipientBankIfsc)  // Validated on access
            : null;
    }
}
```

### Service
```java
IfscCode ifsc = request.getRecipientIfsc();  // Throws on invalid
cardNetworkClient.processFundTransfer(..., ifsc.getCode(), ...);
```

## Testing

Comprehensive test coverage includes:
- ✅ Valid IFSC codes (all formats)
- ✅ Invalid formats (length, reserved char, pattern)
- ✅ Case normalization
- ✅ Whitespace handling
- ✅ Null/empty/blank validation
- ✅ Equality and hashing
- ✅ Major Indian banks
- ✅ Alphanumeric branch codes
- ✅ Error message clarity

## Summary

The `IfscCode` class makes IFSC handling **super smooth** by:

1. **Type Safety**: Compile-time guarantee of valid IFSC codes
2. **Automatic Validation**: No manual if-checks scattered around
3. **Clear Errors**: Descriptive messages for invalid input
4. **Immutability**: Thread-safe and can't be corrupted
5. **Structured Access**: Easy access to bank/branch components
6. **Self-Documenting**: Code clearly shows IFSC requirements

**Before**: `String ifsc = "SBIN0123456";` (could be anything)  
**After**: `IfscCode ifsc = IfscCode.of("SBIN0123456");` (guaranteed valid) ✨
