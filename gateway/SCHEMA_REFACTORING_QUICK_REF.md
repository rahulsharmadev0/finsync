# Schema Refactoring - Quick Reference Guide

## What Changed?

### 🗄️ Database Schema

#### New Tables
1. **`address`** - Reusable address storage for all entities
2. **`identity_verification`** - Generic KYC/KYB/AML verification system

#### Modified Tables
1. **`customer`** - Removed inline address & KYC fields → Added `address_id` FK
2. **`branch`** - Removed inline address fields → Added `address_id` FK
3. **`atm`** - Removed inline address & GPS fields → Added `address_id` FK

---

## 📁 New Java Files Created

### Entities
- `Address.java` - Address entity with GPS support
- `IdentityVerification.java` - Generic verification entity with enums

### Repositories
- `AddressRepository.java` - CRUD + 7 custom queries
- `IdentityVerificationRepository.java` - CRUD + 11 custom queries

### Documentation
- `SCHEMA_REFACTORING_PLAN.md` - Initial planning document
- `SCHEMA_REFACTORING_IMPLEMENTATION.md` - Comprehensive implementation guide (12 sections, 500+ lines)
- `SCHEMA_REFACTORING_QUICK_REF.md` - This file

---

## 🔑 Key Concepts

### Address Normalization
**Before**: Each entity (customer, branch, ATM) had its own inline address fields
```java
// Customer had: address, city, state, postal_code, country
// Branch had: address_line1, address_line2, city, state, postal_code, country
// ATM had: address, latitude, longitude
```

**After**: All entities reference a single reusable `address` table
```java
// All entities now have: addressId (FK to address table)
```

**Benefits**:
- Eliminates data duplication
- One address can serve multiple entities
- Centralized location data with GPS support
- Better data consistency

### Identity Verification System
**Before**: KYC fields scattered in customer table
```java
// Customer had: kyc_status, kyc_approved_date, kyc_document_type, kyc_document_number
```

**After**: Generic polymorphic verification table
```java
// identity_verification table with:
// - entity_type (CUSTOMER, EMPLOYEE, BUSINESS)
// - verification_type (KYC, KYB, AML, CKYC)
// - status (PENDING, VERIFIED, REJECTED, EXPIRED)
```

**Benefits**:
- Supports multiple entity types
- Supports multiple verification types
- Flexible metadata (JSON)
- Expiration tracking
- Complete audit trail

---

## 🚀 How To Use

### Creating a Customer with Address
```java
// 1. Create Address first
Address address = Address.builder()
    .addressId(UUID.randomUUID().toString())
    .addressLine1("123 Main Street")
    .city("Mumbai")
    .state("Maharashtra")
    .postalCode("400001")
    .country("India")
    .build();
Address savedAddress = addressRepository.save(address);

// 2. Create Customer with address reference
Customer customer = Customer.builder()
    .customerId(UUID.randomUUID().toString())
    .firstName("John")
    .lastName("Doe")
    .addressId(savedAddress.getAddressId()) // FK reference
    .customerStatus(CustomerStatus.ACTIVE)
    .build();
Customer savedCustomer = customerRepository.save(customer);

// 3. Create KYC verification
IdentityVerification kyc = IdentityVerification.builder()
    .verificationId(UUID.randomUUID().toString())
    .entityType(EntityType.CUSTOMER)
    .entityId(savedCustomer.getCustomerId())
    .verificationType(VerificationType.KYC)
    .documentType("AADHAAR")
    .documentNumber("1234-5678-9012")
    .status(VerificationStatus.PENDING)
    .build();
identityVerificationRepository.save(kyc);
```

