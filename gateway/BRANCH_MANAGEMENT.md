# Branch Management System - Complete Documentation

## Overview

The Branch Management System provides comprehensive functionality to manage bank branch information, including location details, contact information, services offered, and operational status. This module integrates seamlessly with the existing banking system's account and ATM modules.

## Features

- ✅ Complete CRUD operations for branch management
- ✅ Search branches by city, state, IFSC code, and branch type
- ✅ Branch activation/deactivation (soft delete)
- ✅ Integration with accounts and ATMs via IFSC code
- ✅ Validation for IFSC codes, postal codes, and other fields
- ✅ RESTful API with proper HTTP methods and status codes

## Database Schema

### Branch Table

```sql
CREATE TABLE IF NOT EXISTS branch (
    branch_id VARCHAR(50) PRIMARY KEY,
    ifsc_code VARCHAR(11) NOT NULL UNIQUE,
    branch_name VARCHAR(100) NOT NULL,
    branch_type VARCHAR(20) NOT NULL DEFAULT 'URBAN',
    
    -- Address
    address_line1 VARCHAR(200) NOT NULL,
    address_line2 VARCHAR(200),
    city VARCHAR(50) NOT NULL,
    state VARCHAR(50) NOT NULL,
    postal_code VARCHAR(10) NOT NULL,
    country VARCHAR(50) NOT NULL DEFAULT 'India',
    
    -- Contact
    manager_name VARCHAR(100),
    contact_phone VARCHAR(15),
    contact_email VARCHAR(100),
    
    -- Services
    services_offered VARCHAR(500),
    working_hours VARCHAR(100),
    
    -- Metadata
    established_date DATE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    CONSTRAINT chk_branch_type CHECK (branch_type IN ('MAIN', 'URBAN', 'RURAL', 'EXTENSION'))
);
```

### Branch Types

| Type | Description |
|------|-------------|
| `MAIN` | Head office or main branch with full services |
| `URBAN` | Urban branch in cities with standard services |
| `RURAL` | Rural branch in villages with basic services |
| `EXTENSION` | Extension counter with limited services |

## Domain Model

### Branch Entity

```java
@Table("branch")
public class Branch {
    private String branchId;          // Primary key
    private String ifscCode;          // Unique IFSC code
    private String branchName;        // Official branch name
    private BranchType branchType;    // MAIN, URBAN, RURAL, EXTENSION
    
    // Address
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String state;
    private String postalCode;
    private String country;
    
    // Contact
    private String managerName;
    private String contactPhone;
    private String contactEmail;
    
    // Services
    private String servicesOffered;   // Comma-separated
    private String workingHours;
    
    // Metadata
    private LocalDate establishedDate;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
```

## REST API Endpoints

### Base URL
- **HDFC**: `http://localhost:8081/api/branches`
- **SBI**: `http://localhost:8082/api/branches`

### 1. Get All Branches

**Endpoint**: `GET /api/branches`

**Query Parameters**:
- `activeOnly` (optional, default: `false`) - Filter only active branches

**Example Request**:
```bash
curl -X GET "http://localhost:8081/api/branches?activeOnly=true"
```

**Example Response**:
```json
[
  {
    "branchId": "BRANCH-HDFC-MUM-001",
    "ifscCode": "HDFC0000001",
    "branchName": "HDFC Bank Bandra West Main Branch",
    "branchType": "MAIN",
    "addressLine1": "Ground Floor, Turner Road",
    "addressLine2": "Near Bandra Station",
    "city": "Mumbai",
    "state": "Maharashtra",
    "postalCode": "400050",
    "country": "India",
    "managerName": "Rajesh Sharma",
    "contactPhone": "+91-2226420001",
    "contactEmail": "bandra.west@hdfcbank.com",
    "servicesOffered": "SAVINGS,CURRENT,LOANS,LOCKERS,FOREX,NRI",
    "workingHours": "Mon-Fri: 10:00-16:00, Sat: 10:00-13:00",
    "establishedDate": "1995-03-15",
    "isActive": true,
    "createdAt": "2025-01-15T10:30:00",
    "updatedAt": "2025-01-15T10:30:00"
  }
]
```

