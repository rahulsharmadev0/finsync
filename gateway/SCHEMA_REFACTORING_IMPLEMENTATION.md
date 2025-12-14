# Schema Refactoring Implementation Summary

## Overview
Comprehensive structural refactoring of the banking system database schema and Java project to implement:
1. **Address Normalization** - Reusable address table for all entities
2. **Generic Identity Verification** - Polymorphic verification system for KYC/KYB/AML

## Date: December 14, 2025
## Version: 3.0

---

## 1. Database Schema Changes

### 1.1 New Tables Created

#### Address Table
```sql
CREATE TABLE IF NOT EXISTS address (
    address_id VARCHAR(50) PRIMARY KEY,
    address_line1 VARCHAR(200) NOT NULL,
    address_line2 VARCHAR(200),
    city VARCHAR(100) NOT NULL,
    state VARCHAR(100) NOT NULL,
    postal_code VARCHAR(20) NOT NULL,
    country VARCHAR(100) NOT NULL DEFAULT 'India',
    latitude DECIMAL(10,7),
    longitude DECIMAL(10,7),
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

**Purpose**: Centralized, reusable address storage for all entities (customers, branches, ATMs, future: employees, businesses)

**Features**:
- GPS coordinates support (latitude/longitude)
- Address verification flag
- Normalized structure eliminates data duplication
- Indexed on city, state, postal_code for fast lookups

#### Identity Verification Table
```sql
CREATE TABLE IF NOT EXISTS identity_verification (
    verification_id VARCHAR(50) PRIMARY KEY,
    entity_type ENUM('CUSTOMER', 'EMPLOYEE', 'BUSINESS') NOT NULL,
    entity_id VARCHAR(50) NOT NULL,
    verification_type ENUM('KYC', 'KYB', 'AML', 'CKYC') NOT NULL,
    document_type VARCHAR(50) NOT NULL,
    document_number VARCHAR(100) NOT NULL,
    status ENUM('PENDING', 'VERIFIED', 'REJECTED', 'EXPIRED') NOT NULL DEFAULT 'PENDING',
    verified_by VARCHAR(100),
    verified_at DATETIME,
    expires_at DATETIME,
    metadata JSON,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_active_verification (entity_type, entity_id, verification_type)
);
```

**Purpose**: Generic verification system supporting multiple entity types and verification types

**Features**:
- Polymorphic design (entity_type + entity_id)
- Multiple verification types (KYC, KYB, AML, CKYC)
- Flexible metadata as JSON
- Expiration tracking for time-bound verifications
- Unique constraint ensures one active verification per type per entity

### 1.2 Tables Modified

#### Customer Table - BEFORE
```sql
-- Inline address fields
address TEXT,
city VARCHAR(100),
state VARCHAR(100),
postal_code VARCHAR(20),
country VARCHAR(100) DEFAULT 'India',

-- Inline KYC fields
kyc_status ENUM('PENDING', 'APPROVED', 'REJECTED', 'INCOMPLETE') DEFAULT 'PENDING',
kyc_approved_date DATETIME,
kyc_document_type VARCHAR(50),
kyc_document_number VARCHAR(100),
```

#### Customer Table - AFTER
```sql
-- Address normalized
address_id VARCHAR(50) COMMENT 'Reference to address table (optional during registration)',
FOREIGN KEY (address_id) REFERENCES address(address_id) ON DELETE SET NULL,

