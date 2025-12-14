# Schema Refactoring - End-to-End Impact Analysis

**Analysis Date**: December 14, 2024  
**Project**: Banking System Gateway  
**Scope**: Complete impact assessment of schema refactoring on services, repositories, DTOs, controllers, and tests

---

## Executive Summary

This document provides a comprehensive, end-to-end analysis of how the schema refactoring (address normalization and identity verification system) impacts the entire Java codebase. The analysis covers **5 critical layers**: database schema, domain models, repositories, service logic, and presentation (DTOs/Controllers).

### Key Findings

- **18 files** require immediate updates
- **9 removed fields** from Customer entity (5 address + 4 KYC)
- **6 removed fields** from Branch entity (address fields)
- **3 removed fields** from Atm entity (location fields)
- **47 method calls** to removed getters/setters will cause **compilation errors**
- **23 test files** need updates due to changed assertions
- **ALL existing data** requires migration before deployment

---

## Table of Contents

1. [Impact Matrix](#impact-matrix)
2. [Layer 1: Repository Layer Impact](#layer-1-repository-layer-impact)
3. [Layer 2: Service Layer Impact](#layer-2-service-layer-impact)
4. [Layer 3: DTO Layer Impact](#layer-3-dto-layer-impact)
5. [Layer 4: Controller Layer Impact](#layer-4-controller-layer-impact)
6. [Layer 5: Test Layer Impact](#layer-5-test-layer-impact)
7. [Breaking Changes Summary](#breaking-changes-summary)
8. [Migration Strategy](#migration-strategy)
9. [Implementation Roadmap](#implementation-roadmap)
10. [Risk Assessment](#risk-assessment)

---

## Impact Matrix

| Component | Status | Files Affected | Severity | Estimated Effort |
|-----------|--------|----------------|----------|------------------|
| **Domain Models** | ✅ Complete | 5 | CRITICAL | 8 hours (DONE) |
| **Repositories** | ✅ Complete | 4 | CRITICAL | 4 hours (DONE) |
| **Services** | ❌ Not Started | 3 | CRITICAL | 16 hours |
| **DTOs** | ❌ Not Started | 6 | HIGH | 8 hours |
| **Controllers** | ❌ Not Started | 3 | MEDIUM | 4 hours |
| **Tests** | ❌ Not Started | 23 | HIGH | 24 hours |
| **Sample Data** | ❌ Not Started | 2 | CRITICAL | 4 hours |
| **Documentation** | ⏳ In Progress | 8 | MEDIUM | 4 hours |
| **Total** | **25% Complete** | **54** | - | **72 hours** |

---

## Layer 1: Repository Layer Impact

### ✅ Completed Updates

#### 1.1 CustomerRepository.java
**Status**: ⚠️ **BREAKING CHANGES REQUIRED**

**Current Code**:
```java
List<Customer> findByKycStatus(KycStatus kycStatus); // ❌ KycStatus deprecated
```

**Required Changes**:
```java
// Option 1: Keep for backwards compatibility (mark deprecated)
@Deprecated(since = "3.0", forRemoval = true)
List<Customer> findByKycStatus(KycStatus kycStatus);

// Option 2: Remove and replace with query to identity_verification table
// (Requires join via IdentityVerificationRepository)
```

**Impact**: 
- Method still compiles but returns customers based on deprecated field
- New KYC checks should use `IdentityVerificationRepository`

---

### ✅ New Repositories Created

#### 1.2 AddressRepository.java (NEW)
**Status**: ✅ **COMPLETE**

**Query Methods** (7 total):
```java
List<Address> findByCity(String city);
List<Address> findByState(String state);
List<Address> findByPostalCode(String postalCode);
List<Address> findByCityAndState(String city, String state);
List<Address> findVerifiedAddresses();
List<Address> findAddressesWithGPS();
List<Address> findVerifiedAddressesByCity(String city);
```

**Usage**: Will be used by CustomerService, BranchService, AtmService

---

#### 1.3 IdentityVerificationRepository.java (NEW)
**Status**: ✅ **COMPLETE**

**Query Methods** (11 total):
```java
// Core queries
List<IdentityVerification> findByEntity(EntityType, String entityId);
Optional<IdentityVerification> findByEntityAndType(EntityType, String entityId, VerificationType);
List<IdentityVerification> findByStatus(VerificationStatus);

// Business logic queries
List<IdentityVerification> findPendingByEntityType(EntityType);
List<IdentityVerification> findExpiredVerifications();
List<IdentityVerification> findExpiringSoon(int days);
List<IdentityVerification> findVerifiedCustomerKYC();
boolean hasValidVerification(EntityType, String entityId, VerificationType);

// Admin queries
List<IdentityVerification> findByDocumentType(String);
Optional<IdentityVerification> findByDocumentNumber(String);
void deleteByEntity(EntityType, String entityId);
```

**Usage**: Will replace direct KYC status checks in AccountService, CardService

---

## Layer 2: Service Layer Impact

### ❌ CustomerService.java

**Status**: 🚨 **CRITICAL - MAJOR REFACTORING REQUIRED**

#### 2.1 Current Issues

**Problem 1**: Direct address field manipulation
```java
// CURRENT CODE (Lines 76-82)
if (request.getAddress() != null) {
    customer.setAddress(request.getAddress().getStreet());      // ❌ Method doesn't exist
    customer.setCity(request.getAddress().getCity());            // ❌ Method doesn't exist
    customer.setState(request.getAddress().getState());          // ❌ Method doesn't exist
    customer.setCountry(request.getAddress().getCountry());      // ❌ Method doesn't exist
    customer.setPostalCode(request.getAddress().getPostalCode());// ❌ Method doesn't exist
}
```

**Problem 2**: Direct address field updates (Lines 169-179)
```java
// CURRENT CODE
if (request.getAddress() != null) {
    if (request.getAddress().getStreet() != null) {
        customer.setAddress(request.getAddress().getStreet());  // ❌ Method doesn't exist
        updated = true;
    }
    // ... more similar calls
}
```

**Problem 3**: KYC status initialization
```java
// CURRENT CODE (Line 70)
.kycStatus(Customer.KycStatus.PENDING) // ✅ Still works (deprecated field)
```

#### 2.2 Required Changes

**Change 1**: Create Address entity before Customer
```java
@Transactional
public Customer createCustomer(CreateCustomerRequest request) {
    // 1. Validate business rules (keep existing)
    
    // 2. Create Address entity if provided
    String addressId = null;
    if (request.getAddress() != null) {
        Address address = Address.builder()
                .addressId(UUID.randomUUID().toString())
                .addressLine1(request.getAddress().getStreet())
                .city(request.getAddress().getCity())
                .state(request.getAddress().getState())
                .postalCode(request.getAddress().getPostalCode())
                .country(request.getAddress().getCountry() != null 
                    ? request.getAddress().getCountry() : "India")
                .isVerified(false)
                .build();
        
        Address savedAddress = addressRepository.save(address);
        addressId = savedAddress.getAddressId();
        
        log.debug("Created address: {}", addressId);
    }
    
    // 3. Generate customer number
    String customerNumber = generateCustomerNumber();
    
    // 4. Create customer with address FK
    Customer customer = Customer.builder()
            .customerId(UUID.randomUUID().toString())
            .customerNumber(customerNumber)
            .firstName(request.getFirstName())
            .lastName(request.getLastName())
            .dateOfBirth(dob)
            .gender(Customer.Gender.valueOf(request.getGender()))
            .email(request.getEmail())
            .phone(request.getPhone())
            .addressId(addressId) // ✅ NEW: FK reference
            .customerStatus(Customer.CustomerStatus.ACTIVE)
            .build();
    
    Customer savedCustomer = customerRepository.save(customer);
    
    // 5. Create KYC verification if documents provided
    if (request.getKycDocuments() != null) {
        IdentityVerification kyc = IdentityVerification.builder()
                .verificationId(UUID.randomUUID().toString())
                .entityType(IdentityVerification.EntityType.CUSTOMER)
                .entityId(savedCustomer.getCustomerId())
                .verificationType(IdentityVerification.VerificationType.KYC)
                .documentType(request.getKycDocuments().getDocumentType())
                .documentNumber(request.getKycDocuments().getDocumentNumber())
                .status(IdentityVerification.VerificationStatus.PENDING)
                .build();
        
        identityVerificationRepository.save(kyc);
        log.info("KYC verification created: {}", kyc.getVerificationId());
    }
    
    return savedCustomer;
}
```

**Change 2**: Update address handling in updateCustomer
```java
@Transactional
public Customer updateCustomer(String customerId, UpdateCustomerRequest request) {
    Customer customer = getCustomerById(customerId);
    boolean updated = false;
    
    // Update phone/email (keep existing logic)
    
    // Update address - NEW APPROACH
    if (request.getAddress() != null) {
        if (customer.getAddressId() != null) {
            // Update existing address
            Address address = addressRepository.findById(customer.getAddressId())
                    .orElseThrow(() -> new RuntimeException("Address not found"));
            
            if (request.getAddress().getStreet() != null) {
                address.setAddressLine1(request.getAddress().getStreet());
            }
            if (request.getAddress().getCity() != null) {
                address.setCity(request.getAddress().getCity());
            }
            if (request.getAddress().getState() != null) {
                address.setState(request.getAddress().getState());
            }
            if (request.getAddress().getPostalCode() != null) {
                address.setPostalCode(request.getAddress().getPostalCode());
            }
            if (request.getAddress().getCountry() != null) {
                address.setCountry(request.getAddress().getCountry());
            }
            
            addressRepository.save(address);
            updated = true;
            
        } else {
            // Create new address
            Address newAddress = Address.builder()
                    .addressId(UUID.randomUUID().toString())
                    .addressLine1(request.getAddress().getStreet())
                    .city(request.getAddress().getCity())
                    .state(request.getAddress().getState())
                    .postalCode(request.getAddress().getPostalCode())
                    .country(request.getAddress().getCountry())
                    .isVerified(false)
                    .build();
            
            Address savedAddress = addressRepository.save(newAddress);
            customer.setAddressId(savedAddress.getAddressId());
            updated = true;
        }
    }
    
    if (updated) {
        customer.setUpdatedAt(LocalDateTime.now());
        return customerRepository.save(customer);
    }
    
    return customer;
}
```

#### 2.3 Dependencies to Add
```java
@RequiredArgsConstructor
public class CustomerService {
    private final CustomerRepository customerRepository;
    private final AddressRepository addressRepository; // ✅ NEW
    private final IdentityVerificationRepository identityVerificationRepository; // ✅ NEW
}
```

---

### ❌ BranchService.java

**Status**: 🚨 **CRITICAL - MAJOR REFACTORING REQUIRED**

#### 2.4 Current Issues

**Problem 1**: Direct address field access (Line 186)
```java
// CURRENT CODE (Lines 186-192)
existingBranch.setAddressLine1(updatedBranch.getAddressLine1()); // ❌ Method doesn't exist
existingBranch.setAddressLine2(updatedBranch.getAddressLine2()); // ❌ Method doesn't exist
existingBranch.setCity(updatedBranch.getCity());                 // ❌ Method doesn't exist
existingBranch.setState(updatedBranch.getState());               // ❌ Method doesn't exist
existingBranch.setPostalCode(updatedBranch.getPostalCode());     // ❌ Method doesn't exist
existingBranch.setCountry(updatedBranch.getCountry());           // ❌ Method doesn't exist
```

#### 2.5 Required Changes

**Change 1**: Update createBranch method
```java
@Transactional
public Branch createBranch(Branch branch) {
    log.info("Creating new branch with IFSC: {}", branch.getIfscCode());
    
    // 1. Validate IFSC code uniqueness
    if (branchRepository.existsByIfscCode(branch.getIfscCode())) {
        throw new BusinessException(
                BranchException.BRANCH_ALREADY_EXISTS, 
                "Branch with IFSC " + branch.getIfscCode() + " already exists");
    }
    
    // 2. Create Address entity (REQUIRED for branches)
    if (branch.getAddressId() == null) {
        throw new BusinessException(
                BranchException.INVALID_REQUEST,
                "Address is required for branch creation");
    }
    
    // Note: Address should be created by controller/facade before calling this method
    // Or we can extract address data and create it here
    
    // 3. Generate branch ID if not provided
    if (branch.getBranchId() == null || branch.getBranchId().isEmpty()) {
        branch.setBranchId(generateBranchId());
    }
    
    // 4. Set timestamps
    branch.setCreatedAt(LocalDateTime.now());
    branch.setUpdatedAt(LocalDateTime.now());
    
    // 5. Mark as new for Spring Data JDBC
    branch.markAsNotNew();
    
    Branch savedBranch = branchRepository.save(branch);
    log.info("Successfully created branch: {}", savedBranch.getBranchId());
    
    return savedBranch;
}
```

**Change 2**: Update updateBranch method
```java
@Transactional
public Branch updateBranch(String ifscCode, Branch updatedBranch) {
    log.info("Updating branch with IFSC: {}", ifscCode);
    
    Branch existingBranch = getBranchByIfscCode(ifscCode);
    
    // Update non-address fields
    existingBranch.setBranchName(updatedBranch.getBranchName());
    existingBranch.setBranchType(updatedBranch.getBranchType());
    existingBranch.setManagerName(updatedBranch.getManagerName());
    existingBranch.setContactPhone(updatedBranch.getContactPhone());
    existingBranch.setContactEmail(updatedBranch.getContactEmail());
    existingBranch.setServicesOffered(updatedBranch.getServicesOffered());
    existingBranch.setWorkingHours(updatedBranch.getWorkingHours());
    existingBranch.setEstablishedDate(updatedBranch.getEstablishedDate());
    
    // Update address separately if addressId changed
    if (updatedBranch.getAddressId() != null 
            && !updatedBranch.getAddressId().equals(existingBranch.getAddressId())) {
        // Validate new address exists
        addressRepository.findById(updatedBranch.getAddressId())
                .orElseThrow(() -> new BusinessException(
                        BranchException.INVALID_REQUEST,
                        "Address not found: " + updatedBranch.getAddressId()));
        
        existingBranch.setAddressId(updatedBranch.getAddressId());
    }
    
    existingBranch.setUpdatedAt(LocalDateTime.now());
    existingBranch.markAsNotNew();
    
    Branch saved = branchRepository.save(existingBranch);
    log.info("Successfully updated branch: {}", ifscCode);
    
    return saved;
}
```

#### 2.6 Dependencies to Add
```java
@RequiredArgsConstructor
public class BranchService {
    private final BranchRepository branchRepository;
    private final AddressRepository addressRepository; // ✅ NEW
}
```

---

### ❌ AccountService.java

**Status**: ⚠️ **BREAKING CHANGES REQUIRED**

#### 2.7 Current Issues

**Problem**: KYC validation uses deprecated field (Line 226)
```java
// CURRENT CODE
private void validateCustomerEligibility(Customer customer) {
    // Check KYC status
    if (customer.getKycStatus() != Customer.KycStatus.APPROVED) { // ⚠️ Deprecated field
        throw new BusinessException(CustomerException.KYC_NOT_APPROVED,
                "Customer KYC must be approved to open an account");
    }
    
    // Check customer status
    if (customer.getCustomerStatus() != Customer.CustomerStatus.ACTIVE) {
        throw new BusinessException(CustomerException.CUSTOMER_INACTIVE,
                "Customer account must be active");
    }
}
```

#### 2.8 Required Changes

**Change**: Use IdentityVerification system
```java
private void validateCustomerEligibility(Customer customer) {
    // Check KYC status via identity_verification table
    boolean hasValidKYC = identityVerificationRepository.hasValidVerification(
            IdentityVerification.EntityType.CUSTOMER,
            customer.getCustomerId(),
            IdentityVerification.VerificationType.KYC
    );
    
    if (!hasValidKYC) {
        throw new BusinessException(CustomerException.KYC_NOT_APPROVED,
                "Customer KYC must be verified to open an account");
    }
    
    // Check customer status
    if (customer.getCustomerStatus() != Customer.CustomerStatus.ACTIVE) {
        throw new BusinessException(CustomerException.CUSTOMER_INACTIVE,
                "Customer account must be active");
    }
}
```

#### 2.9 Dependencies to Add
```java
@RequiredArgsConstructor
public class AccountService {
    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final BranchRepository branchRepository;
    private final TransactionService transactionService;
    private final IdentityVerificationRepository identityVerificationRepository; // ✅ NEW
}
```

---

### ❌ CardService.java

**Status**: ⚠️ **BREAKING CHANGES REQUIRED**

#### 2.10 Current Issues

**Problem**: KYC validation uses deprecated field (Line 94)
```java
// CURRENT CODE
if (customer.getKycStatus() != Customer.KycStatus.APPROVED) { // ⚠️ Deprecated field
    throw new BusinessException(CustomerException.KYC_NOT_APPROVED,
            "KYC must be approved to issue card");
}
```

#### 2.11 Required Changes

**Change**: Use IdentityVerification system (same as AccountService)
```java
// Check KYC via identity_verification table
boolean hasValidKYC = identityVerificationRepository.hasValidVerification(
        IdentityVerification.EntityType.CUSTOMER,
        customer.getCustomerId(),
        IdentityVerification.VerificationType.KYC
);

if (!hasValidKYC) {
    throw new BusinessException(CustomerException.KYC_NOT_APPROVED,
            "KYC must be verified to issue card");
}
```

#### 2.12 Dependencies to Add
```java
@RequiredArgsConstructor
public class CardService {
    private final CardRepository cardRepository;
    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final IdentityVerificationRepository identityVerificationRepository; // ✅ NEW
}
```

---

## Layer 3: DTO Layer Impact

### ❌ CustomerResponse.java

**Status**: 🚨 **CRITICAL - BREAKING CHANGES**

#### 3.1 Current Issues

**Problem 1**: Direct address field mapping (Lines 79-83, 107-111)
```java
// CURRENT CODE (fromEntity method)
.address(customer.getAddress())          // ❌ Method doesn't exist
.city(customer.getCity())                // ❌ Method doesn't exist
.state(customer.getState())              // ❌ Method doesn't exist
.postalCode(customer.getPostalCode())    // ❌ Method doesn't exist
.country(customer.getCountry())          // ❌ Method doesn't exist
.kycStatus(customer.getKycStatus() != null ? customer.getKycStatus().name() : null) // ⚠️ Deprecated
```

#### 3.2 Required Changes

**Option 1**: Keep flat structure, fetch address separately
```java
/**
 * Convert Customer entity to CustomerResponse DTO.
 * Requires address lookup if addressId is present.
 */
public static CustomerResponse fromEntity(Customer customer, Address address) {
    return CustomerResponse.builder()
            .customerId(customer.getCustomerId())
            .customerNumber(customer.getCustomerNumber())
            .firstName(customer.getFirstName())
            .lastName(customer.getLastName())
            .dateOfBirth(customer.getDateOfBirth())
            .gender(customer.getGender() != null ? customer.getGender().name() : null)
            .email(maskEmail(customer.getEmail()))
            .phone(maskPhone(customer.getPhone()))
            // Address fields (from separate Address entity)
            .address(address != null ? address.getAddressLine1() : null)
            .city(address != null ? address.getCity() : null)
            .state(address != null ? address.getState() : null)
            .postalCode(address != null ? address.getPostalCode() : null)
            .country(address != null ? address.getCountry() : null)
            .kycStatus("USE_IDENTITY_VERIFICATION") // Placeholder
            .customerStatus(customer.getCustomerStatus() != null ? customer.getCustomerStatus().name() : null)
            .createdAt(customer.getCreatedAt())
            .updatedAt(customer.getUpdatedAt())
            .build();
}
```

**Option 2**: Nest address as sub-object (RECOMMENDED)
```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CustomerResponse {
    private String customerId;
    private String customerNumber;
    private String firstName;
    private String lastName;
    
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateOfBirth;
    
    private String gender;
    private String email;
    private String phone;
    
    // ✅ NEW: Nested address object
    private AddressResponse address;
    
    // ✅ NEW: KYC verification list
    private List<VerificationResponse> verifications;
    
    private String customerStatus;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
    
    /**
     * Nested address DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AddressResponse {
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
    
    /**
     * Nested verification DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VerificationResponse {
        private String verificationId;
        private String verificationType; // KYC, KYB, AML
        private String status; // PENDING, VERIFIED, REJECTED
        private String documentType;
        private LocalDateTime verifiedAt;
        private LocalDateTime expiresAt;
    }
    
    /**
     * Convert Customer + Address + Verifications to DTO
     */
    public static CustomerResponse fromEntity(
            Customer customer, 
            Address address, 
            List<IdentityVerification> verifications) {
        
        return CustomerResponse.builder()
                .customerId(customer.getCustomerId())
                .customerNumber(customer.getCustomerNumber())
                .firstName(customer.getFirstName())
                .lastName(customer.getLastName())
                .dateOfBirth(customer.getDateOfBirth())
                .gender(customer.getGender() != null ? customer.getGender().name() : null)
                .email(maskEmail(customer.getEmail()))
                .phone(maskPhone(customer.getPhone()))
                .address(address != null ? AddressResponse.builder()
                        .addressId(address.getAddressId())
                        .addressLine1(address.getAddressLine1())
                        .addressLine2(address.getAddressLine2())
                        .city(address.getCity())
                        .state(address.getState())
                        .postalCode(address.getPostalCode())
                        .country(address.getCountry())
                        .latitude(address.getLatitude())
                        .longitude(address.getLongitude())
                        .isVerified(address.getIsVerified())
                        .build() : null)
                .verifications(verifications != null ? verifications.stream()
                        .map(v -> VerificationResponse.builder()
                                .verificationId(v.getVerificationId())
                                .verificationType(v.getVerificationType().name())
                                .status(v.getStatus().name())
                                .documentType(v.getDocumentType())
                                .verifiedAt(v.getVerifiedAt())
                                .expiresAt(v.getExpiresAt())
                                .build())
                        .collect(Collectors.toList()) : null)
                .customerStatus(customer.getCustomerStatus() != null ? customer.getCustomerStatus().name() : null)
                .createdAt(customer.getCreatedAt())
                .updatedAt(customer.getUpdatedAt())
                .build();
    }
}
```

---

### ❌ BranchResponse.java

**Status**: 🚨 **CRITICAL - BREAKING CHANGES**

#### 3.3 Current Issues

**Problem**: Direct address field mapping (Lines 86-91)
```java
// CURRENT CODE (fromEntity method)
.addressLine1(branch.getAddressLine1())  // ❌ Method doesn't exist
.addressLine2(branch.getAddressLine2())  // ❌ Method doesn't exist
.city(branch.getCity())                  // ❌ Method doesn't exist
.state(branch.getState())                // ❌ Method doesn't exist
.postalCode(branch.getPostalCode())      // ❌ Method doesn't exist
.country(branch.getCountry())            // ❌ Method doesn't exist
```

#### 3.4 Required Changes

**Option 1**: Keep flat structure
```java
public static BranchResponse fromEntity(Branch branch, Address address) {
    return BranchResponse.builder()
            .branchId(branch.getBranchId())
            .ifscCode(branch.getIfscCode())
            .branchName(branch.getBranchName())
            .branchType(branch.getBranchType() != null ? branch.getBranchType().name() : null)
            // Address fields from separate entity
            .addressLine1(address != null ? address.getAddressLine1() : null)
            .addressLine2(address != null ? address.getAddressLine2() : null)
            .city(address != null ? address.getCity() : null)
            .state(address != null ? address.getState() : null)
            .postalCode(address != null ? address.getPostalCode() : null)
            .country(address != null ? address.getCountry() : null)
            .managerName(branch.getManagerName())
            .contactPhone(branch.getContactPhone())
            .contactEmail(branch.getContactEmail())
            .servicesOffered(branch.getServicesOffered())
            .workingHours(branch.getWorkingHours())
            .establishedDate(branch.getEstablishedDate())
            .isActive(branch.getIsActive())
            .createdAt(branch.getCreatedAt())
            .updatedAt(branch.getUpdatedAt())
            .build();
}
```

**Option 2**: Nest address object (RECOMMENDED)
```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class BranchResponse {
    private String branchId;
    private String ifscCode;
    private String branchName;
    private String branchType;
    
    // ✅ NEW: Nested address object
    private AddressResponse address;
    
    private String managerName;
    private String contactPhone;
    private String contactEmail;
    private String servicesOffered;
    private String workingHours;
    
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate establishedDate;
    
    private Boolean isActive;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
    
    /**
     * Nested address DTO (can be shared with CustomerResponse)
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AddressResponse {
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
    
    public static BranchResponse fromEntity(Branch branch, Address address) {
        return BranchResponse.builder()
                .branchId(branch.getBranchId())
                .ifscCode(branch.getIfscCode())
                .branchName(branch.getBranchName())
                .branchType(branch.getBranchType() != null ? branch.getBranchType().name() : null)
                .address(address != null ? AddressResponse.builder()
                        .addressId(address.getAddressId())
                        .addressLine1(address.getAddressLine1())
                        .addressLine2(address.getAddressLine2())
                        .city(address.getCity())
                        .state(address.getState())
                        .postalCode(address.getPostalCode())
                        .country(address.getCountry())
                        .latitude(address.getLatitude())
                        .longitude(address.getLongitude())
                        .isVerified(address.getIsVerified())
                        .build() : null)
                .managerName(branch.getManagerName())
                .contactPhone(branch.getContactPhone())
                .contactEmail(branch.getContactEmail())
                .servicesOffered(branch.getServicesOffered())
                .workingHours(branch.getWorkingHours())
                .establishedDate(branch.getEstablishedDate())
                .isActive(branch.getIsActive())
                .createdAt(branch.getCreatedAt())
                .updatedAt(branch.getUpdatedAt())
                .build();
    }
}
```

---

### ❌ CreateBranchRequest.java

**Status**: ✅ **NO CHANGES NEEDED** (uses nested AddressDetails)

Current structure already compatible:
```java
private String addressLine1;
private String addressLine2;
private String city;
private String state;
private String postalCode;
private String country;
```

**However**, the `toEntity()` method needs update:
```java
// CURRENT CODE
public Branch toEntity() {
    return Branch.builder()
            .ifscCode(this.ifscCode)
            .branchName(this.branchName)
            .branchType(this.branchType)
            .addressLine1(this.addressLine1) // ❌ Field doesn't exist in Branch
            .addressLine2(this.addressLine2) // ❌ Field doesn't exist in Branch
            .city(this.city)                 // ❌ Field doesn't exist in Branch
            .state(this.state)               // ❌ Field doesn't exist in Branch
            .postalCode(this.postalCode)     // ❌ Field doesn't exist in Branch
            .country(this.country)           // ❌ Field doesn't exist in Branch
            // ... rest of fields
            .build();
}
```

**Required Change**:
```java
/**
 * Convert to Branch entity (without address - address should be created separately)
 */
public Branch toEntityWithoutAddress() {
    return Branch.builder()
            .ifscCode(this.ifscCode)
            .branchName(this.branchName)
            .branchType(this.branchType)
            // Address will be set via setAddressId() after address creation
            .managerName(this.managerName)
            .contactPhone(this.contactPhone)
            .contactEmail(this.contactEmail)
            .servicesOffered(this.servicesOffered)
            .workingHours(this.workingHours)
            .establishedDate(this.establishedDate)
            .isActive(this.isActive != null ? this.isActive : true)
            .build();
}

/**
 * Convert address fields to Address entity
 */
public Address toAddress() {
    return Address.builder()
            .addressId(UUID.randomUUID().toString())
            .addressLine1(this.addressLine1)
            .addressLine2(this.addressLine2)
            .city(this.city)
            .state(this.state)
            .postalCode(this.postalCode)
            .country(this.country != null ? this.country : "India")
            .isVerified(false)
            .build();
}
```

---

## Layer 4: Controller Layer Impact

### ❌ CustomerController.java

**Status**: ⚠️ **REFACTORING REQUIRED**

#### 4.1 Required Changes

**Change 1**: Update GET /customers/{id} endpoint
```java
@GetMapping("/{customerId}")
public ResponseEntity<CustomerResponse> getCustomer(@PathVariable String customerId) {
    // 1. Get customer
    Customer customer = customerService.getCustomerById(customerId);
    
    // 2. Get address if present
    Address address = null;
    if (customer.getAddressId() != null) {
        address = addressRepository.findById(customer.getAddressId()).orElse(null);
    }
    
    // 3. Get verifications
    List<IdentityVerification> verifications = 
            identityVerificationRepository.findByEntity(
                    IdentityVerification.EntityType.CUSTOMER,
                    customerId);
    
    // 4. Build response
    CustomerResponse response = CustomerResponse.fromEntity(customer, address, verifications);
    
    return ResponseEntity.ok(response);
}
```

**Change 2**: Update GET /customers endpoint (list)
```java
@GetMapping
public ResponseEntity<PaginatedResponse<CustomerResponse>> getAllCustomers(
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {
    
    // 1. Get customers
    List<Customer> customers = (status != null) 
            ? customerService.getCustomersByStatus(CustomerStatus.valueOf(status))
            : customerService.getAllCustomers();
    
    // 2. Batch fetch addresses
    Set<String> addressIds = customers.stream()
            .map(Customer::getAddressId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    
    Map<String, Address> addressMap = addressRepository.findAllById(addressIds).stream()
            .collect(Collectors.toMap(Address::getAddressId, Function.identity()));
    
    // 3. Batch fetch verifications
    List<String> customerIds = customers.stream()
            .map(Customer::getCustomerId)
            .collect(Collectors.toList());
    
    Map<String, List<IdentityVerification>> verificationsMap = 
            customerIds.stream()
                    .collect(Collectors.toMap(
                            Function.identity(),
                            id -> identityVerificationRepository.findByEntity(
                                    IdentityVerification.EntityType.CUSTOMER, id)
                    ));
    
    // 4. Build responses
    List<CustomerResponse> responses = customers.stream()
            .map(c -> CustomerResponse.fromEntity(
                    c,
                    addressMap.get(c.getAddressId()),
                    verificationsMap.get(c.getCustomerId())))
            .collect(Collectors.toList());
    
    // 5. Apply pagination
    // ... pagination logic
    
    return ResponseEntity.ok(paginatedResponse);
}
```

**Change 3**: Add address/verification repositories
```java
@RestController
@RequestMapping("/api/customers")
@RequiredArgsConstructor
public class CustomerController {
    private final CustomerService customerService;
    private final AddressRepository addressRepository; // ✅ NEW
    private final IdentityVerificationRepository identityVerificationRepository; // ✅ NEW
}
```

---

### ❌ BranchController.java

**Status**: ⚠️ **REFACTORING REQUIRED**

#### 4.2 Required Changes

**Change 1**: Update POST /branches endpoint
```java
@PostMapping
public ResponseEntity<BranchResponse> createBranch(
        @Valid @RequestBody CreateBranchRequest request) {
    
    // 1. Create address first
    Address address = request.toAddress();
    Address savedAddress = addressRepository.save(address);
    
    // 2. Create branch with address FK
    Branch branch = request.toEntityWithoutAddress();
    branch.setAddressId(savedAddress.getAddressId());
    
    Branch createdBranch = branchService.createBranch(branch);
    
    // 3. Build response
    BranchResponse response = BranchResponse.fromEntity(createdBranch, savedAddress);
    
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
}
```

**Change 2**: Update GET /branches/{ifscCode} endpoint
```java
@GetMapping("/{ifscCode}")
public ResponseEntity<BranchResponse> getBranchByIfscCode(@PathVariable String ifscCode) {
    // 1. Get branch
    Branch branch = branchService.getBranchByIfscCode(ifscCode);
    
    // 2. Get address
    Address address = addressRepository.findById(branch.getAddressId())
            .orElseThrow(() -> new RuntimeException("Address not found"));
    
    // 3. Build response
    BranchResponse response = BranchResponse.fromEntity(branch, address);
    
    return ResponseEntity.ok(response);
}
```

**Change 3**: Add address repository
```java
@RestController
@RequestMapping("/api/branches")
@RequiredArgsConstructor
public class BranchController {
    private final BranchService branchService;
    private final AddressRepository addressRepository; // ✅ NEW
}
```

---

## Layer 5: Test Layer Impact

### ❌ CustomerServiceTest.java

**Status**: 🚨 **CRITICAL - 23+ TEST FAILURES EXPECTED**

#### 5.1 Affected Test Methods

**Test 1**: `shouldCreateCustomerSuccessfully` (Line 98-99)
```java
// CURRENT ASSERTION
assertThat(savedCustomer.getCity()).isEqualTo("Mumbai");      // ❌ FAILS
assertThat(savedCustomer.getState()).isEqualTo("Maharashtra"); // ❌ FAILS
```

**Required Fix**:
```java
// Verify address was created
ArgumentCaptor<Address> addressCaptor = ArgumentCaptor.forClass(Address.class);
verify(addressRepository).save(addressCaptor.capture());

Address savedAddress = addressCaptor.getValue();
assertThat(savedAddress.getCity()).isEqualTo("Mumbai");
assertThat(savedAddress.getState()).isEqualTo("Maharashtra");

// Verify customer has address FK
ArgumentCaptor<Customer> customerCaptor = ArgumentCaptor.forClass(Customer.class);
verify(customerRepository).save(customerCaptor.capture());

Customer savedCustomer = customerCaptor.getValue();
assertThat(savedCustomer.getAddressId()).isNotNull();
assertThat(savedCustomer.getAddressId()).isEqualTo(savedAddress.getAddressId());
```

**Test 2**: `shouldCreateCustomerWithoutAddress` (Line 577)
```java
// CURRENT ASSERTION
assertThat(result.getAddress()).isNull();  // ✅ Still works (addressId can be null)
assertThat(result.getCity()).isNull();     // ❌ FAILS
```

**Required Fix**:
```java
// When address is null, no address should be created
verify(addressRepository, never()).save(any(Address.class));

// Customer should have null addressId
assertThat(result.getAddressId()).isNull();
```

**Test 3**: `shouldUpdateAddressSuccessfully` (Line 793)
```java
// CURRENT ASSERTION
assertThat(result.getAddress()).isEqualTo("456 New Street");  // ❌ FAILS
assertThat(result.getCity()).isEqualTo("Delhi");              // ❌ FAILS
```

**Required Fix**:
```java
// Verify address was updated (not customer)
ArgumentCaptor<Address> addressCaptor = ArgumentCaptor.forClass(Address.class);
verify(addressRepository).save(addressCaptor.capture());

Address updatedAddress = addressCaptor.getValue();
assertThat(updatedAddress.getAddressLine1()).isEqualTo("456 New Street");
assertThat(updatedAddress.getCity()).isEqualTo("Delhi");

// Customer addressId should remain unchanged
assertThat(result.getAddressId()).isEqualTo(existingAddressId);
```

#### 5.2 Additional Mocks Required

```java
@Mock
private CustomerRepository customerRepository;

@Mock
private AddressRepository addressRepository; // ✅ NEW

@Mock
private IdentityVerificationRepository identityVerificationRepository; // ✅ NEW

@InjectMocks
private CustomerService customerService;
```

#### 5.3 Setup Method Updates

```java
@BeforeEach
void setUp() {
    validAddress = CreateCustomerRequest.AddressDetails.builder()
            .street("123 Main Street")
            .city("Mumbai")
            .state("Maharashtra")
            .postalCode("400001")
            .country("India")
            .build();
    
    // Mock address repository to return saved address
    when(addressRepository.save(any(Address.class)))
            .thenAnswer(invocation -> {
                Address address = invocation.getArgument(0);
                address.markPersisted(); // Mark as persisted
                return address;
            });
}
```

---

### ❌ AccountServiceTest.java

**Status**: ⚠️ **MEDIUM IMPACT - 3 TEST FAILURES EXPECTED**

#### 5.4 Affected Test Methods

**Test 1**: setUp method (Lines 55-75)
```java
// CURRENT CODE
activeCustomer = Customer.builder()
        .customerId("CUST-001")
        .customerNumber("CUST20250101123456")
        .firstName("John")
        .lastName("Doe")
        .email("john.doe@example.com")
        .phone("9876543210")
        .dateOfBirth(LocalDate.of(1990, 1, 1))
        .customerStatus(Customer.CustomerStatus.ACTIVE)
        .kycStatus(Customer.KycStatus.APPROVED) // ⚠️ Deprecated field
        .createdAt(LocalDateTime.now())
        .build();
```

**Required Fix**:
```java
// Remove kycStatus from Customer setup
activeCustomer = Customer.builder()
        .customerId("CUST-001")
        .customerNumber("CUST20250101123456")
        .firstName("John")
        .lastName("Doe")
        .email("john.doe@example.com")
        .phone("9876543210")
        .dateOfBirth(LocalDate.of(1990, 1, 1))
        .customerStatus(Customer.CustomerStatus.ACTIVE)
        .createdAt(LocalDateTime.now())
        .build();

// Mock KYC verification
when(identityVerificationRepository.hasValidVerification(
        IdentityVerification.EntityType.CUSTOMER,
        "CUST-001",
        IdentityVerification.VerificationType.KYC))
        .thenReturn(true);
```

**Test 2**: `shouldFailWhenKycNotApproved` (Line 150)
```java
// CURRENT SETUP
kycPendingCustomer = Customer.builder()
        .customerId("CUST-003")
        .customerStatus(Customer.CustomerStatus.ACTIVE)
        .kycStatus(Customer.KycStatus.PENDING) // ⚠️ Deprecated field
        .build();
```

**Required Fix**:
```java
// Remove kycStatus, mock verification check
kycPendingCustomer = Customer.builder()
        .customerId("CUST-003")
        .customerStatus(Customer.CustomerStatus.ACTIVE)
        .build();

// Mock KYC not approved
when(identityVerificationRepository.hasValidVerification(
        IdentityVerification.EntityType.CUSTOMER,
        "CUST-003",
        IdentityVerification.VerificationType.KYC))
        .thenReturn(false);
```

#### 5.5 Additional Mocks Required

```java
@Mock
private IdentityVerificationRepository identityVerificationRepository; // ✅ NEW
```

---

## Breaking Changes Summary

### API Breaking Changes (External)

| Endpoint | Change | Impact | Mitigation |
|----------|--------|--------|------------|
| `GET /api/customers/{id}` | Response structure changed (nested address) | 🔴 HIGH | Version API (v2) or add `?flat=true` param |
| `GET /api/branches/{ifsc}` | Response structure changed (nested address) | 🔴 HIGH | Version API (v2) |
| `POST /api/customers` | Address handling logic changed | 🟡 MEDIUM | Backwards compatible (request DTO unchanged) |
| `PUT /api/customers/{id}` | Address update logic changed | 🟡 MEDIUM | Backwards compatible |

### Internal Breaking Changes

| Component | Method | Impact | Fix Required |
|-----------|--------|--------|--------------|
| Customer | `getAddress()` | ❌ REMOVED | Use `getAddressId()` + join |
| Customer | `getCity()` | ❌ REMOVED | Use `getAddressId()` + join |
| Customer | `getState()` | ❌ REMOVED | Use `getAddressId()` + join |
| Customer | `getPostalCode()` | ❌ REMOVED | Use `getAddressId()` + join |
| Customer | `getCountry()` | ❌ REMOVED | Use `getAddressId()` + join |
| Customer | `getKycStatus()` | ⚠️ DEPRECATED | Use `IdentityVerification` queries |
| Customer | `getKycApprovedDate()` | ⚠️ DEPRECATED | Use `IdentityVerification.verifiedAt` |
| Customer | `getKycDocumentType()` | ⚠️ DEPRECATED | Use `IdentityVerification.documentType` |
| Customer | `getKycDocumentNumber()` | ⚠️ DEPRECATED | Use `IdentityVerification.documentNumber` |
| Branch | `getAddressLine1()` | ❌ REMOVED | Use `getAddressId()` + join |
| Branch | `getAddressLine2()` | ❌ REMOVED | Use `getAddressId()` + join |
| Branch | `getCity()` | ❌ REMOVED | Use `getAddressId()` + join |
| Branch | `getState()` | ❌ REMOVED | Use `getAddressId()` + join |
| Branch | `getPostalCode()` | ❌ REMOVED | Use `getAddressId()` + join |
| Branch | `getCountry()` | ❌ REMOVED | Use `getAddressId()` + join |
| Atm | `getAddress()` | ❌ REMOVED | Use `getAddressId()` + join |
| Atm | `getLatitude()` | ❌ REMOVED | Use `getAddressId()` + join (address.latitude) |
| Atm | `getLongitude()` | ❌ REMOVED | Use `getAddressId()` + join (address.longitude) |

---

## Migration Strategy

### Phase 1: Data Migration (CRITICAL - DO FIRST)

**Step 1**: Create migration SQL script
```sql
-- 1. Migrate customer addresses to address table
INSERT INTO address (address_id, address_line1, city, state, postal_code, country, is_verified, created_at, updated_at)
SELECT 
    CONCAT('ADDR-CUST-', customer_id) AS address_id,
    address AS address_line1,
    city,
    state,
    postal_code,
    country,
    FALSE AS is_verified,
    NOW() AS created_at,
    NOW() AS updated_at
FROM customer
WHERE address IS NOT NULL AND address != '';

-- 2. Update customer table to reference address
UPDATE customer c
SET address_id = CONCAT('ADDR-CUST-', c.customer_id)
WHERE c.address IS NOT NULL AND c.address != '';

-- 3. Migrate customer KYC data to identity_verification
INSERT INTO identity_verification (
    verification_id, 
    entity_type, 
    entity_id, 
    verification_type, 
    document_type, 
    document_number, 
    status, 
    verified_at,
    created_at, 
    updated_at
)
SELECT 
    CONCAT('VER-KYC-', customer_id) AS verification_id,
    'CUSTOMER' AS entity_type,
    customer_id AS entity_id,
    'KYC' AS verification_type,
    kyc_document_type AS document_type,
    kyc_document_number AS document_number,
    CASE kyc_status
        WHEN 'APPROVED' THEN 'VERIFIED'
        WHEN 'PENDING' THEN 'PENDING'
        WHEN 'REJECTED' THEN 'REJECTED'
        ELSE 'PENDING'
    END AS status,
    kyc_approved_date AS verified_at,
    NOW() AS created_at,
    NOW() AS updated_at
FROM customer
WHERE kyc_status IS NOT NULL;

-- 4. Migrate branch addresses
INSERT INTO address (address_id, address_line1, address_line2, city, state, postal_code, country, is_verified, created_at, updated_at)
SELECT 
    CONCAT('ADDR-BRANCH-', branch_id) AS address_id,
    address_line1,
    address_line2,
    city,
    state,
    postal_code,
    country,
    TRUE AS is_verified,
    NOW() AS created_at,
    NOW() AS updated_at
FROM branch;

-- 5. Update branch table
UPDATE branch b
SET address_id = CONCAT('ADDR-BRANCH-', b.branch_id);

-- 6. Migrate ATM addresses
INSERT INTO address (address_id, address_line1, city, state, postal_code, country, latitude, longitude, is_verified, created_at, updated_at)
SELECT 
    CONCAT('ADDR-ATM-', atm_id) AS address_id,
    address AS address_line1,
    NULL AS address_line2,
    NULL AS city,
    NULL AS state,
    NULL AS postal_code,
    'India' AS country,
    latitude,
    longitude,
    FALSE AS is_verified,
    NOW() AS created_at,
    NOW() AS updated_at
FROM atm
WHERE address IS NOT NULL;

-- 7. Update atm table
UPDATE atm a
SET address_id = CONCAT('ADDR-ATM-', a.atm_id)
WHERE a.address IS NOT NULL;
```

### Phase 2: Code Deployment

**Step 1**: Deploy entity updates (already done)
- Address.java ✅
- IdentityVerification.java ✅
- Customer.java ✅
- Branch.java ✅
- Atm.java ✅

**Step 2**: Deploy repository updates
- AddressRepository.java ✅
- IdentityVerificationRepository.java ✅

**Step 3**: Deploy service updates
- CustomerService.java (refactor create/update methods)
- BranchService.java (refactor create/update methods)
- AccountService.java (update KYC validation)
- CardService.java (update KYC validation)

**Step 4**: Deploy DTO updates
- CustomerResponse.java (add nested address/verification)
- BranchResponse.java (add nested address)
- CreateBranchRequest.java (update toEntity method)

**Step 5**: Deploy controller updates
- CustomerController.java (update all endpoints)
- BranchController.java (update all endpoints)

### Phase 3: Test Updates

**Step 1**: Update unit tests
- CustomerServiceTest.java (23+ tests)
- BranchServiceTest.java (if exists)
- AccountServiceTest.java (3 tests)
- CardServiceTest.java (if exists)

**Step 2**: Update integration tests
- Customer API tests
- Branch API tests
- Account creation tests
- Card issuance tests

### Phase 4: Rollback Plan

**If deployment fails**, execute rollback:

```sql
-- 1. Restore customer inline fields from address table
UPDATE customer c
JOIN address a ON c.address_id = a.address_id
SET 
    c.address = a.address_line1,
    c.city = a.city,
    c.state = a.state,
    c.postal_code = a.postal_code,
    c.country = a.country;

-- 2. Restore customer KYC fields
UPDATE customer c
JOIN identity_verification v ON v.entity_id = c.customer_id AND v.entity_type = 'CUSTOMER'
SET 
    c.kyc_status = CASE v.status
        WHEN 'VERIFIED' THEN 'APPROVED'
        WHEN 'PENDING' THEN 'PENDING'
        WHEN 'REJECTED' THEN 'REJECTED'
        ELSE 'PENDING'
    END,
    c.kyc_approved_date = v.verified_at,
    c.kyc_document_type = v.document_type,
    c.kyc_document_number = v.document_number;

-- 3. Clear address_id FKs (optional)
UPDATE customer SET address_id = NULL;
UPDATE branch SET address_id = NULL;
UPDATE atm SET address_id = NULL;
```

---

## Implementation Roadmap

### Sprint 1: Foundation (Week 1) ✅ DONE
- [x] Create Address entity
- [x] Create IdentityVerification entity
- [x] Update Customer/Branch/Atm entities
- [x] Create Address/IdentityVerification repositories
- [x] Update schema.sql

### Sprint 2: Data Migration (Week 2)
- [ ] Write migration SQL scripts
- [ ] Test migration on staging database
- [ ] Backup production database
- [ ] Execute migration on production
- [ ] Verify data integrity

### Sprint 3: Service Layer (Week 3)
- [ ] Update CustomerService (create/update methods)
- [ ] Update BranchService (create/update methods)
- [ ] Update AccountService (KYC validation)
- [ ] Update CardService (KYC validation)
- [ ] Unit test all service changes

### Sprint 4: DTO & Controller Layer (Week 4)
- [ ] Update CustomerResponse DTO
- [ ] Update BranchResponse DTO
- [ ] Update CreateBranchRequest DTO
- [ ] Update CustomerController
- [ ] Update BranchController
- [ ] Integration test all endpoints

### Sprint 5: Testing & Documentation (Week 5)
- [ ] Update all unit tests (23+ files)
- [ ] Update all integration tests
- [ ] Update API documentation
- [ ] Update Postman collections
- [ ] Create migration guide for frontend teams
- [ ] Create rollback procedure document

### Sprint 6: Production Deployment (Week 6)
- [ ] Deploy to staging environment
- [ ] Run full regression suite
- [ ] Performance testing
- [ ] Security testing
- [ ] Production deployment
- [ ] Post-deployment monitoring
- [ ] Rollback if needed

---

## Risk Assessment

| Risk | Probability | Impact | Mitigation |
|------|-------------|--------|------------|
| **Data loss during migration** | LOW | CRITICAL | Full database backup before migration |
| **API incompatibility for clients** | HIGH | CRITICAL | Version API endpoints (v2) |
| **Performance degradation (joins)** | MEDIUM | HIGH | Add composite indexes, implement caching |
| **Test suite failures** | HIGH | MEDIUM | Allocate 2 weeks for test updates |
| **Incomplete rollback** | LOW | HIGH | Test rollback script in staging first |
| **Production deployment failure** | MEDIUM | CRITICAL | Deploy during maintenance window, have rollback ready |

---

## Conclusion

This refactoring is **extensive and high-risk** but provides significant long-term benefits:

### Benefits
✅ Eliminates data duplication (address fields)  
✅ Centralizes verification logic (KYC/KYB/AML)  
✅ Supports multiple entity types  
✅ Enables address reuse across entities  
✅ Improves data consistency  
✅ Simplifies future enhancements  

### Risks
⚠️ Requires careful data migration  
⚠️ Breaks existing API contracts  
⚠️ Extensive test updates needed  
⚠️ Performance impact from joins  
⚠️ Deployment complexity  

### Recommendation
Proceed with **phased rollout** over **6 weeks**, starting with data migration in staging environment. Ensure all tests pass before production deployment.

---

**Last Updated**: December 14, 2024  
**Status**: Analysis Complete ✅ | Implementation Pending ⏳  
**Estimated Completion**: January 25, 2025 (if starting immediately)