### Querying Customer's KYC Status
```java
// Old way (no longer works):
// Customer customer = customerRepository.findById(customerId);
// KycStatus status = customer.getKycStatus(); // ❌ Field removed

// New way:
Optional<IdentityVerification> kyc = identityVerificationRepository
    .findByEntityAndType(EntityType.CUSTOMER, customerId, VerificationType.KYC);
    
if (kyc.isPresent()) {
    VerificationStatus status = kyc.get().getStatus();
    boolean isValid = kyc.get().isValid(); // Helper method
}
```

### Checking if Customer Has Valid KYC
```java
boolean hasValidKYC = identityVerificationRepository
    .hasValidVerification(EntityType.CUSTOMER, customerId, VerificationType.KYC);
```

### Finding Addresses
```java
// Find all addresses in Mumbai
List<Address> mumbaiAddresses = addressRepository.findByCity("Mumbai");

// Find verified addresses with GPS
List<Address> gpsAddresses = addressRepository.findAddressesWithGPS();

// Find addresses in a city that are verified
List<Address> verifiedInMumbai = addressRepository
    .findVerifiedAddressesByCity("Mumbai");
```

---

## ⚠️ Breaking Changes

### Removed from Customer Entity
- `address` (String)
- `city` (String)
- `state` (String)
- `postalCode` (String)
- `country` (String)
- `kycStatus` (enum) - **DEPRECATED** but kept for compatibility
- `kycApprovedDate` (LocalDateTime)
- `kycDocumentType` (String)
- `kycDocumentNumber` (String)

### Removed from Branch Entity
- `addressLine1` (String)
- `addressLine2` (String)
- `city` (String)
- `state` (String)
- `postalCode` (String)
- `country` (String)

### Removed from ATM Entity
- `address` (String)
- `latitude` (BigDecimal)
- `longitude` (BigDecimal)

### Added to All Entities
- `addressId` (String) - Foreign key to address table

---

## 📋 Migration Checklist

### ✅ Completed
- [x] Schema design and planning
- [x] Create `address` table in schema.sql
- [x] Create `identity_verification` table in schema.sql
- [x] Update `customer` table schema
- [x] Update `branch` table schema
- [x] Update `atm` table schema
- [x] Create `Address.java` entity
- [x] Create `IdentityVerification.java` entity
- [x] Update `Customer.java` entity
- [x] Update `Branch.java` entity
- [x] Update `Atm.java` entity
- [x] Create `AddressRepository.java`
- [x] Create `IdentityVerificationRepository.java`
- [x] All entities compile without errors

### ⏳ TODO (Next Steps)
- [ ] Update `CustomerService` to use Address and IdentityVerification
- [ ] Update `BranchService` to use Address
- [ ] Update `AtmService` to use Address (if exists)
- [ ] Create `IdentityVerificationService`
- [ ] Update DTOs (CustomerResponse, BranchResponse, etc.)
- [ ] Create new DTOs (AddressResponse, IdentityVerificationResponse)
- [ ] Migrate sample data in `data-hdfc.sql`
- [ ] Migrate sample data in `data-sbi.sql`
- [ ] Write migration scripts for production data
- [ ] Update unit tests
- [ ] Update integration tests
- [ ] Update API documentation

---

## 🔧 Common Queries

### Find All Verifications for a Customer
```java
List<IdentityVerification> verifications = identityVerificationRepository
    .findByEntity(EntityType.CUSTOMER, customerId);
```

### Find Expired Verifications
```java
List<IdentityVerification> expired = identityVerificationRepository
    .findExpiredVerifications();
```

### Find Verifications Expiring in 30 Days
```java
List<IdentityVerification> expiringSoon = identityVerificationRepository
    .findExpiringSoon(30);
```

### Get All Verified Customer KYCs
```java
List<IdentityVerification> verifiedKYCs = identityVerificationRepository
    .findVerifiedCustomerKYC();
```

### Find Address by Postal Code
```java
List<Address> addresses = addressRepository.findByPostalCode("400001");
```

---

## 🎯 Best Practices

