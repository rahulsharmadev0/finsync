# REST API Requirements Report
## Core Banking System & ATM System

**Project**: Banking System API Gateway  
**Date**: October 27, 2025  
**Purpose**: Comprehensive documentation of required REST API endpoints for a production-ready core banking and ATM system

---

## Table of Contents
1. [Executive Summary](#executive-summary)
2. [Current Implementation Status](#current-implementation-status)
3. [ATM Channel APIs](#atm-channel-apis)
4. [Core Banking APIs](#core-banking-apis)
5. [Additional Required APIs](#additional-required-apis)
6. [Security & Compliance](#security--compliance)
7. [Implementation Priority Matrix](#implementation-priority-matrix)
8. [API Design Best Practices](#api-design-best-practices)

---

## Executive Summary

### Current Coverage
- ✅ **ATM Authentication**: 3 endpoints (IMPLEMENTED)
- ✅ **ATM Transactions**: 4 endpoints (IMPLEMENTED)
- ⚠️ **Core Banking**: 0 endpoints (MISSING)
- ⚠️ **Admin & Management**: 0 endpoints (MISSING)
- ⚠️ **Reporting & Analytics**: 0 endpoints (MISSING)

### Critical Gaps
1. **Customer Management APIs** - Account opening, KYC, profile management
2. **Account Management APIs** - Account operations, statements, limits
3. **Card Management APIs** - Card issuance, blocking, replacement
4. **Transaction Management APIs** - History, search, dispute resolution
5. **Admin & Operations APIs** - ATM management, cash reconciliation
6. **Compliance & Reporting APIs** - Audit trails, regulatory reports

---

## Current Implementation Status

### ✅ ATM Authentication APIs

| Endpoint | Method | Status | Purpose |
|----------|--------|--------|---------|
| `/atm/auth/init` | POST | ✅ IMPLEMENTED | Initialize authentication, validate card |
| `/atm/auth/pin` | POST | ✅ IMPLEMENTED | Verify PIN, create session |
| `/atm/session/end` | POST | ✅ IMPLEMENTED | End ATM session |

**Features Implemented**:
- Card validation with magnetic stripe/chip data
- Encrypted PIN verification
- Session management with Redis
- mTLS certificate validation support
- Idempotency for session operations

### ✅ ATM Transaction APIs

| Endpoint | Method | Status | Purpose |
|----------|--------|--------|---------|
| `/atm/withdraw` | POST | ✅ IMPLEMENTED | Cash withdrawal |
| `/atm/deposit` | POST | ✅ IMPLEMENTED | Cash deposit |
| `/atm/transfer` | POST | ✅ IMPLEMENTED | Fund transfer |
| `/atm/balance` | GET | ✅ IMPLEMENTED | Balance inquiry |

**Features Implemented**:
- Idempotency guarantees (Idempotency-Key header)
- Concurrent request handling
- Database-first pattern for transaction safety
- Optimistic locking for balance updates
- Comprehensive error handling
- Audit trail for all transactions

---

## ATM Channel APIs

### 1. ATM Session Management 🔒

#### Current Status: ⚠️ PARTIALLY IMPLEMENTED

| Endpoint | Method | Priority | Status | Purpose |
|----------|--------|----------|--------|---------|
| `/atm/auth/init` | POST | P0 | ✅ DONE | Initialize card authentication |
| `/atm/auth/pin` | POST | P0 | ✅ DONE | Verify PIN and create session |
| `/atm/session/end` | POST | P0 | ✅ DONE | End session |
| `/atm/session/heartbeat` | POST | P1 | ❌ MISSING | Keep session alive |
| `/atm/session/status` | GET | P1 | ❌ MISSING | Check session validity |
| `/atm/session/extend` | POST | P2 | ❌ MISSING | Extend session timeout |

**Missing Endpoints Details**:

```http
POST /atm/session/heartbeat
Headers: 
  - X-Session-Token: string (required)
  - X-ATM-ID: string (required)
Request: {
  "sessionToken": "uuid-v4",
  "atmId": "ATM001"
}
Response: {
  "status": "ACTIVE",
  "expiresAt": "2025-10-27T23:00:00Z",
  "remainingSeconds": 300
}
```

```http
GET /atm/session/status?sessionToken={token}&atmId={id}
Response: {
  "status": "ACTIVE|EXPIRED|INVALID",
  "expiresAt": "2025-10-27T23:00:00Z",
  "customerId": "CUST123",
  "accountId": "ACC456"
}
```

### 2. ATM Financial Transactions 💰

#### Current Status: ⚠️ PARTIALLY IMPLEMENTED

| Endpoint | Method | Priority | Status | Purpose |
|----------|--------|----------|--------|---------|
| `/atm/withdraw` | POST | P0 | ✅ DONE | Cash withdrawal |
| `/atm/deposit` | POST | P0 | ✅ DONE | Cash deposit |
| `/atm/transfer` | POST | P0 | ✅ DONE | Fund transfer |
| `/atm/balance` | GET | P0 | ✅ DONE | Balance inquiry |
| `/atm/mini-statement` | GET | P1 | ❌ MISSING | Last 10 transactions |
| `/atm/pin-change` | POST | P1 | ❌ MISSING | Change ATM PIN |
| `/atm/fast-cash` | POST | P1 | ❌ MISSING | Pre-defined amount withdrawal |
| `/atm/denomination-preference` | POST | P2 | ❌ MISSING | Set cash denomination preference |

**Missing Endpoints Details**:

```http
GET /atm/mini-statement
Query Params:
  - sessionToken: string (required)
  - atmId: string (required)
  - accountId: string (optional)
Response: {
  "transactions": [
    {
      "transactionId": "TXN123",
      "type": "WITHDRAWAL",
      "amount": 5000.00,
      "balance": 45000.00,
      "date": "2025-10-27T10:30:00Z",
      "channel": "ATM",
      "location": "Delhi Branch"
    }
  ],
  "currentBalance": 45000.00,
  "availableBalance": 45000.00
}
```

```http
POST /atm/pin-change
Headers: 
  - Idempotency-Key: string (required)
Request: {
  "sessionToken": "uuid",
  "atmId": "ATM001",
  "cardNumber": "1234567890123456",
  "oldPinHash": "sha256-hash",
  "newPinHash": "sha256-hash"
}
Response: {
  "status": "PIN_CHANGED",
  "message": "PIN changed successfully",
  "timestamp": "2025-10-27T10:30:00Z"
}
```

```http
POST /atm/fast-cash
Headers: 
  - Idempotency-Key: string (required)
Request: {
  "sessionToken": "uuid",
  "atmId": "ATM001",
  "presetAmount": 5000  // 500, 1000, 2000, 5000, 10000
}
Response: {
  "transactionId": "TXN789",
  "status": "APPROVED",
  "amount": 5000.00,
  "newBalance": 45000.00,
  "receiptData": { ... }
}
```

### 3. ATM Service Operations 🏧

#### Current Status: ❌ NOT IMPLEMENTED

| Endpoint | Method | Priority | Status | Purpose |
|----------|--------|----------|--------|---------|
| `/atm/status` | GET | P0 | ❌ MISSING | ATM operational status |
| `/atm/cash-availability` | GET | P1 | ❌ MISSING | Check cash availability |
| `/atm/services` | GET | P1 | ❌ MISSING | List available services |
| `/atm/denominations` | GET | P2 | ❌ MISSING | Available note denominations |

**Required Endpoints**:

```http
GET /atm/status/{atmId}
Response: {
  "atmId": "ATM001",
  "status": "ONLINE|OFFLINE|MAINTENANCE",
  "cashWithdrawalEnabled": true,
  "cashDepositEnabled": true,
  "balanceInquiryEnabled": true,
  "transferEnabled": true,
  "currentCashBalance": 500000.00,
  "lastReplenishmentDate": "2025-10-26T08:00:00Z",
  "services": ["WITHDRAWAL", "DEPOSIT", "TRANSFER", "BALANCE"]
}
```

```http
GET /atm/cash-availability?atmId={id}&amount={amount}
Response: {
  "available": true,
  "atmId": "ATM001",
  "requestedAmount": 50000.00,
  "currentBalance": 500000.00,
  "maxWithdrawalLimit": 40000.00,
  "message": "Cash available for withdrawal"
}
```

---

## Core Banking APIs

### 1. Customer Management 👤

#### Current Status: ❌ NOT IMPLEMENTED

| Endpoint | Method | Priority | Status | Purpose |
|----------|--------|----------|--------|---------|
| `/api/customers` | POST | P0 | ❌ MISSING | Customer registration/onboarding |
| `/api/customers/{id}` | GET | P0 | ❌ MISSING | Get customer details |
| `/api/customers/{id}` | PUT | P0 | ❌ MISSING | Update customer information |
| `/api/customers/{id}` | DELETE | P1 | ❌ MISSING | Deactivate customer |
| `/api/customers/{id}/kyc` | POST | P0 | ❌ MISSING | Submit KYC documents |
| `/api/customers/{id}/kyc/status` | GET | P0 | ❌ MISSING | Check KYC status |
| `/api/customers/{id}/kyc/approve` | POST | P0 | ❌ MISSING | Approve KYC (admin) |
| `/api/customers/{id}/status` | PATCH | P1 | ❌ MISSING | Update customer status |
| `/api/customers/search` | GET | P1 | ❌ MISSING | Search customers |

**Sample Implementation**:

```http
POST /api/customers
Request: {
  "firstName": "Rahul",
  "lastName": "Sharma",
  "dateOfBirth": "1990-01-15",
  "gender": "MALE",
  "email": "rahul@example.com",
  "phone": "+91-9876543210",
  "address": {
    "street": "123 Main Street",
    "city": "Mumbai",
    "state": "Maharashtra",
    "postalCode": "400001",
    "country": "INDIA"
  },
  "kycDocuments": [
    {
      "type": "AADHAAR",
      "number": "1234-5678-9012",
      "documentUrl": "s3://kyc/aadhaar-123.pdf"
    },
    {
      "type": "PAN",
      "number": "ABCDE1234F",
      "documentUrl": "s3://kyc/pan-123.pdf"
    }
  ]
}
Response: {
  "customerId": "CUST-20251027-001",
  "customerNumber": "1234567890",
  "status": "ACTIVE",
  "kycStatus": "PENDING",
  "message": "Customer registered successfully. KYC verification pending.",
  "nextSteps": ["Complete KYC verification", "Open account"]
}
```

```http
POST /api/customers/{customerId}/kyc
Request: {
  "documentType": "AADHAAR|PAN|PASSPORT|DRIVING_LICENSE|VOTER_ID",
  "documentNumber": "1234-5678-9012",
  "documentFrontUrl": "s3://kyc/doc-front.pdf",
  "documentBackUrl": "s3://kyc/doc-back.pdf",
  "selfieUrl": "s3://kyc/selfie.jpg",
  "addressProofUrl": "s3://kyc/address-proof.pdf"
}
Response: {
  "kycId": "KYC-123456",
  "status": "UNDER_REVIEW",
  "submittedAt": "2025-10-27T10:30:00Z",
  "estimatedReviewTime": "24-48 hours",
  "referenceNumber": "KYC2025102712345"
}
```

### 2. Account Management 💼

#### Current Status: ❌ NOT IMPLEMENTED

| Endpoint | Method | Priority | Status | Purpose |
|----------|--------|----------|--------|---------|
| `/api/accounts` | POST | P0 | ❌ MISSING | Open new account |
| `/api/accounts/{id}` | GET | P0 | ❌ MISSING | Get account details |
| `/api/accounts/{id}` | PUT | P1 | ❌ MISSING | Update account details |
| `/api/accounts/{id}/status` | PATCH | P0 | ❌ MISSING | Update account status (freeze/activate) |
| `/api/accounts/{id}/balance` | GET | P0 | ❌ MISSING | Get account balance |
| `/api/accounts/{id}/statement` | GET | P0 | ❌ MISSING | Get account statement |
| `/api/accounts/{id}/limits` | GET | P1 | ❌ MISSING | Get transaction limits |
| `/api/accounts/{id}/limits` | PUT | P1 | ❌ MISSING | Update transaction limits |
| `/api/accounts/{id}/close` | POST | P1 | ❌ MISSING | Close account |
| `/api/customers/{id}/accounts` | GET | P0 | ❌ MISSING | Get all accounts for customer |

**Sample Implementation**:

```http
POST /api/accounts
Request: {
  "customerId": "CUST-20251027-001",
  "accountType": "SAVINGS|CURRENT|FIXED_DEPOSIT",
  "currency": "INR",
  "initialDeposit": 10000.00,
  "branchId": "BRANCH001",
  "nomineeDetails": {
    "name": "Jane Sharma",
    "relationship": "SPOUSE",
    "dateOfBirth": "1992-05-20",
    "contactNumber": "+91-9876543211"
  }
}
Response: {
  "accountId": "ACC-20251027-001",
  "accountNumber": "1234567890123456",
  "accountType": "SAVINGS",
  "status": "ACTIVE",
  "balance": 10000.00,
  "currency": "INR",
  "openedAt": "2025-10-27T10:30:00Z",
  "message": "Account opened successfully"
}
```

```http
GET /api/accounts/{accountId}/statement
Query Params:
  - fromDate: date (required)
  - toDate: date (required)
  - format: PDF|CSV|JSON (optional, default: JSON)
  - includeNarration: boolean (optional, default: true)
Response: {
  "accountNumber": "1234567890123456",
  "accountHolderName": "Rahul Sharma",
  "statementPeriod": {
    "from": "2025-10-01",
    "to": "2025-10-27"
  },
  "openingBalance": 50000.00,
  "closingBalance": 45000.00,
  "transactions": [
    {
      "date": "2025-10-27",
      "transactionId": "TXN123",
      "type": "DEBIT",
      "amount": 5000.00,
      "balance": 45000.00,
      "narration": "ATM Withdrawal at ATM001",
      "channel": "ATM"
    }
  ],
  "summary": {
    "totalCredits": 0.00,
    "totalDebits": 5000.00,
    "numberOfTransactions": 1
  }
}
```

```http
PATCH /api/accounts/{accountId}/status
Request: {
  "status": "FROZEN|ACTIVE|CLOSED",
  "reason": "Customer request|Suspicious activity|Court order",
  "remarks": "Account frozen due to suspicious transactions",
  "freezeDuration": 30  // days, optional
}
Response: {
  "accountId": "ACC-20251027-001",
  "previousStatus": "ACTIVE",
  "newStatus": "FROZEN",
  "effectiveFrom": "2025-10-27T10:30:00Z",
  "message": "Account status updated successfully"
}
```

### 3. Card Management 💳

#### Current Status: ❌ NOT IMPLEMENTED

| Endpoint | Method | Priority | Status | Purpose |
|----------|--------|----------|--------|---------|
| `/api/cards` | POST | P0 | ❌ MISSING | Issue new card |
| `/api/cards/{id}` | GET | P0 | ❌ MISSING | Get card details |
| `/api/cards/{id}/block` | POST | P0 | ❌ MISSING | Block/freeze card |
| `/api/cards/{id}/unblock` | POST | P0 | ❌ MISSING | Unblock card |
| `/api/cards/{id}/activate` | POST | P0 | ❌ MISSING | Activate new card |
| `/api/cards/{id}/replace` | POST | P1 | ❌ MISSING | Replace lost/damaged card |
| `/api/cards/{id}/limits` | GET | P1 | ❌ MISSING | Get card limits |
| `/api/cards/{id}/limits` | PUT | P1 | ❌ MISSING | Update card limits |
| `/api/cards/{id}/transactions` | GET | P1 | ❌ MISSING | Get card transaction history |
| `/api/accounts/{id}/cards` | GET | P0 | ❌ MISSING | Get all cards for account |

**Sample Implementation**:

```http
POST /api/cards
Request: {
  "accountId": "ACC-20251027-001",
  "cardType": "DEBIT|CREDIT",
  "network": "VISA|MASTERCARD|RUPAY",
  "cardVariant": "CLASSIC|GOLD|PLATINUM",
  "deliveryAddress": {
    "street": "123 Main Street",
    "city": "Mumbai",
    "state": "Maharashtra",
    "postalCode": "400001"
  },
  "limits": {
    "dailyWithdrawal": 40000.00,
    "dailyPOS": 100000.00,
    "monthlyOnline": 200000.00
  }
}
Response: {
  "cardId": "CARD-20251027-001",
  "cardNumber": "XXXX-XXXX-XXXX-1234",  // masked
  "cardType": "DEBIT",
  "network": "VISA",
  "status": "ISSUED",
  "issuedAt": "2025-10-27T10:30:00Z",
  "expiryDate": "2028-10-31",
  "estimatedDelivery": "2025-11-03",
  "trackingNumber": "TRACK123456",
  "message": "Card issued successfully. Activation required upon receipt."
}
```

```http
POST /api/cards/{cardId}/block
Request: {
  "reason": "LOST|STOLEN|DAMAGED|SUSPICIOUS_ACTIVITY|CUSTOMER_REQUEST",
  "remarks": "Card reported lost by customer",
  "blockType": "TEMPORARY|PERMANENT"
}
Response: {
  "cardId": "CARD-20251027-001",
  "cardNumber": "XXXX-XXXX-XXXX-1234",
  "previousStatus": "ACTIVE",
  "newStatus": "BLOCKED",
  "blockReason": "LOST",
  "blockedAt": "2025-10-27T10:30:00Z",
  "replacementCardRequired": true,
  "message": "Card blocked successfully. Request replacement if needed."
}
```

### 4. Transaction Management 📊

#### Current Status: ❌ NOT IMPLEMENTED

| Endpoint | Method | Priority | Status | Purpose |
|----------|--------|----------|--------|---------|
| `/api/transactions` | GET | P0 | ❌ MISSING | Get transaction history |
| `/api/transactions/{id}` | GET | P0 | ❌ MISSING | Get transaction details |
| `/api/transactions/search` | POST | P1 | ❌ MISSING | Search transactions |
| `/api/transactions/{id}/receipt` | GET | P1 | ❌ MISSING | Download receipt |
| `/api/transactions/{id}/dispute` | POST | P1 | ❌ MISSING | Raise dispute |
| `/api/transactions/{id}/reverse` | POST | P1 | ❌ MISSING | Reverse transaction (admin) |
| `/api/transactions/{id}/status` | GET | P0 | ❌ MISSING | Check transaction status |

**Sample Implementation**:

```http
GET /api/transactions
Query Params:
  - accountId: string (optional)
  - customerId: string (optional)
  - fromDate: date (required)
  - toDate: date (required)
  - type: DEBIT|CREDIT|TRANSFER (optional)
  - channel: ATM|UPI|NEFT|RTGS (optional)
  - status: APPROVED|PENDING|DECLINED (optional)
  - minAmount: number (optional)
  - maxAmount: number (optional)
  - page: number (default: 1)
  - size: number (default: 20)
Response: {
  "transactions": [ ... ],
  "pagination": {
    "currentPage": 1,
    "totalPages": 5,
    "totalRecords": 100,
    "pageSize": 20
  },
  "summary": {
    "totalCredits": 50000.00,
    "totalDebits": 30000.00,
    "netAmount": 20000.00
  }
}
```

```http
POST /api/transactions/{transactionId}/dispute
Request: {
  "disputeType": "UNAUTHORIZED|DUPLICATE|INCORRECT_AMOUNT|MERCHANT_FRAUD|OTHER",
  "description": "This transaction was not initiated by me",
  "supportingDocuments": [
    "s3://disputes/doc1.pdf",
    "s3://disputes/doc2.jpg"
  ],
  "expectedResolution": "REFUND|CHARGEBACK|INVESTIGATION"
}
Response: {
  "disputeId": "DISP-20251027-001",
  "transactionId": "TXN123",
  "status": "UNDER_INVESTIGATION",
  "submittedAt": "2025-10-27T10:30:00Z",
  "estimatedResolutionTime": "5-7 business days",
  "referenceNumber": "DISP2025102712345",
  "message": "Dispute registered successfully"
}
```

---

## Additional Required APIs

### 5. Admin & Operations APIs 🛠️

#### Current Status: ❌ NOT IMPLEMENTED

| Endpoint | Method | Priority | Status | Purpose |
|----------|--------|----------|--------|---------|
| `/admin/atms` | GET | P0 | ❌ MISSING | List all ATMs |
| `/admin/atms/{id}` | GET | P0 | ❌ MISSING | Get ATM details |
| `/admin/atms/{id}/status` | PATCH | P0 | ❌ MISSING | Update ATM status |
| `/admin/atms/{id}/cash-replenishment` | POST | P0 | ❌ MISSING | Record cash replenishment |
| `/admin/atms/{id}/reconciliation` | POST | P0 | ❌ MISSING | ATM cash reconciliation |
| `/admin/atms/{id}/services` | PATCH | P1 | ❌ MISSING | Enable/disable services |
| `/admin/customers/{id}/reset-pin` | POST | P1 | ❌ MISSING | Reset customer PIN |
| `/admin/transactions/pending` | GET | P0 | ❌ MISSING | Get pending transactions |
| `/admin/transactions/{id}/approve` | POST | P0 | ❌ MISSING | Approve flagged transaction |
| `/admin/transactions/{id}/reject` | POST | P0 | ❌ MISSING | Reject transaction |

**Sample Implementation**:

```http
POST /admin/atms/{atmId}/cash-replenishment
Request: {
  "replenishedBy": "EMP-12345",
  "amount": 500000.00,
  "denominations": {
    "2000": 100,  // 100 notes of ₹2000
    "500": 200,   // 200 notes of ₹500
    "200": 500,   // 500 notes of ₹200
    "100": 1000   // 1000 notes of ₹100
  },
  "verifiedBy": "EMP-12346",
  "remarks": "Weekly replenishment"
}
Response: {
  "replenishmentId": "REP-20251027-001",
  "atmId": "ATM001",
  "previousBalance": 50000.00,
  "replenishedAmount": 500000.00,
  "newBalance": 550000.00,
  "replenishedAt": "2025-10-27T10:30:00Z",
  "status": "COMPLETED"
}
```

```http
POST /admin/atms/{atmId}/reconciliation
Request: {
  "performedBy": "EMP-12345",
  "physicalCashCount": {
    "2000": 95,
    "500": 180,
    "200": 450,
    "100": 950
  },
  "systemBalance": 545000.00,
  "physicalBalance": 543000.00,
  "discrepancy": -2000.00,
  "remarks": "Missing ₹2000 - under investigation"
}
Response: {
  "reconciliationId": "REC-20251027-001",
  "atmId": "ATM001",
  "status": "DISCREPANCY_FOUND",
  "discrepancyAmount": -2000.00,
  "actionRequired": "INVESTIGATION",
  "reconciliationDate": "2025-10-27T10:30:00Z"
}
```

### 6. Reporting & Analytics APIs 📈

#### Current Status: ❌ NOT IMPLEMENTED

| Endpoint | Method | Priority | Status | Purpose |
|----------|--------|----------|--------|---------|
| `/api/reports/daily-summary` | GET | P0 | ❌ MISSING | Daily transaction summary |
| `/api/reports/atm-usage` | GET | P1 | ❌ MISSING | ATM usage statistics |
| `/api/reports/customer-activity` | GET | P1 | ❌ MISSING | Customer activity report |
| `/api/reports/fraud-detection` | GET | P0 | ❌ MISSING | Fraud alerts and patterns |
| `/api/reports/regulatory` | GET | P0 | ❌ MISSING | Regulatory compliance reports |
| `/api/analytics/trends` | GET | P2 | ❌ MISSING | Transaction trends |
| `/api/analytics/cash-forecast` | GET | P2 | ❌ MISSING | ATM cash requirement forecast |

**Sample Implementation**:

```http
GET /api/reports/daily-summary
Query Params:
  - date: date (required)
  - atmId: string (optional)
  - branchId: string (optional)
Response: {
  "reportDate": "2025-10-27",
  "summary": {
    "totalTransactions": 1250,
    "totalWithdrawals": 850,
    "totalDeposits": 200,
    "totalTransfers": 200,
    "totalAmount": 12500000.00,
    "averageTransactionAmount": 10000.00
  },
  "byChannel": {
    "ATM": {
      "transactions": 850,
      "amount": 8500000.00
    },
    "UPI": {
      "transactions": 300,
      "amount": 3000000.00
    },
    "NEFT": {
      "transactions": 100,
      "amount": 1000000.00
    }
  },
  "byStatus": {
    "APPROVED": 1200,
    "DECLINED": 30,
    "FAILED": 20
  }
}
```

### 7. Notification APIs 📧

#### Current Status: ❌ NOT IMPLEMENTED

| Endpoint | Method | Priority | Status | Purpose |
|----------|--------|----------|--------|---------|
| `/api/notifications/sms` | POST | P0 | ❌ MISSING | Send SMS notification |
| `/api/notifications/email` | POST | P0 | ❌ MISSING | Send email notification |
| `/api/notifications/preferences` | GET | P1 | ❌ MISSING | Get notification preferences |
| `/api/notifications/preferences` | PUT | P1 | ❌ MISSING | Update notification preferences |

**Sample Implementation**:

```http
POST /api/notifications/sms
Request: {
  "customerId": "CUST-20251027-001",
  "phoneNumber": "+91-9876543210",
  "templateId": "TXN_ALERT",
  "parameters": {
    "amount": "5000.00",
    "accountNumber": "XXXX1234",
    "balance": "45000.00",
    "transactionId": "TXN123"
  }
}
Response: {
  "notificationId": "NOTIF-SMS-001",
  "status": "SENT",
  "sentAt": "2025-10-27T10:30:00Z",
  "deliveryStatus": "DELIVERED|PENDING|FAILED"
}
```

### 8. Security & Compliance APIs 🔐

#### Current Status: ❌ NOT IMPLEMENTED

| Endpoint | Method | Priority | Status | Purpose |
|----------|--------|----------|--------|---------|
| `/api/security/audit-logs` | GET | P0 | ❌ MISSING | Get audit trail |
| `/api/security/suspicious-activities` | GET | P0 | ❌ MISSING | Get flagged activities |
| `/api/security/ip-whitelist` | GET | P1 | ❌ MISSING | Get whitelisted IPs |
| `/api/security/ip-whitelist` | POST | P1 | ❌ MISSING | Add IP to whitelist |
| `/api/compliance/aml-check` | POST | P0 | ❌ MISSING | AML compliance check |
| `/api/compliance/ctr-report` | POST | P0 | ❌ MISSING | Cash Transaction Report |
| `/api/compliance/str-report` | POST | P0 | ❌ MISSING | Suspicious Transaction Report |

**Sample Implementation**:

```http
GET /api/security/audit-logs
Query Params:
  - userId: string (optional)
  - action: string (optional)
  - resource: string (optional)
  - fromDate: date (required)
  - toDate: date (required)
Response: {
  "auditLogs": [
    {
      "logId": "LOG-001",
      "timestamp": "2025-10-27T10:30:00Z",
      "userId": "USR-123",
      "action": "PIN_CHANGE",
      "resource": "CARD-001",
      "ipAddress": "192.168.1.1",
      "status": "SUCCESS",
      "details": { ... }
    }
  ]
}
```

```http
POST /api/compliance/aml-check
Request: {
  "customerId": "CUST-20251027-001",
  "transactionId": "TXN123",
  "amount": 50000.00,
  "transactionType": "DEPOSIT|WITHDRAWAL|TRANSFER",
  "sourceOfFunds": "SALARY|BUSINESS|INVESTMENT|OTHER"
}
Response: {
  "checkId": "AML-20251027-001",
  "status": "CLEAR|FLAGGED|UNDER_REVIEW",
  "riskLevel": "LOW|MEDIUM|HIGH",
  "flags": [],
  "recommendations": [],
  "checkedAt": "2025-10-27T10:30:00Z"
}
```

---

## Security & Compliance

### Authentication & Authorization

#### Required Headers for All APIs

| Header | Purpose | Mandatory | Example |
|--------|---------|-----------|---------|
| `Authorization` | Bearer token for authentication | Yes (except public) | `Bearer eyJhbGc...` |
| `X-API-Key` | API key for partner integrations | Conditional | `api_key_12345` |
| `X-Request-ID` | Unique request identifier | Yes | `uuid-v4` |
| `X-Client-ID` | Client application identifier | Yes | `ATM-APP-v1.0` |
| `X-Device-ID` | Device fingerprint | Yes (for ATM) | `ATM001-12345` |
| `Idempotency-Key` | Idempotency for write operations | Yes (POST/PUT/PATCH) | `uuid-v4` |
| `X-ATM-Cert-Serial` | mTLS certificate serial | Yes (for ATM) | `CERT-12345` |

### Rate Limiting

| API Category | Rate Limit | Burst Limit |
|--------------|------------|-------------|
| **ATM Transactions** | 100 req/min | 150 req/min |
| **Customer APIs** | 60 req/min | 100 req/min |
| **Admin APIs** | 300 req/min | 500 req/min |
| **Reporting APIs** | 20 req/min | 30 req/min |

### Error Response Standards

```json
{
  "error": {
    "code": "INSUFFICIENT_BALANCE",
    "message": "Insufficient balance in account",
    "details": {
      "accountId": "ACC-123",
      "requestedAmount": 50000.00,
      "availableBalance": 30000.00
    },
    "timestamp": "2025-10-27T10:30:00Z",
    "requestId": "uuid-v4",
    "retryable": false,
    "supportContact": "support@finsync.com"
  }
}
```

### Standard Error Codes

| HTTP Code | Error Code | Description | Retryable |
|-----------|------------|-------------|-----------|
| 400 | `BAD_REQUEST` | Invalid request parameters | No |
| 401 | `UNAUTHORIZED` | Authentication failed | No |
| 403 | `FORBIDDEN` | Insufficient permissions | No |
| 404 | `NOT_FOUND` | Resource not found | No |
| 409 | `CONFLICT` | Duplicate request (idempotency) | No |
| 422 | `VALIDATION_ERROR` | Business validation failed | No |
| 429 | `RATE_LIMIT_EXCEEDED` | Too many requests | Yes |
| 500 | `INTERNAL_ERROR` | Server error | Yes |
| 503 | `SERVICE_UNAVAILABLE` | Service temporarily down | Yes |

---

## Implementation Priority Matrix

### Phase 1: Critical (P0) - Next 2 Weeks 🔥

**ATM Operations** (Already Completed ✅)
- ✅ ATM authentication
- ✅ ATM transactions
- ✅ Balance inquiry

**Core Banking - Foundation**
1. Customer Management
   - ❌ Create customer
   - ❌ Get customer details
   - ❌ KYC submission
   - ❌ KYC status check

2. Account Management
   - ❌ Create account
   - ❌ Get account details
   - ❌ Get account balance
   - ❌ Account statement
   - ❌ Update account status

3. Card Management
   - ❌ Issue card
   - ❌ Get card details
   - ❌ Block/unblock card
   - ❌ Activate card

4. Admin Operations
   - ❌ List ATMs
   - ❌ ATM status management
   - ❌ Cash replenishment
   - ❌ Cash reconciliation

**Estimated Effort**: 40-60 developer days

### Phase 2: Important (P1) - Next 4 Weeks 📋

**Transaction Management**
- ❌ Transaction history
- ❌ Transaction search
- ❌ Transaction receipt
- ❌ Dispute management

**Enhanced ATM Features**
- ❌ Mini statement
- ❌ PIN change
- ❌ Fast cash
- ❌ Session heartbeat

**Reporting**
- ❌ Daily summary report
- ❌ Fraud detection report
- ❌ Regulatory reports

**Customer Self-Service**
- ❌ Update profile
- ❌ Update limits
- ❌ Notification preferences

**Estimated Effort**: 30-40 developer days

### Phase 3: Nice-to-Have (P2) - Next 8 Weeks 🎯

**Analytics**
- ❌ Transaction trends
- ❌ Cash forecast
- ❌ Customer behavior analysis

**Advanced Features**
- ❌ Denomination preference
- ❌ Session extension
- ❌ Multi-factor authentication
- ❌ Biometric authentication

**Estimated Effort**: 20-30 developer days

---

## API Design Best Practices

### 1. RESTful Design Principles ✅

- **Resource-based URLs**: `/api/customers/{id}` not `/api/getCustomer`
- **HTTP verbs correctly**: GET (read), POST (create), PUT/PATCH (update), DELETE (delete)
- **Plural nouns**: `/api/accounts` not `/api/account`
- **Nested resources**: `/api/accounts/{id}/transactions`
- **Query parameters for filters**: `?fromDate=2025-01-01&status=ACTIVE`

### 2. Versioning Strategy 🔄

```http
# Option 1: URL versioning (Recommended)
GET /api/v1/customers/{id}
GET /api/v2/customers/{id}

# Option 2: Header versioning
GET /api/customers/{id}
Header: Accept-Version: v2

# Option 3: Content negotiation
GET /api/customers/{id}
Header: Accept: application/vnd.finsync.v2+json
```

### 3. Idempotency Implementation 🔒

**All mutation operations (POST, PUT, PATCH, DELETE) MUST be idempotent**:

```http
POST /atm/withdraw
Headers:
  Idempotency-Key: uuid-v4
  
Response:
  201 Created (first request)
  200 OK (subsequent requests with same key)
```

**Implementation**:
- Database-first pattern (as implemented in current system)
- UNIQUE constraint on `(atm_id, idempotency_key)`
- Return cached response for duplicate keys
- 24-hour TTL for idempotency records

### 4. Pagination Standards 📄

```http
GET /api/transactions?page=1&size=20&sort=createdAt:desc

Response:
{
  "data": [ ... ],
  "pagination": {
    "currentPage": 1,
    "totalPages": 50,
    "totalRecords": 1000,
    "pageSize": 20,
    "hasNext": true,
    "hasPrevious": false
  },
  "links": {
    "self": "/api/transactions?page=1&size=20",
    "next": "/api/transactions?page=2&size=20",
    "prev": null,
    "first": "/api/transactions?page=1&size=20",
    "last": "/api/transactions?page=50&size=20"
  }
}
```

### 5. Search & Filter Standards 🔍

```http
# Simple filters (query params)
GET /api/accounts?status=ACTIVE&accountType=SAVINGS

# Complex search (POST body)
POST /api/accounts/search
{
  "filters": {
    "status": ["ACTIVE", "FROZEN"],
    "accountType": "SAVINGS",
    "balanceRange": {
      "min": 10000,
      "max": 100000
    },
    "createdDateRange": {
      "from": "2025-01-01",
      "to": "2025-10-27"
    }
  },
  "sort": [
    { "field": "balance", "order": "DESC" },
    { "field": "createdAt", "order": "ASC" }
  ],
  "pagination": {
    "page": 1,
    "size": 20
  }
}
```

### 6. Response Standards 📦

**Success Response**:
```json
{
  "data": { ... },
  "meta": {
    "timestamp": "2025-10-27T10:30:00Z",
    "requestId": "uuid-v4",
    "version": "v1"
  }
}
```

**Error Response**:
```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Invalid request parameters",
    "details": [
      {
        "field": "amount",
        "message": "Amount must be greater than 0",
        "value": -100
      }
    ],
    "timestamp": "2025-10-27T10:30:00Z",
    "requestId": "uuid-v4"
  }
}
```

### 7. Async Operations 🔄

For long-running operations:

```http
POST /api/reports/monthly-statement
Response: 202 Accepted
{
  "jobId": "JOB-123",
  "status": "PROCESSING",
  "statusUrl": "/api/jobs/JOB-123/status",
  "estimatedCompletion": "2025-10-27T10:35:00Z"
}

GET /api/jobs/{jobId}/status
Response:
{
  "jobId": "JOB-123",
  "status": "COMPLETED|PROCESSING|FAILED",
  "progress": 100,
  "result": {
    "downloadUrl": "s3://reports/monthly-statement.pdf",
    "expiresAt": "2025-10-28T10:30:00Z"
  }
}
```

---

## Technology Stack Recommendations

### API Gateway
- **Spring Cloud Gateway** (Current) ✅
- Kong API Gateway (Alternative)
- AWS API Gateway (Cloud-native)

### Security
- **OAuth 2.0 / OpenID Connect** for authentication
- **mTLS** for ATM communication ✅ (Implemented)
- **JWT** for stateless session management
- **Redis** for session storage ✅ (Implemented)

### Documentation
- **OpenAPI 3.0 Specification** (Swagger)
- **Postman Collections** for testing
- **API Blueprint** for documentation

### Monitoring & Observability
- **Prometheus** for metrics
- **Grafana** for dashboards
- **ELK Stack** for logging
- **Jaeger/Zipkin** for distributed tracing

---

## Compliance Requirements

### RBI Guidelines (India)

1. **KYC Compliance**
   - Aadhaar-based e-KYC
   - Video KYC support
   - Customer Due Diligence (CDD)

2. **AML/CFT**
   - Transaction monitoring
   - Suspicious Transaction Reporting (STR)
   - Cash Transaction Reports (CTR) for transactions > ₹10 lakhs

3. **Data Protection**
   - PII data encryption
   - Data residency (India)
   - Right to be forgotten

4. **Transaction Limits**
   - ATM withdrawal: ₹10,000 per transaction, ₹40,000 per day
   - UPI: ₹1,00,000 per transaction
   - NEFT/RTGS: As per RBI guidelines

### PCI-DSS Compliance

- Card data encryption (PAN masking)
- Secure PIN handling
- Network segmentation
- Regular security audits

---

## Summary & Recommendations

### Current State Assessment
✅ **Strengths**:
- Robust ATM transaction APIs with idempotency
- Race condition fixes implemented
- Database-first pattern for reliability
- Good error handling and audit trails

❌ **Critical Gaps**:
- No customer management APIs
- No account management APIs
- No card management APIs
- No admin/operations APIs
- No reporting/analytics APIs

### Recommended Next Steps

1. **Immediate (Week 1-2)**:
   - Implement customer onboarding APIs
   - Implement KYC submission and approval
   - Implement basic account operations

2. **Short-term (Week 3-4)**:
   - Implement card management APIs
   - Implement transaction history and search
   - Implement admin ATM management

3. **Medium-term (Week 5-8)**:
   - Implement reporting APIs
   - Implement notification system
   - Implement dispute management

4. **Long-term (Week 9-12)**:
   - Analytics and forecasting
   - Advanced security features
   - Performance optimization

### Estimated Total Effort
- **Phase 1 (P0)**: 40-60 developer days
- **Phase 2 (P1)**: 30-40 developer days
- **Phase 3 (P2)**: 20-30 developer days
- **Total**: 90-130 developer days (~4-6 months for a team of 2-3 developers)

### Success Metrics
- API availability: 99.9%
- Response time: p95 < 500ms, p99 < 1s
- Error rate: < 0.1%
- Idempotency success rate: 100%
- Security compliance: 100% (PCI-DSS, RBI)

---

**Document Version**: 1.0  
**Last Updated**: October 27, 2025  
**Author**: GitHub Copilot  
**Project**: Banking System API Gateway


---

1. Deeply the models.
2. Pick endpoints one by one, and before writing code think about response and request DTOs about their fields, also, think about security about  more sensitive data.
3. Start implementing

Account Management:
POST: `/api/accounts`  // Open new account 
GET: `/api/accounts/{id}` // Get account details 
PUT: `/api/accounts/{id}` //Update account detailsFirst TP, understand the model
POST: `/api/accounts/{id}/close` Close account (soft close)
GET: `/api/customers/{id}/accounts`  //Get all accounts for customer.

---
## ApiResponse handling
ApiResponse:
    - success
    - error

MetaData (class)
    - requestId,
    - timestamp,
    - nextPageToken

ApiError (class)
    int code,
    String status,
    String message,
    Map<String, Object> details

SuccessResponse<T>(class):
    -  T data,
    - MetaData metadata

ErrorResponse:
        ApiError error,
        MetaData metadata

better and reach exception
Basic Example of my past app.
````

public enum UserException implements ApiException {
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "User not found"),
    USERS_NOT_FOUND(HttpStatus.NOT_FOUND, "Users not found"),
    CREATE_USER_FAILED(HttpStatus.valueOf(500), "Failed to create user"),
    DELETE_USER_FAILED(HttpStatus.valueOf(500), "Failed to delete user"),
    UPDATE_USER_FAILED(HttpStatus.valueOf(500), "Failed to update user"),
    METHOD_NOT_IMPLEMENTED(HttpStatus.NOT_IMPLEMENTED, "Method not implemented"),
    FOLLOW_USER_FAILED(HttpStatus.valueOf(500), "Failed to follow user"),
    UNFOLLOW_USER_FAILED(HttpStatus.valueOf(500), "Failed to unfollow user"),
    CHECK_FOLLOW_STATUS_FAILED(HttpStatus.valueOf(500), "Failed to check follow status");

    private final HttpStatus status;
    private final String message;

    UserException(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    @Override
    public HttpStatus getHttpStatus() {
        return status;
    }

    @Override
    public String getMessage() {
        return message;
    }

    @Override
    public int getCode() {
        return status.value();
    }
}```
