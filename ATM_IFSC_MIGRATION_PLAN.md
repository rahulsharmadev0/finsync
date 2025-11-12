# ATM IFSC Code Migration Plan

## Overview
This document outlines the migration from `branch_id` to `ifsc_code` in the ATM schema and all related components.

## Current Architecture Analysis

### 1. Database Schema
**Current State:**
- `account` table has `branch_id VARCHAR(50)` 
- `atm` table has `branch_id VARCHAR(50)`
- Sample data uses `BRANCH-001`, `BRANCH-002`, etc.

**Issues:**
- Branch ID is a custom internal identifier with no standard format
- Cannot route inter-bank transfers using branch IDs
- IFSC is the standard for Indian banking system
- Card Network integration requires IFSC codes for routing

### 2. Domain Models

#### Account.java
```java
@Column("branch_id")
private String branchId;
```

#### Atm.java
```java
@Column("branch_id")
private String branchId;
```

### 3. IFSC Code Value Object (Already Exists)
The system already has a robust `IfscCode` class:
- Pattern: `AAAA0BBBBBB` (11 characters)
- Bank code: First 4 letters
- Reserved: 5th character (always '0')
- Branch code: Last 6 alphanumeric
- Example: `SBIN0123456`

### 4. Current IFSC Usage
- `TransferDto.TransferRequest` has `recipientBankIfsc` field
- `AtmTransactionService` uses `IfscCode` for inter-bank transfers
- Card Network proto uses `recipient_bank_ifsc`
- `IssuerBankServiceImpl` uses IFSC codes in logs

## Migration Strategy

### Phase 1: Database Schema Migration ✅

#### 1.1 Account Table
**Before:**
```sql
branch_id VARCHAR(50)
```

**After:**
```sql
ifsc_code VARCHAR(11) -- IFSC codes are always 11 characters
```

**Migration:**
- Add `ifsc_code` column
- Map existing `BRANCH-001` → `FINS0000001` (FinSync Bank branch codes)
- Keep `branch_id` temporarily for backward compatibility
- Eventually drop `branch_id` after full migration

#### 1.2 ATM Table
**Before:**
```sql
branch_id VARCHAR(50)
```

**After:**
```sql
ifsc_code VARCHAR(11),
INDEX idx_ifsc_code (ifsc_code)
```

**Rationale:**
- ATMs need IFSC codes to identify their location's bank branch
- Essential for inter-bank transaction routing
- Null IFSC for offsite ATMs that serve multiple banks

### Phase 2: Domain Model Updates ✅

#### 2.1 Account.java
```java
@Column("ifsc_code")
private String ifscCode;

// Helper method to get validated IfscCode object
public IfscCode getIfscCodeObject() {
    return ifscCode != null ? IfscCode.of(ifscCode) : null;
}
```

#### 2.2 Atm.java
```java
@Column("ifsc_code")
private String ifscCode;

// Helper method
public IfscCode getIfscCodeObject() {
    return ifscCode != null ? IfscCode.of(ifscCode) : null;
}
```

### Phase 3: DTO Updates ✅

#### 3.1 CreateAccountRequest.java
```java
private String ifscCode; // Replace branchId
```

#### 3.2 UpdateAccountRequest.java
```java
private String ifscCode; // Replace branchId
```

#### 3.3 AccountResponse.java
```java
private String ifscCode; // Replace branchId
```

### Phase 4: Service Layer Updates ✅

#### 4.1 AccountService.java
Update methods:
- `createAccount()` - Use IFSC code instead of branch ID
- `updateAccount()` - Handle IFSC updates
- `fromEntity()` mapping in AccountResponse

#### 4.2 AtmAuthService.java
- No direct branch_id usage, safe

#### 4.3 AtmTransactionService.java
- Already uses IFSC codes for transfers
- Ensure ATM's IFSC is used for transaction routing

### Phase 5: Sample Data Migration ✅

**IFSC Code Mapping Strategy:**
```
FINS = FinSync Bank (4-letter bank code)
0 = Reserved character (5th position)
XXXXXX = 6-digit branch code

Branch Mapping:
BRANCH-001 → FINS0000001 (Bangalore MG Road)
BRANCH-002 → FINS0000002 (Mumbai Andheri)
BRANCH-003 → FINS0000003 (Kolkata Park Street)
BRANCH-004 → FINS0000004 (Hyderabad Jubilee Hills)
BRANCH-005 → FINS0000005 (Chennai T Nagar)
BRANCH-006 → FINS0000006 (Kochi Marine Drive)
```

**ATM Location Mapping:**
```
ATM-BLR-001 (Onsite) → FINS0000001
ATM-BLR-002 (Offsite) → FINS0000001 or NULL
ATM-MUM-001 (Onsite) → FINS0000002
ATM-DEL-001 (Onsite) → FINS0000001 (Delhi branch)
ATM-HYD-001 (Onsite) → FINS0000004
ATM-CHN-001 (Offsite) → NULL
ATM-KOL-001 (Onsite) → FINS0000003
ATM-PUN-001 (Offsite) → NULL
```

### Phase 6: Validation & Testing ✅