### 2. Get Branch by IFSC Code

**Endpoint**: `GET /api/branches/{ifscCode}`

**Example Request**:
```bash
curl -X GET "http://localhost:8081/api/branches/HDFC0000001"
```

**Example Response**: Same as single branch object above

**Error Response** (404):
```json
{
  "timestamp": "2025-01-15T10:30:00",
  "status": 404,
  "error": "Not Found",
  "message": "Branch not found with IFSC: HDFC0000999"
}
```

### 3. Search Branches

**Endpoint**: `GET /api/branches/search`

**Query Parameters**:
- `city` (optional) - Filter by city name
- `state` (optional) - Filter by state name
- `branchType` (optional) - Filter by branch type (MAIN, URBAN, RURAL, EXTENSION)
- `activeOnly` (optional, default: `false`) - Filter only active branches

**Priority**: city > state > branchType > all

**Examples**:

Search by city:
```bash
curl -X GET "http://localhost:8081/api/branches/search?city=Mumbai&activeOnly=true"
```

Search by state:
```bash
curl -X GET "http://localhost:8082/api/branches/search?state=Karnataka"
```

Search by branch type:
```bash
curl -X GET "http://localhost:8081/api/branches/search?branchType=MAIN"
```

### 4. Create New Branch

**Endpoint**: `POST /api/branches`

**Request Body**:
```json
{
  "ifscCode": "HDFC0000010",
  "branchName": "HDFC Bank New Branch",
  "branchType": "URBAN",
  "addressLine1": "123 Main Street",
  "addressLine2": "Near City Center",
  "city": "Mumbai",
  "state": "Maharashtra",
  "postalCode": "400001",
  "country": "India",
  "managerName": "John Doe",
  "contactPhone": "+91-2212345678",
  "contactEmail": "newbranch@hdfcbank.com",
  "servicesOffered": "SAVINGS,CURRENT,LOANS",
  "workingHours": "Mon-Fri: 10:00-16:00",
  "establishedDate": "2025-01-15",
  "isActive": true
}
```

**Example Request**:
```bash
curl -X POST "http://localhost:8081/api/branches" \
  -H "Content-Type: application/json" \
  -d '{
    "ifscCode": "HDFC0000010",
    "branchName": "HDFC Bank New Branch",
    "branchType": "URBAN",
    "addressLine1": "123 Main Street",
    "city": "Mumbai",
    "state": "Maharashtra",
    "postalCode": "400001"
  }'
```

**Success Response** (201 Created):
```json
{
  "branchId": "BRANCH-ABC12345",
  "ifscCode": "HDFC0000010",
  "branchName": "HDFC Bank New Branch",
  ...
}
```

**Validation Errors** (400):
```json
{
  "timestamp": "2025-01-15T10:30:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "errors": [
    {
      "field": "ifscCode",
      "message": "IFSC code is required"
    },
    {
      "field": "postalCode",
      "message": "Invalid PIN code format"
    }
  ]
}
```

### 5. Update Branch

**Endpoint**: `PUT /api/branches/{ifscCode}`

**Note**: IFSC code cannot be changed. Use the IFSC in the path to identify the branch.

**Request Body**:
```json
{
  "branchName": "HDFC Bank Updated Branch Name",
  "branchType": "MAIN",
  "addressLine1": "456 Updated Street",
  "addressLine2": "New Location",
  "city": "Mumbai",
  "state": "Maharashtra",
  "postalCode": "400002",
  "country": "India",
  "managerName": "Jane Smith",
  "contactPhone": "+91-2298765432",
  "contactEmail": "updated@hdfcbank.com",
  "servicesOffered": "SAVINGS,CURRENT,LOANS,LOCKERS,FOREX",
  "workingHours": "Mon-Fri: 9:00-17:00, Sat: 9:00-13:00",
  "establishedDate": "1995-03-15"
}
```