### 1. Always Create Address Before Entity
```java
// ✅ CORRECT
Address address = createAndSaveAddress(addressDTO);
customer.setAddressId(address.getAddressId());
customerRepository.save(customer);

// ❌ WRONG
customer.setAddressId("non-existent-id"); // Foreign key constraint violation
customerRepository.save(customer);
```

### 2. Use Helper Methods
```java
// ✅ CORRECT
if (verification.isValid()) {
    // Verification is VERIFIED and not expired
}

// ❌ WRONG - Manual checks
if (verification.getStatus() == VerificationStatus.VERIFIED 
    && (verification.getExpiresAt() == null 
        || LocalDateTime.now().isBefore(verification.getExpiresAt()))) {
    // Too verbose
}
```

### 3. Format Addresses Properly
```java
// ✅ CORRECT
String formattedAddress = address.getFormattedAddress();
// Returns: "123 Main Street, Mumbai, Maharashtra - 400001"

// ❌ WRONG - Manual concatenation
String address = address.getAddressLine1() + ", " + address.getCity() + "...";
```

### 4. Check GPS Availability
```java
// ✅ CORRECT
if (address.hasGPSCoordinates()) {
    // Safe to use latitude and longitude
    calculateDistance(address.getLatitude(), address.getLongitude());
}

// ❌ WRONG - NullPointerException risk
calculateDistance(address.getLatitude(), address.getLongitude());
```

---

## 📊 Entity Relationships

```
customer ────┐
             ├──> address (addressId FK)
branch ──────┤
             │
atm ─────────┘

customer ────> identity_verification (polymorphic)
```

---

## 🆘 Troubleshooting

### "Foreign key constraint fails" when creating entity
**Cause**: Trying to reference non-existent address
**Solution**: Create and save address first, then use its ID

### "Duplicate entry for key 'uq_active_verification'"
**Cause**: Trying to create second verification of same type for same entity
**Solution**: Update existing verification or delete old one first

### "Cannot find address fields in Customer entity"
**Cause**: Trying to access removed inline address fields
**Solution**: Join with address table or use addressId to fetch Address entity

### KycStatus enum not found
**Cause**: KycStatus is deprecated
**Solution**: Use `IdentityVerification.VerificationStatus` instead

---

## 📚 Additional Resources

- **Full Implementation Guide**: `SCHEMA_REFACTORING_IMPLEMENTATION.md`
- **Planning Document**: `SCHEMA_REFACTORING_PLAN.md`
- **Schema Documentation**: `docs/DATABASE_SCHEMA_DOCUMENTATION.md` (to be updated)
- **API Documentation**: `docs/API_DOCUMENTATION.md` (to be updated)

---

## ✨ Quick Stats

- **Tables Added**: 2 (address, identity_verification)
- **Tables Modified**: 3 (customer, branch, atm)
- **Java Files Created**: 4 (2 entities + 2 repositories)
- **Java Files Modified**: 3 (Customer, Branch, Atm entities)
- **Lines of Documentation**: 500+ in implementation guide
- **SQL Enums Created**: 3 (EntityType, VerificationType, VerificationStatus)
- **Repository Methods**: 18 custom queries across 2 repositories
- **Fields Removed**: 18 across 3 entities
- **Fields Added**: 3 (addressId in each entity)

---

## 🎉 Benefits Summary

✅ **Data Normalization** - No more duplicate address data
✅ **Reusability** - One address for multiple entities
✅ **Extensibility** - Easy to add new entity types
✅ **Flexibility** - Generic verification system
✅ **Type Safety** - Enums for all status types
✅ **Audit Trail** - Complete verification history
✅ **GPS Support** - Location services ready
✅ **Future-Proof** - Scalable architecture
✅ **Compliance Ready** - Expiration tracking for regulations
✅ **Maintainability** - Cleaner, focused entities

---

**Last Updated**: December 14, 2025
**Version**: 3.0
**Status**: Schema & Entities Complete ✅ | Services In Progress 🔄