#### 6.1 Validation Rules
- IFSC format validation using `IfscCode.isValid()`
- Mandatory for ACTIVE accounts
- Optional for ATMs (offsite ATMs may not have IFSC)
- Validate on account creation/update

#### 6.2 Test Cases
1. Create account with valid IFSC
2. Create account with invalid IFSC (should fail)
3. Update account IFSC
4. Transfer with same-bank IFSC (internal transfer)
5. Transfer with different-bank IFSC (Card Network routing)
6. ATM withdrawal with IFSC-enabled ATM
7. ATM withdrawal with no IFSC (offsite ATM)

## Benefits of IFSC Migration

### 1. Standard Compliance ✅
- IFSC is the RBI-mandated standard for Indian banks
- Inter-bank transactions require IFSC codes
- NEFT/RTGS/IMPS all use IFSC routing

### 2. Card Network Integration ✅
- Card Network uses IFSC for bank routing
- Proto messages already use `recipient_bank_ifsc`
- Simplified inter-bank transfer logic

### 3. Future Scalability ✅
- Easy integration with external payment networks (UPI, NPCI)
- Support for multi-bank ATM networks
- Real IFSC validation against RBI database possible

### 4. Data Consistency ✅
- Single source of truth for branch identification
- No need to maintain separate branch ID mapping
- Direct mapping to real bank branches

## Backward Compatibility

### Approach 1: Dual Columns (Recommended)
- Keep both `branch_id` and `ifsc_code` for transition period
- Deprecate `branch_id` in DTOs and documentation
- Remove `branch_id` after 6 months

### Approach 2: Direct Migration
- Replace `branch_id` with `ifsc_code` immediately
- Requires coordinated deployment of all services
- Higher risk but cleaner codebase

**Recommendation:** Use Approach 1 for production systems.

## Implementation Checklist

### Database Layer ✅
- [ ] Add `ifsc_code` column to `account` table
- [ ] Add `ifsc_code` column to `atm` table
- [ ] Create index on `ifsc_code` columns
- [ ] Migrate existing branch IDs to IFSC codes
- [ ] Update sample data with valid IFSC codes

### Domain Layer ✅
- [ ] Update `Account.java` with `ifscCode` field
- [ ] Update `Atm.java` with `ifscCode` field
- [ ] Add helper methods to get `IfscCode` objects
- [ ] Update Lombok builders

### DTO Layer ✅
- [ ] Update `CreateAccountRequest` 
- [ ] Update `UpdateAccountRequest`
- [ ] Update `AccountResponse`
- [ ] Add IFSC validation annotations

### Service Layer ✅
- [ ] Update `AccountService.createAccount()`
- [ ] Update `AccountService.updateAccount()`
- [ ] Update `AccountResponse` mapping
- [ ] Ensure ATM transactions use IFSC

### Controller Layer ✅
- [ ] Update OpenAPI/Swagger documentation
- [ ] Add IFSC examples in API docs
- [ ] Update error messages

### Testing Layer ✅
- [ ] Unit tests for IFSC validation
- [ ] Integration tests for account creation with IFSC
- [ ] End-to-end tests for inter-bank transfers
- [ ] Load tests with IFSC routing

### Documentation ✅
- [ ] Update API documentation
- [ ] Update database schema docs
- [ ] Update README with IFSC examples
- [ ] Create migration guide for clients

## Rollout Plan

### Week 1: Preparation
- Review this migration plan
- Set up test environment
- Create IFSC mapping for all branches

### Week 2: Development
- Implement schema changes
- Update domain models and DTOs
- Update service layer

### Week 3: Testing
- Run all test suites
- Perform manual testing
- Load testing with IFSC codes

### Week 4: Deployment
- Deploy to staging environment
- Client notification (API changes)
- Production deployment
- Monitor for issues

## Risk Mitigation

### Risk 1: Invalid IFSC Codes
**Mitigation:** 
- Strict validation using `IfscCode` class
- Pre-populate valid IFSC codes in test data
- Integration with RBI IFSC database (future)

### Risk 2: Client Breaking Changes
**Mitigation:**
- Deprecate `branch_id` with warnings
- Support both fields during transition
- Provide clear migration guide
- Version API if needed

### Risk 3: Data Migration Errors
**Mitigation:**
- Dry run of migration scripts
- Backup database before migration
- Rollback plan ready
- Validate migrated data

## Post-Migration Tasks

1. **Monitoring**
   - Track IFSC validation failures
   - Monitor Card Network routing success rate
   - Performance metrics for IFSC lookups

2. **Optimization**
   - Cache frequently used IFSC codes
   - Index optimization on `ifsc_code` columns
   - Query performance tuning

3. **Enhancements**
   - Integrate with RBI IFSC master data
   - Auto-populate bank and branch names
   - IFSC lookup API for clients

## Conclusion

Migrating from `branch_id` to `ifsc_code` brings the system in line with Indian banking standards, simplifies Card Network integration, and enables future scalability. The migration is well-supported by existing `IfscCode` infrastructure and can be done incrementally with minimal risk.

---

**Migration Status:** Planning Complete ✅  
**Next Step:** Begin Phase 1 - Database Schema Migration  
**Owner:** Development Team  
**Timeline:** 4 weeks  