**Example Request**:
```bash
curl -X PUT "http://localhost:8081/api/branches/HDFC0000001" \
  -H "Content-Type: application/json" \
  -d '{
    "branchName": "HDFC Bank Updated Name",
    "branchType": "MAIN",
    "addressLine1": "Updated Address",
    "city": "Mumbai",
    "state": "Maharashtra",
    "postalCode": "400001"
  }'
```

**Success Response** (200 OK): Updated branch object

### 6. Activate Branch

**Endpoint**: `PATCH /api/branches/{ifscCode}/activate`

**Example Request**:
```bash
curl -X PATCH "http://localhost:8081/api/branches/HDFC0000001/activate"
```

**Success Response** (200 OK): Branch object with `isActive: true`

### 7. Deactivate Branch

**Endpoint**: `PATCH /api/branches/{ifscCode}/deactivate`

**Example Request**:
```bash
curl -X PATCH "http://localhost:8081/api/branches/HDFC0000001/deactivate"
```

**Success Response** (200 OK): Branch object with `isActive: false`

### 8. Delete Branch (Permanent)

**Endpoint**: `DELETE /api/branches/{ifscCode}`

**⚠️ Warning**: This permanently deletes the branch. Consider using deactivate instead.

**Example Request**:
```bash
curl -X DELETE "http://localhost:8081/api/branches/HDFC0000999"
```

**Success Response** (204 No Content): Empty body

## Validation Rules

### IFSC Code
- **Pattern**: `^[A-Z]{4}0[A-Z0-9]{6}$`
- **Example**: `HDFC0000001`, `SBIN0000001`
- **Description**: 4 bank letters + '0' + 6 alphanumeric characters

### Postal Code (PIN)
- **Pattern**: `^[1-9][0-9]{5}$`
- **Example**: `400001`, `560001`
- **Description**: 6-digit Indian PIN code starting with 1-9

### Phone Number
- **Pattern**: `^[+]?[0-9]{10,15}$`
- **Example**: `+91-2226420001`, `02226420001`

### Email
- **Pattern**: Standard email validation
- **Example**: `branch@hdfcbank.com`

### Branch Name
- **Length**: 3-100 characters
- **Required**: Yes

### City/State
- **Length**: 2-50 characters
- **Required**: Yes

## Sample Data

### HDFC Bank Branches

| IFSC Code | Branch Name | City | Type | Services |
|-----------|-------------|------|------|----------|
| HDFC0000001 | Bandra West Main Branch | Mumbai | MAIN | SAVINGS,CURRENT,LOANS,LOCKERS,FOREX,NRI |
| HDFC0000002 | Andheri Branch | Mumbai | URBAN | SAVINGS,CURRENT,LOANS,LOCKERS |
| HDFC0000003 | Connaught Place Branch | New Delhi | MAIN | SAVINGS,CURRENT,LOANS,LOCKERS,FOREX,NRI |
| HDFC0000004 | Koramangala Branch | Bangalore | URBAN | SAVINGS,CURRENT,LOANS,LOCKERS |
| HDFC0000005 | Whitefield Branch | Bangalore | URBAN | SAVINGS,CURRENT,LOANS |
| HDFC0000006 | Panvel Extension | Navi Mumbai | EXTENSION | SAVINGS,CURRENT |

### SBI Bank Branches