-- KYC moved to identity_verification table
-- (No inline KYC fields)
```

**Changes**:
- ✅ Removed 5 inline address fields → 1 addressId FK
- ✅ Removed 4 inline KYC fields → Use identity_verification table
- ✅ Cleaner table structure, focused on customer data only

####Branch Table - BEFORE
```sql
address_line1 VARCHAR(200) NOT NULL,
address_line2 VARCHAR(200),
city VARCHAR(50) NOT NULL,
state VARCHAR(50) NOT NULL,
postal_code VARCHAR(10) NOT NULL,
country VARCHAR(50) NOT NULL DEFAULT 'India',
```

#### Branch Table - AFTER
```sql
address_id VARCHAR(50) NOT NULL COMMENT 'Reference to address table',
FOREIGN KEY (address_id) REFERENCES address(address_id) ON DELETE RESTRICT,
```

**Changes**:
- ✅ Removed 6 inline address fields → 1 addressId FK
- ✅ Removed redundant indexes (city, state, postal_code now in address table)

#### ATM Table - BEFORE
```sql
address TEXT,
latitude DECIMAL(10,7),
longitude DECIMAL(10,7),
```

#### ATM Table - AFTER
```sql
address_id VARCHAR(50) NOT NULL COMMENT 'Reference to address table',
FOREIGN KEY (address_id) REFERENCES address(address_id) ON DELETE RESTRICT,
```

**Changes**:
- ✅ Removed 3 inline location fields → 1 addressId FK
- ✅ GPS coordinates now in address table

---

## 2. Java Entity Changes

### 2.1 New Entities Created

#### Address.java
```java
@Table("address")
public class Address implements Persistable<String> {
    private String addressId;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String state;
    private String postalCode;
    private String country;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private Boolean isVerified;
    // ... audit fields
}
```

**Features**:
- Reusable across all entities
- Helper methods: `getFormattedAddress()`, `hasGPSCoordinates()`
- Implements `Persistable<String>` for insert/update control

#### IdentityVerification.java
```java
@Table("identity_verification")
public class Identity Verification implements Persistable<String> {
    private String verificationId;
    private EntityType entityType;
    private String entityId;
    private VerificationType verificationType;
    private String documentType;
    private String documentNumber;
    private VerificationStatus status;
    private String verifiedBy;
    private LocalDateTime verifiedAt;
    private LocalDateTime expiresAt;
    private String metadata; // JSON string
    // ... audit fields
    
    // Nested enums
    enum EntityType { CUSTOMER, EMPLOYEE, BUSINESS }
    enum VerificationType { KYC, KYB, AML, CKYC }
    enum VerificationStatus { PENDING, VERIFIED, REJECTED, EXPIRED }
}
```

**Features**:
- Polymorphic verification system
- Helper methods: `isValid()`, `isExpired()`
- Supports multiple entity types and verification types

### 2.2 Entities Modified

#### Customer.java - BEFORE
```java
// Inline address fields
private String address;
private String city;
private String state;
private String postalCode;
private String country;

// Inline KYC fields
private KycStatus kycStatus;
private LocalDateTime kycApprovedDate;
private String kycDocumentType;
private String kycDocumentNumber;
```

#### Customer.java - AFTER
```java
// Address reference
private String addressId;

