# Schema Refactoring Plan - Address Normalization & Identity Verification

## Overview
Comprehensive refactoring to normalize address data and introduce a generic identity verification system.

## Phase 1: Address Normalization

### New Address Table
```sql
CREATE TABLE IF NOT EXISTS address (
    address_id VARCHAR(50) PRIMARY KEY COMMENT 'Unique address identifier',
    address_line1 VARCHAR(200) NOT NULL COMMENT 'Building/Street address',
    address_line2 VARCHAR(200) COMMENT 'Additional address details',
    city VARCHAR(100) NOT NULL COMMENT 'City name',
    state VARCHAR(100) NOT NULL COMMENT 'State name',
    postal_code VARCHAR(20) NOT NULL COMMENT 'PIN/ZIP code',
    country VARCHAR(100) NOT NULL DEFAULT 'India' COMMENT 'Country name',
    latitude DECIMAL(10,7) COMMENT 'GPS latitude',
    longitude DECIMAL(10,7) COMMENT 'GPS longitude',
    is_verified BOOLEAN DEFAULT FALSE COMMENT 'Address verification status',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    INDEX idx_city (city),
    INDEX idx_state (state),
    INDEX idx_postal_code (postal_code),
    INDEX idx_verified (is_verified)
) ENGINE=InnoDB;
```

### Tables to Modify
1. **customer**: Replace address, city, state, postal_code, country → address_id FK
2. **branch**: Replace address_line1, address_line2, city, state, postal_code, country → address_id FK
3. **atm**: Replace address, latitude, longitude → address_id FK

## Phase 2: Identity Verification Model

### MySQL-Adapted Identity Verification Table
```sql
CREATE TABLE IF NOT EXISTS identity_verification (
    verification_id VARCHAR(50) PRIMARY KEY COMMENT 'Unique verification identifier',
    
    -- Polymorphic target
    entity_type ENUM('CUSTOMER', 'EMPLOYEE', 'BUSINESS') NOT NULL COMMENT 'Entity being verified',
    entity_id VARCHAR(50) NOT NULL COMMENT 'Reference to entity (customer_id, etc.)',
    
    -- Verification type
    verification_type ENUM('KYC', 'KYB', 'AML', 'CKYC') NOT NULL COMMENT 'Type of verification',
    
    -- Document details
    document_type VARCHAR(50) NOT NULL COMMENT 'AADHAAR, PAN, PASSPORT, etc.',
    document_number VARCHAR(100) NOT NULL COMMENT 'Document number',
    
    -- Verification status
    status ENUM('PENDING', 'VERIFIED', 'REJECTED', 'EXPIRED') NOT NULL DEFAULT 'PENDING',
    verified_by VARCHAR(100) COMMENT 'Verification authority (UIDAI, etc.)',
    verified_at DATETIME COMMENT 'Verification timestamp',
    expires_at DATETIME COMMENT 'Verification expiry',
    
    -- Flexible metadata (JSON for additional info)
    metadata JSON COMMENT 'Additional verification metadata',
    
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    -- Constraints
    UNIQUE KEY uq_active_verification (entity_type, entity_id, verification_type),
    CONSTRAINT chk_document_not_empty CHECK (LENGTH(TRIM(document_number)) > 0),
    
    INDEX idx_entity (entity_type, entity_id),
    INDEX idx_status (status),
    INDEX idx_verification_type (verification_type)
) ENGINE=InnoDB;
```

### Customer Table Changes
Remove:
- kyc_status
- kyc_approved_date
- kyc_document_type
- kyc_document_number

These are now handled by `identity_verification` table.

## Phase 3: Java Model Updates

### New Entities
1. `Address.java` - Reusable address entity
2. `IdentityVerification.java` - Generic verification entity

### Entity Enums
1. `EntityType` - CUSTOMER, EMPLOYEE, BUSINESS
2. `VerificationType` - KYC, KYB, AML, CKYC
3. `VerificationStatus` - PENDING, VERIFIED, REJECTED, EXPIRED

### Modified Entities
1. `Customer.java` - Remove address fields + KYC fields, add addressId FK
2. `Branch.java` - Remove address fields, add addressId FK
3. `Atm.java` - Remove address/coordinates, add addressId FK

## Phase 4: Repository & Service Updates

### New Repositories
- `AddressRepository`
- `IdentityVerificationRepository`

### Service Updates
- `CustomerService` - Handle address creation, link identity verification
- `BranchService` - Handle address creation
- `AtmService` - Handle address creation

### DTO Updates
- Keep AddressDetails nested DTOs in requests
- Services will create Address entities from nested DTOs
- Responses will flatten address details or include nested objects

## Migration Strategy

### Data Migration Steps
1. Create `address` table
2. Migrate existing address data from customer/branch/atm tables
3. Update customer/branch/atm records with address_id FK
4. Create `identity_verification` table
5. Migrate existing KYC data from customer table
6. Drop old address and KYC columns

### Backwards Compatibility
- Keep sample data migration in separate SQL files
- Ensure all foreign keys are properly set before dropping columns