| IFSC Code | Branch Name | City | Type | Services |
|-----------|-------------|------|------|----------|
| SBIN0000001 | Mumbai Main Branch | Mumbai | MAIN | SAVINGS,CURRENT,LOANS,LOCKERS,FOREX,NRI,GOLD_LOANS |
| SBIN0000002 | Dadar Branch | Mumbai | URBAN | SAVINGS,CURRENT,LOANS,LOCKERS |
| SBIN0000003 | Parliament Street Branch | New Delhi | MAIN | SAVINGS,CURRENT,LOANS,LOCKERS,FOREX,NRI |
| SBIN0000004 | MG Road Branch | Bangalore | URBAN | SAVINGS,CURRENT,LOANS,LOCKERS |
| SBIN0000005 | Indiranagar Branch | Bangalore | URBAN | SAVINGS,CURRENT,LOANS |
| SBIN0000006 | Kharghar Rural Branch | Navi Mumbai | RURAL | SAVINGS,CURRENT,KISAN_CREDIT |

## Integration

### Accounts
Accounts are linked to branches via `ifsc_code`:
```sql
SELECT a.*, b.branch_name, b.city 
FROM account a 
JOIN branch b ON a.ifsc_code = b.ifsc_code
WHERE a.customer_id = 'CUST-001';
```

### ATMs
ATMs are linked to branches via `ifsc_code`:
```sql
SELECT atm_id, address, b.branch_name 
FROM atm 
LEFT JOIN branch b ON atm.ifsc_code = b.ifsc_code
WHERE atm.atm_type = 'ONSITE';
```

## Testing

### Test Scenario 1: Create and Search Branches

```bash
# 1. Get all branches
curl -X GET "http://localhost:8081/api/branches"

# 2. Search branches in Mumbai
curl -X GET "http://localhost:8081/api/branches/search?city=Mumbai&activeOnly=true"

# 3. Get specific branch
curl -X GET "http://localhost:8081/api/branches/HDFC0000001"
```

### Test Scenario 2: Branch Lifecycle

```bash
# 1. Create new branch
curl -X POST "http://localhost:8081/api/branches" \
  -H "Content-Type: application/json" \
  -d '{
    "ifscCode": "HDFC0000020",
    "branchName": "Test Branch",
    "branchType": "URBAN",
    "addressLine1": "Test Address",
    "city": "Mumbai",
    "state": "Maharashtra",
    "postalCode": "400001"
  }'

# 2. Update branch
curl -X PUT "http://localhost:8081/api/branches/HDFC0000020" \
  -H "Content-Type: application/json" \
  -d '{
    "branchName": "Updated Test Branch",
    ...
  }'

# 3. Deactivate branch
curl -X PATCH "http://localhost:8081/api/branches/HDFC0000020/deactivate"

# 4. Reactivate branch
curl -X PATCH "http://localhost:8081/api/branches/HDFC0000020/activate"

# 5. Delete branch (optional)
curl -X DELETE "http://localhost:8081/api/branches/HDFC0000020"
```

## Error Handling

The API returns standard HTTP status codes:

| Status Code | Meaning |
|-------------|---------|
| 200 OK | Request successful |
| 201 Created | Resource created successfully |
| 204 No Content | Request successful, no content to return |
| 400 Bad Request | Validation error or bad input |
| 404 Not Found | Resource not found |
| 500 Internal Server Error | Server error |

## Best Practices

1. **Always check branch existence** before creating accounts or ATMs with a specific IFSC code
2. **Use deactivate instead of delete** for operational branches to maintain audit trail
3. **Search by city** for user-facing branch locators
4. **Filter activeOnly=true** for customer-facing APIs
5. **Validate IFSC codes** on the client side to reduce API calls
6. **Cache branch data** as it doesn't change frequently

## Future Enhancements

- [ ] Branch opening hours as structured JSON
- [ ] Branch service availability matrix
- [ ] Branch performance metrics (transactions, footfall)
- [ ] Branch images and photos
- [ ] Branch reviews and ratings
- [ ] Distance-based search (nearest branches)
- [ ] Branch capacity and wait times
- [ ] Appointment booking system

---

**Version**: 1.0  
**Last Updated**: January 2025  
**Author**: Banking System Team