// KYC removed - use IdentityVerification table
// KycStatus enum marked @Deprecated for backwards compatibility
```

**Changes**:
- ✅ Removed 5 address fields → 1 addressId FK
- ✅ Removed 4 KYC fields → Use IdentityVerification relationship
- ✅ KycStatus enum deprecated (kept for migration compatibility)

#### Branch.java - BEFORE
```java
private String addressLine1;
private String addressLine2;
private String city;
private String state;
private String postalCode;
private String country;
```

#### Branch.java - AFTER
```java
private String addressId;
```

**Changes**:
- ✅ Removed 6 address fields → 1 addressId FK

#### Atm.java - BEFORE
```java
private String address;
private BigDecimal latitude;
private BigDecimal longitude;
```

#### Atm.java - AFTER
```java
private String addressId;
```

**Changes**:
- ✅ Removed 3 location fields → 1 addressId FK
- ✅ GPS coordinates now in Address entity

---

## 3. Repository Changes

### 3.1 New Repositories Created

#### AddressRepository.java
```java
public interface AddressRepository extends ListCrudRepository<Address, String> {
    List<Address> findByCity(String city);
    List<Address> findByState(String state);
    List<Address> findByPostalCode(String postalCode);
    List<Address> findByCityAndState(String city, String state);
    List<Address> findVerifiedAddresses();
    List<Address> findAddressesWithGPS();
    List<Address> findVerifiedAddressesByCity(String city);
}
```

#### IdentityVerificationRepository.java
```java
public interface IdentityVerificationRepository extends ListCrudRepository<IdentityVerification, String> {
    List<IdentityVerification> findByEntity(EntityType entityType, String entityId);
    Optional<IdentityVerification> findByEntityAndType(EntityType entityType, String entityId, VerificationType verificationType);
    List<IdentityVerification> findByStatus(VerificationStatus status);
    List<IdentityVerification> findPendingByEntityType(EntityType entityType);
    List<IdentityVerification> findExpiredVerifications();
    List<IdentityVerification> findExpiringSoon(int days);
    List<IdentityVerification> findVerifiedCustomerKYC();
    boolean hasValidVerification(EntityType entityType, String entityId, VerificationType verificationType);
    List<IdentityVerification> findByDocumentType(String documentType);
    Optional<IdentityVerification> findByDocumentNumber(String documentNumber);
    void deleteByEntity(EntityType entityType, String entityId);
}
```

### 3.2 Repositories To Be Updated

**CustomerRepository**: No changes needed (queries still work with addressId FK)
**BranchRepository**: No changes needed
**AtmRepository**: No changes needed

---

## 4. Service Layer Changes Required

### 4.1 Services To Be Updated

#### CustomerService
**Changes Needed**:
1. Create Address entity before creating Customer
2. Create IdentityVerification records for KYC
3. Update `createCustomer()` method:
   ```java
   // OLD: Set inline address fields
   customer.setAddress(request.getAddress().getStreet());
   customer.setCity(request.getAddress().getCity());
   // ...
   
   // NEW: Create Address entity first
   Address address = Address.builder()
       .addressId(UUID.randomUUID().toString())
       .addressLine1(request.getAddress().getStreet())
       .city(request.getAddress().getCity())
       // ...
       .build();
   Address savedAddress = addressRepository.save(address);
   customer.setAddressId(savedAddress.getAddressId());
   ```

4. Update `updateCustomer()` method to handle address updates
5. Remove KYC status checks, replace with IdentityVerification queries

#### BranchService
**Changes Needed**:
1. Create Address entity before creating Branch
2. Update `createBranch()` method to create address first
3. Update `updateBranch()` method to handle address updates
4. Update DTOs to work with addressId

#### AtmService (if exists)
**Changes Needed**:
1. Create Address entity with GPS coordinates
2. Update CRUD operations to handle address relationship

### 4.2 New Services To Create

#### AddressService (Optional)
Helper service for address management:
- `createAddress(AddressDTO dto)`
- `updateAddress(String addressId, AddressDTO dto)`
- `verifyAddress(String addressId)`
- `findNearbyAddresses(BigDecimal lat, BigDecimal lng, double radiusKm)`

#### IdentityVerificationService
Core verification service:
- `createVerification(EntityType type, String entityId, VerificationType verType, DocumentDTO doc)`
- `verifyDocument(String verificationId, String verifiedBy)`
- `rejectVerification(String verificationId, String reason)`
- `checkVerificationStatus(EntityType type, String entityId, VerificationType verType)`
- `getCustomerKYCStatus(String customerId)` - Replaces old KYC methods
- `renewExpiredVerification(String verificationId)`

---

## 5. DTO Changes Required

### 5.1 DTOs To Be Updated

#### CreateCustomerRequest
**Current**:
```java
public static class AddressDetails {
    private String street;
    private String city;
    private String state;
    private String postalCode;
    private String country;
}
```

**Keep As Is** - Service layer will handle Address entity creation

#### CustomerResponse
**Changes Needed**:
```java
// Option 1: Flatten address (requires service to fetch Address)
private String addressLine1;
private String addressLine2;
private String city;
private String state;
private String postalCode;
private String country;

// Option 2: Nest address (requires service to fetch Address)
private AddressResponse address;

// Option 3: Just include addressId (client fetches separately)
private String addressId;
```

**Recommendation**: Option 2 (nested) for better API design

#### New DTOs To Create

**AddressResponse**:
```java
public class AddressResponse {
    private String addressId;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String state;
    private String postalCode;
    private String country;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private Boolean isVerified;
}
```

**IdentityVerificationResponse**:
```java
public class IdentityVerificationResponse {
    private String verificationId;
    private String entityType;
    private String entityId;
    private String verificationType;
    private String documentType;
    private String documentNumber; // Masked in response
    private String status;
    private String verifiedBy;
    private LocalDateTime verifiedAt;
    private LocalDateTime expiresAt;
}
```

**KYCStatusResponse** (for backwards compatibility):
```java
public class KYCStatusResponse {
    private String customerId;
    private String status; // PENDING, VERIFIED, REJECTED, EXPIRED
    private LocalDateTime verifiedAt;
    private LocalDateTime expiresAt;
    private List<IdentityVerificationResponse> verifications;
}
```

---

## 6. Data Migration Strategy

### 6.1 Sample Data Migration Steps

**Phase 1: Create Address Records**
```sql
-- Extract unique addresses from customer table
INSERT INTO address (address_id, address_line1, city, state, postal_code, country)
SELECT 
    CONCAT('ADDR-CUST-', customer_id) as address_id,
    address as address_line1,
    city,
    state,
    postal_code,
    COALESCE(country, 'India') as country
FROM customer
WHERE address IS NOT NULL;

