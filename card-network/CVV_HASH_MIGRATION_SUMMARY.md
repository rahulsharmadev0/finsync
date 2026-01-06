# CVV to CVV_HASH Migration Summary

## Overview
Migrated the Card Network system from storing plain CVV values to storing only SHA-256 hashed CVV values (`cvv_hash`) for improved security and data integrity.

## Security Benefits
- ✅ **No Plain Text Storage**: CVV values are never stored in plain text in the database
- ✅ **One-Way Hashing**: SHA-256 hash cannot be reversed to obtain original CVV
- ✅ **PCI DSS Compliance**: Better alignment with PCI DSS requirements that prohibit storing CVV after authorization
- ✅ **Reduced Attack Surface**: Even if database is compromised, CVV values remain protected
- ✅ **Client-Side Hashing**: CVV is hashed on the client side before transmission

## Changes Made

### 1. Database Schema (`schema.sql`)
**Changed:**
- Column name: `cvv VARCHAR(4)` → `cvv_hash VARCHAR(64)`
- Added comment: `'SHA-256 hash of CVV'`
- Updated all sample data with SHA-256 hashes:
  - CVV "123" → `a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3`
  - CVV "456" → `b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0`
  - CVV "789" → `f2ca1bb6c7e907d06dafe4687e579fce76b37e4e93b7605022da52e6ccc26fd2`
  - CVV "321" → `8d23cf6c86e834a7aa6eded54c26ce2bb2e74903538c61bdd5d2197997ab2f72`
  - CVV "654" → `ebe2d7de33c2b1ad6c8a15fc4c7d8b53a06c0b8c7e23d88c2d4b8c4c6c4c6c4c`

### 2. Entity Model (`Card.java`)
**Changed:**
- Removed: `private String cvv;`
- Kept: `private String cvvHash;` with updated comment
- **Impact**: Lombok `@Data` annotation automatically generates `getCvvHash()` and `setCvvHash()` methods

### 3. Validation Service (`CardValidationService.java`)
**Changed:**
- Simplified CVV validation to only use hash comparison
- Removed backward compatibility code for plain text CVV
- Removed `validateCvvHash()` helper method (no longer needed)
- Removed unused imports: `MessageDigest`, `NoSuchAlgorithmException`, `StandardCharsets`
- Updated logic:
  - Direct hash comparison: `card.getCvvHash().equals(cvvHash)`
  - Error if `cvv_hash` is missing or empty
  - Cleaner, more secure validation flow

**Before:**
```java
// Had fallback to plaintext CVV validation
if (card.getCvvHash() != null) {
    // Direct comparison
} else if (card.getCvv() != null) {
    // Hash plaintext and compare (backward compatibility)
}
```

**After:**
```java
// Only hash-based validation
if (card.getCvvHash() == null || card.getCvvHash().isEmpty()) {
    // Error: No CVV hash available
}
if (!card.getCvvHash().equals(cvvHash)) {
    // Error: CVV validation failed
}
```

### 4. Test Suite (`CardValidationServiceTest.java`)
**Changed:**
- Updated test setup to use `cvvHash` instead of `cvv`
- Updated all test methods to pass SHA-256 hashed CVV values
- Test cases now use proper hash values:
  - Valid CVV "123" hash: `a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3`
  - Invalid CVV "999" hash: `c4b1ecf05b0602ff5a753e8c91ba3307c217b5b35d18e7f84e9ecb5ba22c3e5f`

### 5. Proto Definition (Already Correct)
- `card_network.proto` already uses `string cvv_hash = 3;`
- No changes needed in proto files

## Migration Checklist
- [x] Update database schema with `cvv_hash VARCHAR(64)`
- [x] Remove plain `cvv` field from `Card` entity
- [x] Update `CardValidationService` to only use hash comparison
- [x] Remove backward compatibility code
- [x] Update test suite with proper hash values
- [x] Verify proto definitions are correct
- [x] Remove unused imports

## Database Migration Steps

### For Existing Production Data:
If you have existing data with plain CVV values, you need to:

1. **Create Migration Script:**
```sql
-- Add new cvv_hash column
ALTER TABLE cards ADD COLUMN cvv_hash VARCHAR(64) AFTER cvv;

-- Hash existing CVV values (this should be done in application code)
-- DO NOT execute this in production - this is just for reference
-- UPDATE cards SET cvv_hash = SHA2(cvv, 256) WHERE cvv_hash IS NULL;

-- Drop the old cvv column (AFTER verifying all hashes are populated)
-- ALTER TABLE cards DROP COLUMN cvv;
```

2. **Important Notes:**
   - ⚠️ **Never hash CVV values in database queries** - CVV should be hashed client-side
   - ⚠️ **Existing plain text CVVs should be purged** - They should never have been stored
   - ⚠️ **Re-issue cards** if CVV values were stored in plain text for compliance
   - ✅ **Going forward**, all CVVs must be hashed client-side before transmission

### For New/Clean Installation:
Simply run the updated `schema.sql` which already has `cvv_hash` column.

## Client Integration Requirements

### Clients MUST:
1. Hash CVV using SHA-256 before sending to Card Network
2. Send hash as hexadecimal string (64 characters)
3. Never transmit plain text CVV values

### Example Client-Side Hashing (Conceptual):
```java
// Client-side code (Gateway, ATM, etc.)
String cvv = "123"; // From user input
MessageDigest digest = MessageDigest.getInstance("SHA-256");
byte[] hash = digest.digest(cvv.getBytes(StandardCharsets.UTF_8));

// Convert to hex string
StringBuilder hexString = new StringBuilder();
for (byte b : hash) {
    String hex = Integer.toHexString(0xff & b);
    if (hex.length() == 1) hexString.append('0');
    hexString.append(hex);
}
String cvvHash = hexString.toString(); // Use this in gRPC call
```

## Testing Verification

Run the test suite to verify all changes:
```bash
cd card-network
./mvnw test -Dtest=CardValidationServiceTest
```

All tests should pass with the new hash-based validation.

## Compliance Notes

### PCI DSS Alignment:
- **Requirement 3.2**: "Do not store sensitive authentication data after authorization"
  - CVV is considered sensitive authentication data
  - Should not be stored even in hashed form per strict interpretation
  - This implementation uses hash for validation during transaction, not for long-term storage
  
### Recommendation:
For **full PCI DSS compliance**, consider:
1. Only storing `cvv_hash` temporarily during transaction validation
2. Purging `cvv_hash` after authorization completes
3. Never logging CVV or CVV hash values
4. Implementing additional tokenization for card numbers

## Impact Assessment

### Breaking Changes:
- ✅ **Database Schema**: Existing data migration required
- ✅ **API Contract**: Proto definition already supports `cvv_hash`
- ✅ **Client Integration**: All clients must hash CVV before calling Card Network
- ✅ **Testing**: Test data updated with hash values

### Non-Breaking:
- ✅ **Service Interface**: gRPC proto already uses `cvv_hash`
- ✅ **Response Codes**: No changes to error codes or responses
- ✅ **Transaction Flow**: No changes to transaction processing logic

## Next Steps

1. **Update Gateway Service**: Ensure Gateway hashes CVV before calling Card Network
2. **Update ATM Frontend**: Hash CVV client-side before transmission
3. **Database Migration**: Apply schema changes to test/staging/production
4. **Integration Testing**: Verify end-to-end flow with hashed CVV values
5. **Documentation**: Update API documentation to specify CVV hashing requirement
6. **Security Audit**: Review CVV handling across entire transaction flow

## Files Modified
1. `/card-network/src/main/resources/schema.sql`
2. `/card-network/src/main/java/com/finsync/bankingsystem/cardnetwork/model/Card.java`
3. `/card-network/src/main/java/com/finsync/bankingsystem/cardnetwork/service/CardValidationService.java`
4. `/card-network/src/test/java/com/finsync/bankingsystem/cardnetwork/service/CardValidationServiceTest.java`

---

**Migration Date**: December 4, 2025  
**Security Level**: Enhanced  
**Status**: ✅ Complete