-- Extract addresses from branch table
INSERT INTO address (address_id, address_line1, address_line2, city, state, postal_code, country)
SELECT 
    CONCAT('ADDR-BRANCH-', branch_id) as address_id,
    address_line1,
    address_line2,
    city,
    state,
    postal_code,
    country
FROM branch;

-- Extract addresses from atm table (parse address TEXT field)
-- This requires custom parsing logic
```

**Phase 2: Update Foreign Keys**
```sql
-- Update customer records with address_id
UPDATE customer c
SET address_id = CONCAT('ADDR-CUST-', c.customer_id)
WHERE c.address IS NOT NULL;

-- Update branch records
UPDATE branch b
SET address_id = CONCAT('ADDR-BRANCH-', b.branch_id);

-- Update atm records
UPDATE atm a
SET address_id = CONCAT('ADDR-ATM-', a.atm_id)
WHERE a.address IS NOT NULL;
```

**Phase 3: Migrate KYC to Identity Verification**
```sql
INSERT INTO identity_verification (
    verification_id,
    entity_type,
    entity_id,
    verification_type,
    document_type,
    document_number,
    status,
    verified_at
)
SELECT 
    CONCAT('VER-', customer_id) as verification_id,
    'CUSTOMER' as entity_type,
    customer_id as entity_id,
    'KYC' as verification_type,
    COALESCE(kyc_document_type, 'UNKNOWN') as document_type,
    COALESCE(kyc_document_number, '') as document_number,
    CASE kyc_status
        WHEN 'APPROVED' THEN 'VERIFIED'
        WHEN 'REJECTED' THEN 'REJECTED'
        WHEN 'INCOMPLETE' THEN 'PENDING'
        ELSE 'PENDING'
    END as status,
    kyc_approved_date as verified_at
FROM customer
WHERE kyc_document_type IS NOT NULL;
```

**Phase 4: Verify and Drop Old Columns**
```sql
-- Verify all records have address_id
SELECT COUNT(*) FROM customer WHERE address IS NOT NULL AND address_id IS NULL;
SELECT COUNT(*) FROM branch WHERE address_id IS NULL;
SELECT COUNT(*) FROM atm WHERE address IS NOT NULL AND address_id IS NULL;

-- If all zero, safe to drop columns
ALTER TABLE customer 
    DROP COLUMN address,
    DROP COLUMN city,
    DROP COLUMN state,
    DROP COLUMN postal_code,
    DROP COLUMN country,
    DROP COLUMN kyc_status,
    DROP COLUMN kyc_approved_date,
    DROP COLUMN kyc_document_type,
    DROP COLUMN kyc_document_number;

ALTER TABLE branch
    DROP COLUMN address_line1,
    DROP COLUMN address_line2,
    DROP COLUMN city,
    DROP COLUMN state,
    DROP COLUMN postal_code,
    DROP COLUMN country;

ALTER TABLE atm
    DROP COLUMN address,
    DROP COLUMN latitude,
    DROP COLUMN longitude;
```

### 6.2 Sample Data Files To Update

**data-hdfc.sql** and **data-sbi.sql**:
1. Add INSERT statements for address table
2. Update customer INSERT to use address_id
3. Update branch INSERT to use address_id
4. Update atm INSERT to use address_id
5. Add INSERT statements for identity_verification (KYC records)

---

## 7. Benefits of This Refactoring

### 7.1 Technical Benefits
1. **Data Normalization**: Eliminated data duplication across tables
2. **Referential Integrity**: Foreign key constraints ensure data consistency
3. **Extensibility**: Easy to add new entities (employees, businesses) using same address table
4. **Flexibility**: Generic verification system supports multiple verification types
5. **Performance**: Better indexing strategy, reduced table width
6. **Maintainability**: Centralized address and verification logic

### 7.2 Business Benefits
1. **Reusability**: One address serves multiple entities (customer's home = branch location = ATM location)
2. **Audit Trail**: Comprehensive verification history for compliance
3. **Scalability**: Support for multiple verification types (KYC, KYB, AML, CKYC)
4. **Future-Proof**: Easy to add new verification types without schema changes
5. **Compliance**: Better tracking of verification status and expiry for regulatory requirements

### 7.3 Code Quality Benefits
1. **Single Responsibility**: Each entity focuses on its core data
2. **DRY Principle**: Address logic in one place
3. **Type Safety**: Enums for entity types, verification types, status
4. **Testability**: Easier to test address and verification logic separately
