# ATM API Contract - Banking System

**Version**: 1.0.0  
**Last Updated**: November 8, 2025  
**Base URL**: `https://api.bankingsystem.com`  
**Protocol**: HTTPS  
**Content-Type**: `application/json`

---

## Table of Contents

1. [Overview](#overview)
2. [Authentication Flow](#authentication-flow)
3. [Security Requirements](#security-requirements)
4. [API Endpoints](#api-endpoints)
   - [Health Check APIs](#health-check-apis)
   - [Authentication APIs](#authentication-apis)
   - [Transaction APIs](#transaction-apis)
5. [Data Models](#data-models)
6. [Error Handling](#error-handling)
7. [Status Codes](#status-codes)
8. [Rate Limiting](#rate-limiting)
9. [Idempotency](#idempotency)
10. [Testing Guide](#testing-guide)
11. [Integration Examples](#integration-examples)

---

## Overview

The ATM API provides a secure interface for ATM machines to perform banking operations including authentication, withdrawals, deposits, transfers, and balance inquiries. The API uses session-based authentication with Redis for state management.

### Key Features

✅ **Session-Based Authentication**: Secure session management with Redis  
✅ **Idempotent Transactions**: Prevents duplicate transactions  
✅ **HSM Integration Ready**: PIN verification with Hardware Security Module support  
✅ **mTLS Support**: Mutual TLS authentication for production environments  
✅ **Real-time Balance Updates**: Immediate account balance synchronization  
✅ **Comprehensive Error Handling**: Detailed error codes and messages

### Technology Stack

- **Backend**: Spring Boot 3.5.6-SNAPSHOT (Java 21)
- **Session Store**: Redis 7-alpine
- **Database**: MySQL 8.0
- **Security**: BCrypt, Session tokens, mTLS (production)

---

## Authentication Flow

The ATM authentication follows a **3-step process**:

```
┌─────────┐                    ┌─────────────┐                    ┌──────────┐
│   ATM   │                    │   Gateway   │                    │  Redis   │
└────┬────┘                    └──────┬──────┘                    └────┬─────┘
     │                                │                                │
     │ 1. POST /atm/auth/init         │                                │
     │ (card details)                 │                                │
     ├───────────────────────────────>│                                │
     │                                │                                │
     │ 2. AuthInitResponse            │                                │
     │ (card validation success)      │                                │
     │<───────────────────────────────┤                                │
     │                                │                                │
     │ 3. POST /atm/auth/pin          │                                │
     │ (PIN verification)             │                                │
     ├───────────────────────────────>│                                │
     │                                │                                │
     │                                │ 4. Store session               │
     │                                ├───────────────────────────────>│
     │                                │                                │
     │ 5. PinVerificationResponse     │                                │
     │ (sessionToken)                 │                                │
     │<───────────────────────────────┤                                │
     │                                │                                │
     │ 6. Transaction APIs            │                                │
     │ (with sessionToken)            │                                │
     ├───────────────────────────────>│                                │
     │                                │                                │
     │ 7. POST /atm/session/end       │                                │
     │ (end session)                  │                                │
     ├───────────────────────────────>│                                │
     │                                │ 8. Delete session              │
     │                                ├───────────────────────────────>│
     │                                │                                │
     └────────────────────────────────┴────────────────────────────────┘
```

### Step-by-Step Guide

#### Step 1: Initialize Authentication
Call `/atm/auth/init` with card details to validate card existence and status.

#### Step 2: Verify PIN
Call `/atm/auth/pin` with PIN to authenticate and receive a session token.

#### Step 3: Perform Transactions
Use the session token for all subsequent transaction operations.

#### Step 4: End Session
Call `/atm/session/end` to properly close the session when user completes their operations.

---

## Security Requirements

### Development Environment
- HTTP is supported for development
- Session tokens are stored in Redis
- TLS session IDs are simulated

### Production Environment
- ✅ **HTTPS/TLS Required**: All communications must use TLS 1.2+
- ✅ **mTLS Authentication**: ATM must present valid client certificate
- ✅ **Certificate Validation**: Server validates ATM certificate serial number
- ✅ **Session Expiry**: Sessions expire after 5 minutes of inactivity
- ✅ **PIN Security**: PINs must be transmitted encrypted (HSM integration recommended)
- ✅ **Idempotency Keys**: Required for all financial transactions

### Headers Required

#### Development
```
Content-Type: application/json
Idempotency-Key: {unique-key-per-transaction}  (for transactions only)
```

#### Production (Additional)
```
X-ATM-Cert-Serial: {atm-certificate-serial-number}
X-ATM-ID: {registered-atm-identifier}
```

---

## API Endpoints

### Health Check APIs

---

#### 0. Basic Health Check

**Endpoint**: `GET /health`  
**Purpose**: Basic health check for monitoring and load balancers  
**Authentication**: None (Public endpoint)

##### Request

**Headers**: None required

##### Response

**Success (200 OK)**:
```json
{
  "status": "UP",
  "timestamp": "2025-11-08T10:30:45.123",
  "service": "Banking System API Gateway",
  "version": "1.0.0"
}
```

**Field Descriptions**:
| Field | Type | Description |
|-------|------|-------------|
| `status` | string | Always "UP" for basic health check |
| `timestamp` | string | Current server timestamp (ISO 8601) |
| `service` | string | Service name |
| `version` | string | API version |

##### Use Cases
- Load balancer health checks
- Simple uptime monitoring
- Quick service verification

##### Example cURL

```bash
curl -X GET https://api.bankingsystem.com/health
```

---

#### 0.1 Detailed Health Check

**Endpoint**: `GET /health/details`  
**Purpose**: Comprehensive health check with dependency status  
**Authentication**: None (Public endpoint)

##### Request

**Headers**: None required

##### Response

**Success (200 OK)** - All dependencies healthy:
```json
{
  "service": "Banking System API Gateway",
  "version": "1.0.0",
  "timestamp": "2025-11-08T10:30:45.123",
  "timezone": "America/New_York",
  "status": "UP",
  "checks": {
    "database": {
      "status": "UP",
      "database": "MySQL",
      "version": "8.0.35",
      "activeConnections": 5
    },
    "redis": {
      "status": "UP",
      "cache": "Redis",
      "operational": true
    },
    "memory": {
      "max": "4.00 GB",
      "allocated": "2.50 GB",
      "used": "1.80 GB",
      "free": "700.00 MB",
      "usagePercent": 45
    }
  }
}
```

**Degraded (503 Service Unavailable)** - One or more dependencies down:
```json
{
  "service": "Banking System API Gateway",
  "version": "1.0.0",
  "timestamp": "2025-11-08T10:30:45.123",
  "timezone": "America/New_York",
  "status": "DEGRADED",
  "checks": {
    "database": {
      "status": "DOWN",
      "error": "Connection timeout"
    },
    "redis": {
      "status": "UP",
      "cache": "Redis",
      "operational": true
    },
    "memory": {
      "max": "4.00 GB",
      "allocated": "2.50 GB",
      "used": "1.80 GB",
      "free": "700.00 MB",
      "usagePercent": 45
    }
  }
}
```

##### Use Cases
- Detailed system diagnostics
- Troubleshooting connectivity issues
- Monitoring dashboard integration
- Pre-deployment health verification

##### Example cURL

```bash
curl -X GET https://api.bankingsystem.com/health/details
```

---

#### 0.2 Readiness Probe

**Endpoint**: `GET /health/ready`  
**Purpose**: Check if service is ready to accept traffic  
**Authentication**: None (Public endpoint)

##### Request

**Headers**: None required

##### Response

**Ready (200 OK)**:
```json
{
  "status": "READY",
  "timestamp": "2025-11-08T10:30:45.123"
}
```

**Not Ready (503 Service Unavailable)**:
```json
{
  "status": "NOT_READY",
  "timestamp": "2025-11-08T10:30:45.123"
}
```

##### Use Cases
- Kubernetes readiness probe
- Load balancer traffic routing decisions
- Rolling deployment validation
- Service mesh integration

##### Example cURL

```bash
curl -X GET https://api.bankingsystem.com/health/ready
```

---

#### 0.3 Liveness Probe

**Endpoint**: `GET /health/live`  
**Purpose**: Check if service is alive (running)  
**Authentication**: None (Public endpoint)

##### Request

**Headers**: None required

##### Response

**Alive (200 OK)**:
```json
{
  "status": "ALIVE",
  "timestamp": "2025-11-08T10:30:45.123",
  "uptime": "2 days, 5 hours"
}
```

**Field Descriptions**:
| Field | Type | Description |
|-------|------|-------------|
| `status` | string | Always "ALIVE" if service is running |
| `timestamp` | string | Current server timestamp |
| `uptime` | string | Human-readable uptime duration |

##### Use Cases
- Kubernetes liveness probe
- Process restart decisions
- Service availability monitoring
- Uptime tracking

##### Example cURL

```bash
curl -X GET https://api.bankingsystem.com/health/live
```

---

### Authentication APIs

---

#### 1. Initialize Authentication

**Endpoint**: `POST /atm/auth/init`  
**Purpose**: Validate card details and retrieve card information  
**Authentication**: Optional certificate header in production

##### Request

**Headers**:
```
Content-Type: application/json
X-ATM-Cert-Serial: {certificate-serial}  (production only)
```

**Body**:
```json
{
  "atmId": "ATM-001",
  "cardNumber": "4532123456789012",
  "expiry": "12/27",
  "cvv": "123"
}
```

**Field Descriptions**:
| Field | Type | Required | Description | Validation |
|-------|------|----------|-------------|------------|
| `atmId` | string | Yes | Unique ATM identifier | Alphanumeric, max 50 chars |
| `cardNumber` | string | Yes | 16-digit card number | 16 digits, valid Luhn check |
| `expiry` | string | Yes | Card expiry (MM/YY) | Format: MM/YY, future date |
| `cvv` | string | Yes | 3-digit CVV | 3 digits |

##### Response

**Success (200 OK)**:
```json
{
  "cardHolderName": "JOHN DOE",
  "accountType": "SAVINGS",
  "accountNumber": "1234567890",
  "cardNumber": "4532********9012",
  "expiryDate": "12/27",
  "cardStatus": "ACTIVE",
  "cardType": "DEBIT",
  "status": "SUCCESS"
}
```

**Field Descriptions**:
| Field | Type | Description |
|-------|------|-------------|
| `cardHolderName` | string | Name embossed on card (uppercase) |
| `accountType` | string | SAVINGS, CURRENT, CREDIT |
| `accountNumber` | string | Linked account number |
| `cardNumber` | string | Masked card number (first 4 and last 4 digits visible) |
| `expiryDate` | string | Card expiry date |
| `cardStatus` | string | ACTIVE, BLOCKED, EXPIRED |
| `cardType` | string | DEBIT, CREDIT, PREPAID |
| `status` | string | Operation status |

**Error (400 Bad Request)**:
```json
{
  "error": "AUTH_FAILED",
  "message": "Card not found or invalid details"
}
```

##### Example cURL

```bash
curl -X POST https://api.bankingsystem.com/atm/auth/init \
  -H "Content-Type: application/json" \
  -H "X-ATM-Cert-Serial: ATM-CERT-12345" \
  -d '{
    "atmId": "ATM-001",
    "cardNumber": "4532123456789012",
    "expiry": "12/27",
    "cvv": "123"
  }'
```

---

#### 2. Verify PIN

**Endpoint**: `POST /atm/auth/pin`  
**Purpose**: Verify PIN and create authenticated session  
**Authentication**: Optional certificate header in production

##### Request

**Headers**:
```
Content-Type: application/json
X-ATM-Cert-Serial: {certificate-serial}  (production only)
```

**Body**:
```json
{
  "atmId": "ATM-001",
  "cardNumber": "4532123456789012",
  "pin": "1234"
}
```

**Field Descriptions**:
| Field | Type | Required | Description | Validation |
|-------|------|----------|-------------|------------|
| `atmId` | string | Yes | Unique ATM identifier | Alphanumeric, max 50 chars |
| `cardNumber` | string | Yes | 16-digit card number | 16 digits |
| `pin` | string | Yes | 4 or 6-digit PIN | 4-6 digits |

##### Response

**Success (200 OK)**:
```json
{
  "sessionId": "sess_7f3d8e9a2b1c4f5g6h7i8j9k",
  "expiresIn": 300,
  "accountId": "ACC-1234567890"
}
```

**Field Descriptions**:
| Field | Type | Description |
|-------|------|-------------|
| `sessionId` | string | Unique session token (use for all subsequent transactions) |
| `expiresIn` | integer | Session expiry time in seconds (typically 300 = 5 minutes) |
| `accountId` | string | Account ID linked to the card |

**Error (401 Unauthorized)**:
```json
{
  "error": "PIN_VERIFICATION_FAILED",
  "message": "Incorrect PIN. 2 attempts remaining."
}
```

##### Security Notes

⚠️ **PIN Lockout**: After 3 failed attempts, card is temporarily locked  
⚠️ **HSM Integration**: In production, PIN verification should use HSM  
⚠️ **Encryption**: PIN should be encrypted in transit using mTLS

##### Example cURL

```bash
curl -X POST https://api.bankingsystem.com/atm/auth/pin \
  -H "Content-Type: application/json" \
  -H "X-ATM-Cert-Serial: ATM-CERT-12345" \
  -d '{
    "atmId": "ATM-001",
    "cardNumber": "4532123456789012",
    "pin": "1234"
  }'
```

---

#### 3. End Session

**Endpoint**: `POST /atm/session/end`  
**Purpose**: Properly close ATM session and release resources  
**Authentication**: Session token

##### Request

**Headers**:
```
Content-Type: application/json
Idempotency-Key: {unique-key}  (optional but recommended)
```

**Body**:
```json
{
  "sessionToken": "sess_7f3d8e9a2b1c4f5g6h7i8j9k",
  "atmId": "ATM-001"
}
```

**Field Descriptions**:
| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `sessionToken` | string | Yes | Session token from PIN verification |
| `atmId` | string | Yes | ATM identifier |

##### Response

**Success (200 OK)**:
```json
{
  "status": "SESSION_CLOSED",
  "message": "Session ended successfully"
}
```

**Error (400 Bad Request)**:
```json
{
  "error": "SESSION_END_FAILED",
  "message": "Invalid session token"
}
```

##### Example cURL

```bash
curl -X POST https://api.bankingsystem.com/atm/session/end \
  -H "Content-Type: application/json" \
  -d '{
    "sessionToken": "sess_7f3d8e9a2b1c4f5g6h7i8j9k",
    "atmId": "ATM-001"
  }'
```

---

### Transaction APIs

All transaction APIs require:
- ✅ Active session token from PIN verification
- ✅ `Idempotency-Key` header to prevent duplicate transactions
- ✅ Valid ATM ID

---

#### 4. Cash Withdrawal

**Endpoint**: `POST /atm/withdraw`  
**Purpose**: Withdraw cash from account  
**Authentication**: Session token required

##### Request

**Headers**:
```
Content-Type: application/json
Idempotency-Key: {unique-transaction-id}  ⚠️ REQUIRED
```

**Body**:
```json
{
  "sessionToken": "sess_7f3d8e9a2b1c4f5g6h7i8j9k",
  "atmId": "ATM-001",
  "amount": 500.00
}
```

**Field Descriptions**:
| Field | Type | Required | Description | Validation |
|-------|------|----------|-------------|------------|
| `sessionToken` | string | Yes | Active session token | From PIN verification |
| `atmId` | string | Yes | ATM identifier | Must match session |
| `amount` | decimal | Yes | Withdrawal amount | > 0, multiple of 100 or 500 |

##### Response

**Success (200 OK)**:
```json
{
  "transactionId": "TXN-20251108-000123",
  "status": "SUCCESS",
  "amount": 500.00,
  "balanceAfter": 4500.00,
  "message": "Withdrawal successful"
}
```

**Field Descriptions**:
| Field | Type | Description |
|-------|------|-------------|
| `transactionId` | string | Unique transaction identifier |
| `status` | string | SUCCESS, FAILED, PENDING |
| `amount` | decimal | Withdrawn amount |
| `balanceAfter` | decimal | Account balance after withdrawal |
| `message` | string | Human-readable message |

**Error Responses**:

**Insufficient Funds (400)**:
```json
{
  "error": "WITHDRAWAL_FAILED",
  "message": "Insufficient funds. Available balance: 300.00"
}
```

**Invalid Amount (400)**:
```json
{
  "error": "WITHDRAWAL_FAILED",
  "message": "Amount must be a multiple of 100"
}
```

**Session Expired (401)**:
```json
{
  "error": "SESSION_EXPIRED",
  "message": "Session has expired. Please authenticate again."
}
```

##### Business Rules

- ✅ Minimum withdrawal: $100
- ✅ Maximum withdrawal: $5,000 per transaction
- ✅ Amount must be multiple of 100 or 500 (denomination constraint)
- ✅ Must have sufficient balance (excluding holds)
- ✅ Respects daily withdrawal limits

##### Example cURL

```bash
curl -X POST https://api.bankingsystem.com/atm/withdraw \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: ATM001-20251108-001" \
  -d '{
    "sessionToken": "sess_7f3d8e9a2b1c4f5g6h7i8j9k",
    "atmId": "ATM-001",
    "amount": 500.00
  }'
```

---

#### 5. Cash Deposit

**Endpoint**: `POST /atm/deposit`  
**Purpose**: Deposit cash to account  
**Authentication**: Session token required

##### Request

**Headers**:
```
Content-Type: application/json
Idempotency-Key: {unique-transaction-id}  ⚠️ REQUIRED
```

**Body**:
```json
{
  "sessionToken": "sess_7f3d8e9a2b1c4f5g6h7i8j9k",
  "atmId": "ATM-001",
  "amount": 1000.00
}
```

**Field Descriptions**:
| Field | Type | Required | Description | Validation |
|-------|------|----------|-------------|------------|
| `sessionToken` | string | Yes | Active session token | From PIN verification |
| `atmId` | string | Yes | ATM identifier | Must match session |
| `amount` | decimal | Yes | Deposit amount | > 0, max $50,000 |

##### Response

**Success (200 OK)**:
```json
{
  "transactionId": "TXN-20251108-000124",
  "status": "SUCCESS",
  "amount": 1000.00,
  "balanceAfter": 6000.00,
  "message": "Deposit successful"
}
```

**Error (400 Bad Request)**:
```json
{
  "error": "DEPOSIT_FAILED",
  "message": "Amount exceeds daily deposit limit"
}
```

##### Business Rules

- ✅ Minimum deposit: $10
- ✅ Maximum deposit: $50,000 per transaction
- ✅ May require verification for large amounts
- ✅ Immediate credit to account

##### Example cURL

```bash
curl -X POST https://api.bankingsystem.com/atm/deposit \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: ATM001-20251108-002" \
  -d '{
    "sessionToken": "sess_7f3d8e9a2b1c4f5g6h7i8j9k",
    "atmId": "ATM-001",
    "amount": 1000.00
  }'
```

---

#### 6. Fund Transfer

**Endpoint**: `POST /atm/transfer`  
**Purpose**: Transfer funds to another account  
**Authentication**: Session token required

##### Request

**Headers**:
```
Content-Type: application/json
Idempotency-Key: {unique-transaction-id}  ⚠️ REQUIRED
```

**Body**:
```json
{
  "sessionToken": "sess_7f3d8e9a2b1c4f5g6h7i8j9k",
  "atmId": "ATM-001",
  "toAccountNumber": "9876543210",
  "amount": 250.00,
  "remarks": "Bill payment"
}
```

**Field Descriptions**:
| Field | Type | Required | Description | Validation |
|-------|------|----------|-------------|------------|
| `sessionToken` | string | Yes | Active session token | From PIN verification |
| `atmId` | string | Yes | ATM identifier | Must match session |
| `toAccountNumber` | string | Yes | Beneficiary account number | 10 digits, valid account |
| `amount` | decimal | Yes | Transfer amount | > 0, max $10,000 |
| `remarks` | string | No | Transfer notes | Max 200 chars |

##### Response

**Success (200 OK)**:
```json
{
  "transactionId": "TXN-20251108-000125",
  "status": "SUCCESS",
  "amount": 250.00,
  "toAccountNumber": "9876543210",
  "balanceAfter": 5750.00,
  "message": "Transfer successful"
}
```

**Field Descriptions**:
| Field | Type | Description |
|-------|------|-------------|
| `transactionId` | string | Unique transaction identifier |
| `status` | string | SUCCESS, FAILED, PENDING |
| `amount` | decimal | Transferred amount |
| `toAccountNumber` | string | Beneficiary account |
| `balanceAfter` | decimal | Sender's balance after transfer |
| `message` | string | Human-readable message |

**Error Responses**:

**Invalid Account (400)**:
```json
{
  "error": "TRANSFER_FAILED",
  "message": "Beneficiary account does not exist"
}
```

**Insufficient Funds (400)**:
```json
{
  "error": "TRANSFER_FAILED",
  "message": "Insufficient funds for transfer"
}
```

##### Business Rules

- ✅ Minimum transfer: $10
- ✅ Maximum transfer: $10,000 per transaction
- ✅ Cannot transfer to same account
- ✅ Beneficiary account must exist and be active
- ✅ Must have sufficient balance

##### Example cURL

```bash
curl -X POST https://api.bankingsystem.com/atm/transfer \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: ATM001-20251108-003" \
  -d '{
    "sessionToken": "sess_7f3d8e9a2b1c4f5g6h7i8j9k",
    "atmId": "ATM-001",
    "toAccountNumber": "9876543210",
    "amount": 250.00,
    "remarks": "Bill payment"
  }'
```

---

#### 7. Balance Inquiry

**Endpoint**: `GET /atm/balance`  
**Purpose**: Get current account balance  
**Authentication**: Session token required

##### Request

**Headers**:
```
Content-Type: application/json
```

**Query Parameters**:
```
sessionToken={session-token}
atmId={atm-id}
```

**Parameter Descriptions**:
| Parameter | Type | Required | Description |
|-----------|------|----------|-------------|
| `sessionToken` | string | Yes | Active session token |
| `atmId` | string | Yes | ATM identifier |

##### Response

**Success (200 OK)**:
```json
{
  "accountNumber": "1234567890",
  "accountType": "SAVINGS",
  "balance": 5750.00,
  "holdAmount": 0.00,
  "availableBalance": 5750.00,
  "currency": "USD"
}
```

**Field Descriptions**:
| Field | Type | Description |
|-------|------|-------------|
| `accountNumber` | string | Account number |
| `accountType` | string | SAVINGS, CURRENT, CREDIT |
| `balance` | decimal | Total account balance |
| `holdAmount` | decimal | Amount on hold (pending transactions) |
| `availableBalance` | decimal | Available for withdrawal (balance - hold) |
| `currency` | string | Currency code (ISO 4217) |

**Error (401 Unauthorized)**:
```json
{
  "error": "SESSION_EXPIRED",
  "message": "Session has expired. Please authenticate again."
}
```

##### Example cURL

```bash
curl -X GET "https://api.bankingsystem.com/atm/balance?sessionToken=sess_7f3d8e9a2b1c4f5g6h7i8j9k&atmId=ATM-001" \
  -H "Content-Type: application/json"
```

---

#### 8. Change PIN

**Endpoint**: `POST /atm/pin-change`  
**Purpose**: Change ATM PIN  
**Authentication**: Session token required

##### Request

**Headers**:
```
Content-Type: application/json
```

**Body**:
```json
{
  "sessionToken": "sess_7f3d8e9a2b1c4f5g6h7i8j9k",
  "atmId": "ATM-001",
  "oldPin": "1234",
  "newPin": "5678"
}
```

**Field Descriptions**:
| Field | Type | Required | Description | Validation |
|-------|------|----------|-------------|------------|
| `sessionToken` | string | Yes | Active session token | From PIN verification |
| `atmId` | string | Yes | ATM identifier | Must match session |
| `oldPin` | string | Yes | Current PIN | 4-6 digits |
| `newPin` | string | Yes | New PIN | 4-6 digits, different from old PIN |

##### Response

**Success (200 OK)**:
```json
{
  "status": "SUCCESS",
  "message": "PIN changed successfully"
}
```

**Error Responses**:

**Incorrect Old PIN (401)**:
```json
{
  "error": "INVALID_PIN",
  "message": "Current PIN is incorrect"
}
```

**Weak New PIN (400)**:
```json
{
  "error": "PIN_CHANGE_FAILED",
  "message": "New PIN cannot be sequential (e.g., 1234)"
}
```

**Session Expired (401)**:
```json
{
  "error": "SESSION_EXPIRED",
  "message": "Session has expired. Please authenticate again."
}
```

##### PIN Validation Rules

- ✅ Must be 4 or 6 digits
- ✅ Cannot be sequential (e.g., 1234, 4321)
- ✅ Cannot be repetitive (e.g., 1111, 2222)
- ✅ Cannot match date of birth (if available)
- ✅ Must be different from old PIN

##### Example cURL

```bash
curl -X POST https://api.bankingsystem.com/atm/pin-change \
  -H "Content-Type: application/json" \
  -d '{
    "sessionToken": "sess_7f3d8e9a2b1c4f5g6h7i8j9k",
    "atmId": "ATM-001",
    "oldPin": "1234",
    "newPin": "5678"
  }'
```

---

## Data Models

### Complete Type Definitions

#### AuthInitRequest
```typescript
{
  atmId: string;          // Unique ATM identifier
  cardNumber: string;     // 16-digit card number
  expiry: string;         // MM/YY format
  cvv: string;            // 3-digit CVV
}
```

#### AuthInitResponse
```typescript
{
  cardHolderName: string;   // Cardholder name (uppercase)
  accountType: string;      // SAVINGS | CURRENT | CREDIT
  accountNumber: string;    // Linked account number
  cardNumber: string;       // Masked (4532********9012)
  expiryDate: string;       // MM/YY
  cardStatus: string;       // ACTIVE | BLOCKED | EXPIRED
  cardType: string;         // DEBIT | CREDIT | PREPAID
  status: string;           // SUCCESS | FAILED
}
```

#### PinVerificationRequest
```typescript
{
  atmId: string;          // ATM identifier
  cardNumber: string;     // 16-digit card number
  pin: string;            // 4-6 digit PIN
}
```

#### PinVerificationResponse
```typescript
{
  sessionId: string;      // Session token for transactions
  expiresIn: number;      // Session expiry in seconds (300)
  accountId: string;      // Account ID
}
```

#### WithdrawRequest
```typescript
{
  sessionToken: string;   // Active session token
  atmId: string;          // ATM identifier
  amount: number;         // Withdrawal amount (decimal)
}
```

#### WithdrawResponse
```typescript
{
  transactionId: string;  // Unique transaction ID
  status: string;         // SUCCESS | FAILED | PENDING
  amount: number;         // Withdrawn amount
  balanceAfter: number;   // Balance after withdrawal
  message: string;        // Status message
}
```

#### DepositRequest
```typescript
{
  sessionToken: string;   // Active session token
  atmId: string;          // ATM identifier
  amount: number;         // Deposit amount (decimal)
}
```

#### DepositResponse
```typescript
{
  transactionId: string;  // Unique transaction ID
  status: string;         // SUCCESS | FAILED | PENDING
  amount: number;         // Deposited amount
  balanceAfter: number;   // Balance after deposit
  message: string;        // Status message
}
```

#### TransferRequest
```typescript
{
  sessionToken: string;   // Active session token
  atmId: string;          // ATM identifier
  toAccountNumber: string; // Beneficiary account (10 digits)
  amount: number;         // Transfer amount (decimal)
  remarks?: string;       // Optional transfer notes (max 200 chars)
}
```

#### TransferResponse
```typescript
{
  transactionId: string;  // Unique transaction ID
  status: string;         // SUCCESS | FAILED | PENDING
  amount: number;         // Transferred amount
  toAccountNumber: string; // Beneficiary account
  balanceAfter: number;   // Balance after transfer
  message: string;        // Status message
}
```

#### BalanceResponse
```typescript
{
  accountNumber: string;   // Account number
  accountType: string;     // SAVINGS | CURRENT | CREDIT
  balance: number;         // Total balance
  holdAmount: number;      // Amount on hold
  availableBalance: number; // Available for withdrawal
  currency: string;        // Currency code (ISO 4217)
}
```

#### PinChangeRequest
```typescript
{
  sessionToken: string;   // Active session token
  atmId: string;          // ATM identifier
  oldPin: string;         // Current PIN
  newPin: string;         // New PIN (4-6 digits)
}
```

#### PinChangeResponse
```typescript
{
  status: string;         // SUCCESS | FAILED
  message: string;        // Status message
}
```

#### SessionEndRequest
```typescript
{
  sessionToken: string;   // Session token to end
  atmId: string;          // ATM identifier
}
```

#### SessionEndResponse
```typescript
{
  status: string;         // SESSION_CLOSED
  message: string;        // Status message
}
```

#### ErrorResponse
```typescript
{
  error: string;          // Error code
  message: string;        // Error description
}
```

---

## Error Handling

### Error Response Format

All errors follow a consistent structure:

```json
{
  "error": "ERROR_CODE",
  "message": "Human-readable error description"
}
```

### Error Codes

#### Authentication Errors (401)

| Error Code | HTTP Status | Description | Resolution |
|------------|-------------|-------------|------------|
| `SESSION_EXPIRED` | 401 | Session has expired | Re-authenticate with PIN |
| `INVALID_SESSION` | 401 | Invalid session token | Re-authenticate with PIN |
| `PIN_VERIFICATION_FAILED` | 401 | Incorrect PIN | Verify PIN, 3 attempts allowed |
| `INVALID_PIN` | 401 | Invalid PIN format | Use 4-6 digit PIN |
| `CARD_LOCKED` | 401 | Card locked due to failed attempts | Contact customer service |

#### Validation Errors (400)

| Error Code | HTTP Status | Description | Resolution |
|------------|-------------|-------------|------------|
| `AUTH_FAILED` | 400 | Authentication initialization failed | Verify card details |
| `INVALID_CARD` | 400 | Invalid card number | Check card number |
| `CARD_EXPIRED` | 400 | Card has expired | Use valid card |
| `CARD_BLOCKED` | 400 | Card is blocked | Contact customer service |
| `INVALID_AMOUNT` | 400 | Invalid transaction amount | Check amount constraints |
| `INSUFFICIENT_FUNDS` | 400 | Not enough balance | Check available balance |
| `INVALID_ACCOUNT` | 400 | Beneficiary account invalid | Verify account number |

#### Transaction Errors (400)

| Error Code | HTTP Status | Description | Resolution |
|------------|-------------|-------------|------------|
| `WITHDRAWAL_FAILED` | 400 | Withdrawal failed | Check error message for details |
| `DEPOSIT_FAILED` | 400 | Deposit failed | Check error message for details |
| `TRANSFER_FAILED` | 400 | Transfer failed | Verify beneficiary account |
| `PIN_CHANGE_FAILED` | 400 | PIN change failed | Follow PIN rules |
| `SESSION_END_FAILED` | 400 | Session end failed | Retry or session may be expired |

#### Server Errors (500)

| Error Code | HTTP Status | Description | Resolution |
|------------|-------------|-------------|------------|
| `INTERNAL_ERROR` | 500 | Internal server error | Retry after some time |
| `SERVICE_UNAVAILABLE` | 503 | Service temporarily unavailable | Retry after some time |

### Error Handling Best Practices

1. **Always check HTTP status code first**
2. **Parse error code for programmatic handling**
3. **Display message to user for human-readable explanation**
4. **Log full error response for debugging**
5. **Implement retry logic for 5xx errors**
6. **Do NOT retry authentication errors (401)**

---

## Status Codes

### HTTP Status Code Reference

| Status Code | Meaning | Use Cases |
|-------------|---------|-----------|
| `200 OK` | Success | Successful request and response |
| `400 Bad Request` | Client error | Invalid request, validation errors |
| `401 Unauthorized` | Authentication required | Session expired, invalid PIN |
| `403 Forbidden` | Access denied | Insufficient permissions |
| `404 Not Found` | Resource not found | Invalid endpoint |
| `429 Too Many Requests` | Rate limit exceeded | Too many requests in short time |
| `500 Internal Server Error` | Server error | Unexpected server issue |
| `503 Service Unavailable` | Service down | Maintenance or overload |

---

## Rate Limiting

### Default Limits

| Endpoint Type | Requests per Minute | Requests per Hour |
|---------------|---------------------|-------------------|
| Authentication (`/atm/auth/*`) | 10 | 100 |
| Transactions (`/atm/withdraw`, `/atm/deposit`, `/atm/transfer`) | 5 | 50 |
| Balance Inquiry (`/atm/balance`) | 20 | 200 |
| PIN Change (`/atm/pin-change`) | 3 | 10 |

### Rate Limit Headers

```
X-RateLimit-Limit: 10
X-RateLimit-Remaining: 8
X-RateLimit-Reset: 1699488000
```

### Rate Limit Exceeded Response

**Status**: `429 Too Many Requests`

```json
{
  "error": "RATE_LIMIT_EXCEEDED",
  "message": "Too many requests. Please try again after 60 seconds.",
  "retryAfter": 60
}
```

---

## Idempotency

### Why Idempotency Matters

Idempotency ensures that duplicate requests (e.g., due to network issues) don't result in duplicate transactions.

### Implementation

**All financial transaction endpoints require `Idempotency-Key` header:**

- `/atm/withdraw`
- `/atm/deposit`
- `/atm/transfer`

### Idempotency Key Format

```
{atmId}-{date}-{sequence}
```

**Example**: `ATM001-20251108-001`

### How It Works

1. **First Request**: Transaction is processed, result stored with idempotency key
2. **Duplicate Request**: Same idempotency key returns cached result (no duplicate transaction)
3. **Key Expiry**: Keys expire after 24 hours

### Example

```bash
# First request - processes transaction
curl -X POST https://api.bankingsystem.com/atm/withdraw \
  -H "Idempotency-Key: ATM001-20251108-001" \
  -d '{"sessionToken":"sess_abc","atmId":"ATM-001","amount":100}'

# Duplicate request (e.g., retry) - returns same result, no duplicate withdrawal
curl -X POST https://api.bankingsystem.com/atm/withdraw \
  -H "Idempotency-Key: ATM001-20251108-001" \
  -d '{"sessionToken":"sess_abc","atmId":"ATM-001","amount":100}'
```

### Best Practices

✅ **Generate unique keys**: Use `{atmId}-{timestamp}-{sequence}`  
✅ **Store keys**: Keep track of used keys to avoid collisions  
✅ **Retry safely**: Use same key for retries  
✅ **Don't reuse**: Never reuse keys across different transactions

---

## Testing Guide

### Test Environment

**Base URL**: `https://api-test.bankingsystem.com`

### Test Cards

| Card Number | PIN | Account Type | Balance | Status |
|-------------|-----|--------------|---------|--------|
| 4532123456789012 | 1234 | SAVINGS | $10,000 | ACTIVE |
| 4532987654321098 | 5678 | CURRENT | $5,000 | ACTIVE |
| 4532111122223333 | 9999 | CREDIT | $2,000 | BLOCKED |
| 4532444455556666 | 0000 | SAVINGS | $100 | ACTIVE (Low balance) |

### Test ATM IDs

- `ATM-TEST-001`
- `ATM-TEST-002`

### Complete Test Flow

#### Step 1: Initialize Authentication

```bash
curl -X POST https://api-test.bankingsystem.com/atm/auth/init \
  -H "Content-Type: application/json" \
  -d '{
    "atmId": "ATM-TEST-001",
    "cardNumber": "4532123456789012",
    "expiry": "12/27",
    "cvv": "123"
  }'
```

**Expected Response**:
```json
{
  "cardHolderName": "TEST USER",
  "accountType": "SAVINGS",
  "accountNumber": "1234567890",
  "cardNumber": "4532********9012",
  "expiryDate": "12/27",
  "cardStatus": "ACTIVE",
  "cardType": "DEBIT",
  "status": "SUCCESS"
}
```

#### Step 2: Verify PIN

```bash
curl -X POST https://api-test.bankingsystem.com/atm/auth/pin \
  -H "Content-Type: application/json" \
  -d '{
    "atmId": "ATM-TEST-001",
    "cardNumber": "4532123456789012",
    "pin": "1234"
  }'
```

**Expected Response**:
```json
{
  "sessionId": "sess_test_7f3d8e9a2b1c4f5g6h7i8j9k",
  "expiresIn": 300,
  "accountId": "ACC-1234567890"
}
```

**Save the `sessionId` for next steps!**

#### Step 3: Check Balance

```bash
curl -X GET "https://api-test.bankingsystem.com/atm/balance?sessionToken=sess_test_7f3d8e9a2b1c4f5g6h7i8j9k&atmId=ATM-TEST-001" \
  -H "Content-Type: application/json"
```

#### Step 4: Withdraw Cash

```bash
curl -X POST https://api-test.bankingsystem.com/atm/withdraw \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: ATM-TEST-001-20251108-001" \
  -d '{
    "sessionToken": "sess_test_7f3d8e9a2b1c4f5g6h7i8j9k",
    "atmId": "ATM-TEST-001",
    "amount": 500.00
  }'
```

#### Step 5: End Session

```bash
curl -X POST https://api-test.bankingsystem.com/atm/session/end \
  -H "Content-Type: application/json" \
  -d '{
    "sessionToken": "sess_test_7f3d8e9a2b1c4f5g6h7i8j9k",
    "atmId": "ATM-TEST-001"
  }'
```

### Test Scenarios

#### Scenario 1: Successful Withdrawal
1. Initialize auth → 200 OK
2. Verify PIN → 200 OK (get session token)
3. Withdraw $500 → 200 OK
4. End session → 200 OK

#### Scenario 2: Insufficient Funds
1. Initialize auth with card 4532444455556666 → 200 OK
2. Verify PIN (9999) → 200 OK
3. Withdraw $500 → 400 Bad Request (insufficient funds)

#### Scenario 3: Invalid PIN
1. Initialize auth → 200 OK
2. Verify PIN with wrong PIN → 401 Unauthorized
3. Retry up to 3 times → Card locked after 3 attempts

#### Scenario 4: Session Expiry
1. Initialize auth → 200 OK
2. Verify PIN → 200 OK
3. Wait 5+ minutes
4. Try to withdraw → 401 Unauthorized (session expired)

#### Scenario 5: Idempotency Test
1. Initialize auth → 200 OK
2. Verify PIN → 200 OK
3. Withdraw $500 with key `TEST-001` → 200 OK (transaction processed)
4. Repeat withdrawal with same key → 200 OK (same response, no duplicate)

---

## Integration Examples

### Java (Spring Boot)

```java
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;
import java.math.BigDecimal;

public class AtmApiClient {
    
    private static final String BASE_URL = "https://api.bankingsystem.com";
    private final RestTemplate restTemplate = new RestTemplate();
    
    // Step 1: Initialize Authentication
    public AuthInitResponse initAuth(String atmId, String cardNumber, 
                                     String expiry, String cvv) {
        String url = BASE_URL + "/atm/auth/init";
        
        AuthInitRequest request = new AuthInitRequest(atmId, cardNumber, expiry, cvv);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        
        HttpEntity<AuthInitRequest> entity = new HttpEntity<>(request, headers);
        
        ResponseEntity<AuthInitResponse> response = 
            restTemplate.postForEntity(url, entity, AuthInitResponse.class);
        
        return response.getBody();
    }
    
    // Step 2: Verify PIN
    public PinVerificationResponse verifyPin(String atmId, String cardNumber, 
                                            String pin) {
        String url = BASE_URL + "/atm/auth/pin";
        
        PinVerificationRequest request = new PinVerificationRequest(atmId, cardNumber, pin);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        
        HttpEntity<PinVerificationRequest> entity = new HttpEntity<>(request, headers);
        
        ResponseEntity<PinVerificationResponse> response = 
            restTemplate.postForEntity(url, entity, PinVerificationResponse.class);
        
        return response.getBody();
    }
    
    // Step 3: Withdraw Cash
    public WithdrawResponse withdraw(String sessionToken, String atmId, 
                                     BigDecimal amount, String idempotencyKey) {
        String url = BASE_URL + "/atm/withdraw";
        
        WithdrawRequest request = new WithdrawRequest(sessionToken, atmId, amount);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Idempotency-Key", idempotencyKey);
        
        HttpEntity<WithdrawRequest> entity = new HttpEntity<>(request, headers);
        
        ResponseEntity<WithdrawResponse> response = 
            restTemplate.postForEntity(url, entity, WithdrawResponse.class);
        
        return response.getBody();
    }
    
    // Complete Flow Example
    public void performWithdrawal() {
        String atmId = "ATM-001";
        String cardNumber = "4532123456789012";
        String pin = "1234";
        BigDecimal amount = new BigDecimal("500.00");
        
        try {
            // Step 1: Init auth
            AuthInitResponse initResponse = initAuth(atmId, cardNumber, "12/27", "123");
            System.out.println("Card validated: " + initResponse.getCardHolderName());
            
            // Step 2: Verify PIN
            PinVerificationResponse pinResponse = verifyPin(atmId, cardNumber, pin);
            String sessionToken = pinResponse.getSessionId();
            System.out.println("Session created: " + sessionToken);
            
            // Step 3: Withdraw
            String idempotencyKey = atmId + "-" + System.currentTimeMillis();
            WithdrawResponse withdrawResponse = withdraw(sessionToken, atmId, amount, idempotencyKey);
            System.out.println("Withdrawal successful: " + withdrawResponse.getTransactionId());
            System.out.println("Balance after: " + withdrawResponse.getBalanceAfter());
            
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
        }
    }
}
```

### Python

```python
import requests
from decimal import Decimal
from datetime import datetime

class AtmApiClient:
    
    def __init__(self, base_url="https://api.bankingsystem.com"):
        self.base_url = base_url
        self.session = requests.Session()
    
    def init_auth(self, atm_id, card_number, expiry, cvv):
        """Step 1: Initialize Authentication"""
        url = f"{self.base_url}/atm/auth/init"
        
        payload = {
            "atmId": atm_id,
            "cardNumber": card_number,
            "expiry": expiry,
            "cvv": cvv
        }
        
        response = self.session.post(url, json=payload)
        response.raise_for_status()
        return response.json()
    
    def verify_pin(self, atm_id, card_number, pin):
        """Step 2: Verify PIN"""
        url = f"{self.base_url}/atm/auth/pin"
        
        payload = {
            "atmId": atm_id,
            "cardNumber": card_number,
            "pin": pin
        }
        
        response = self.session.post(url, json=payload)
        response.raise_for_status()
        return response.json()
    
    def withdraw(self, session_token, atm_id, amount, idempotency_key):
        """Step 3: Withdraw Cash"""
        url = f"{self.base_url}/atm/withdraw"
        
        headers = {
            "Idempotency-Key": idempotency_key
        }
        
        payload = {
            "sessionToken": session_token,
            "atmId": atm_id,
            "amount": float(amount)
        }
        
        response = self.session.post(url, json=payload, headers=headers)
        response.raise_for_status()
        return response.json()
    
    def get_balance(self, session_token, atm_id):
        """Get Balance"""
        url = f"{self.base_url}/atm/balance"
        
        params = {
            "sessionToken": session_token,
            "atmId": atm_id
        }
        
        response = self.session.get(url, params=params)
        response.raise_for_status()
        return response.json()
    
    def end_session(self, session_token, atm_id):
        """End Session"""
        url = f"{self.base_url}/atm/session/end"
        
        payload = {
            "sessionToken": session_token,
            "atmId": atm_id
        }
        
        response = self.session.post(url, json=payload)
        response.raise_for_status()
        return response.json()

# Usage Example
def main():
    client = AtmApiClient()
    
    atm_id = "ATM-001"
    card_number = "4532123456789012"
    pin = "1234"
    amount = Decimal("500.00")
    
    try:
        # Step 1: Initialize
        init_response = client.init_auth(atm_id, card_number, "12/27", "123")
        print(f"Card validated: {init_response['cardHolderName']}")
        
        # Step 2: Verify PIN
        pin_response = client.verify_pin(atm_id, card_number, pin)
        session_token = pin_response['sessionId']
        print(f"Session created: {session_token}")
        
        # Step 3: Check balance
        balance_response = client.get_balance(session_token, atm_id)
        print(f"Available balance: {balance_response['availableBalance']}")
        
        # Step 4: Withdraw
        idempotency_key = f"{atm_id}-{datetime.now().strftime('%Y%m%d%H%M%S')}"
        withdraw_response = client.withdraw(session_token, atm_id, amount, idempotency_key)
        print(f"Withdrawal successful: {withdraw_response['transactionId']}")
        print(f"Balance after: {withdraw_response['balanceAfter']}")
        
        # Step 5: End session
        client.end_session(session_token, atm_id)
        print("Session ended")
        
    except requests.exceptions.HTTPError as e:
        print(f"HTTP Error: {e.response.status_code}")
        print(f"Response: {e.response.json()}")
    except Exception as e:
        print(f"Error: {str(e)}")

if __name__ == "__main__":
    main()
```

### Node.js (TypeScript)

```typescript
import axios, { AxiosInstance } from 'axios';

interface AuthInitRequest {
  atmId: string;
  cardNumber: string;
  expiry: string;
  cvv: string;
}

interface AuthInitResponse {
  cardHolderName: string;
  accountType: string;
  accountNumber: string;
  cardNumber: string;
  expiryDate: string;
  cardStatus: string;
  cardType: string;
  status: string;
}

interface PinVerificationResponse {
  sessionId: string;
  expiresIn: number;
  accountId: string;
}

interface WithdrawResponse {
  transactionId: string;
  status: string;
  amount: number;
  balanceAfter: number;
  message: string;
}

class AtmApiClient {
  private client: AxiosInstance;
  
  constructor(baseURL: string = 'https://api.bankingsystem.com') {
    this.client = axios.create({
      baseURL,
      headers: {
        'Content-Type': 'application/json'
      }
    });
  }
  
  async initAuth(request: AuthInitRequest): Promise<AuthInitResponse> {
    const response = await this.client.post('/atm/auth/init', request);
    return response.data;
  }
  
  async verifyPin(atmId: string, cardNumber: string, pin: string): Promise<PinVerificationResponse> {
    const response = await this.client.post('/atm/auth/pin', {
      atmId,
      cardNumber,
      pin
    });
    return response.data;
  }
  
  async withdraw(sessionToken: string, atmId: string, amount: number, idempotencyKey: string): Promise<WithdrawResponse> {
    const response = await this.client.post('/atm/withdraw', {
      sessionToken,
      atmId,
      amount
    }, {
      headers: {
        'Idempotency-Key': idempotencyKey
      }
    });
    return response.data;
  }
  
  async getBalance(sessionToken: string, atmId: string) {
    const response = await this.client.get('/atm/balance', {
      params: {
        sessionToken,
        atmId
      }
    });
    return response.data;
  }
  
  async endSession(sessionToken: string, atmId: string) {
    const response = await this.client.post('/atm/session/end', {
      sessionToken,
      atmId
    });
    return response.data;
  }
}

// Usage Example
async function main() {
  const client = new AtmApiClient();
  
  const atmId = 'ATM-001';
  const cardNumber = '4532123456789012';
  const pin = '1234';
  const amount = 500.00;
  
  try {
    // Step 1: Initialize
    const initResponse = await client.initAuth({
      atmId,
      cardNumber,
      expiry: '12/27',
      cvv: '123'
    });
    console.log(`Card validated: ${initResponse.cardHolderName}`);
    
    // Step 2: Verify PIN
    const pinResponse = await client.verifyPin(atmId, cardNumber, pin);
    const sessionToken = pinResponse.sessionId;
    console.log(`Session created: ${sessionToken}`);
    
    // Step 3: Check balance
    const balance = await client.getBalance(sessionToken, atmId);
    console.log(`Available balance: ${balance.availableBalance}`);
    
    // Step 4: Withdraw
    const idempotencyKey = `${atmId}-${Date.now()}`;
    const withdrawResponse = await client.withdraw(sessionToken, atmId, amount, idempotencyKey);
    console.log(`Withdrawal successful: ${withdrawResponse.transactionId}`);
    console.log(`Balance after: ${withdrawResponse.balanceAfter}`);
    
    // Step 5: End session
    await client.endSession(sessionToken, atmId);
    console.log('Session ended');
    
  } catch (error: any) {
    if (error.response) {
      console.error(`HTTP Error: ${error.response.status}`);
      console.error(`Response: ${JSON.stringify(error.response.data)}`);
    } else {
      console.error(`Error: ${error.message}`);
    }
  }
}

main();
```

---

## Postman Collection

### Import This Collection

```json
{
  "info": {
    "name": "ATM Banking API",
    "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
  },
  "variable": [
    {
      "key": "baseUrl",
      "value": "https://api-test.bankingsystem.com"
    },
    {
      "key": "sessionToken",
      "value": ""
    },
    {
      "key": "atmId",
      "value": "ATM-TEST-001"
    }
  ],
  "item": [
    {
      "name": "1. Initialize Auth",
      "request": {
        "method": "POST",
        "url": "{{baseUrl}}/atm/auth/init",
        "body": {
          "mode": "raw",
          "raw": "{\n  \"atmId\": \"{{atmId}}\",\n  \"cardNumber\": \"4532123456789012\",\n  \"expiry\": \"12/27\",\n  \"cvv\": \"123\"\n}"
        }
      }
    },
    {
      "name": "2. Verify PIN",
      "request": {
        "method": "POST",
        "url": "{{baseUrl}}/atm/auth/pin",
        "body": {
          "mode": "raw",
          "raw": "{\n  \"atmId\": \"{{atmId}}\",\n  \"cardNumber\": \"4532123456789012\",\n  \"pin\": \"1234\"\n}"
        }
      },
      "event": [
        {
          "listen": "test",
          "script": {
            "exec": [
              "var jsonData = pm.response.json();",
              "pm.environment.set(\"sessionToken\", jsonData.sessionId);"
            ]
          }
        }
      ]
    },
    {
      "name": "3. Get Balance",
      "request": {
        "method": "GET",
        "url": {
          "raw": "{{baseUrl}}/atm/balance?sessionToken={{sessionToken}}&atmId={{atmId}}",
          "query": [
            {"key": "sessionToken", "value": "{{sessionToken}}"},
            {"key": "atmId", "value": "{{atmId}}"}
          ]
        }
      }
    },
    {
      "name": "4. Withdraw Cash",
      "request": {
        "method": "POST",
        "url": "{{baseUrl}}/atm/withdraw",
        "header": [
          {
            "key": "Idempotency-Key",
            "value": "{{atmId}}-{{$timestamp}}"
          }
        ],
        "body": {
          "mode": "raw",
          "raw": "{\n  \"sessionToken\": \"{{sessionToken}}\",\n  \"atmId\": \"{{atmId}}\",\n  \"amount\": 500.00\n}"
        }
      }
    },
    {
      "name": "5. End Session",
      "request": {
        "method": "POST",
        "url": "{{baseUrl}}/atm/session/end",
        "body": {
          "mode": "raw",
          "raw": "{\n  \"sessionToken\": \"{{sessionToken}}\",\n  \"atmId\": \"{{atmId}}\"\n}"
        }
      }
    }
  ]
}
```

---

## Support & Contact

### Technical Support

- **Email**: api-support@bankingsystem.com
- **Documentation**: https://docs.bankingsystem.com
- **Status Page**: https://status.bankingsystem.com

### SLA

- **Uptime**: 99.9%
- **Response Time**: < 200ms (p95)
- **Support Response**: < 4 hours (business hours)

### Changelog

| Version | Date | Changes |
|---------|------|---------|
| 1.0.0 | Nov 8, 2025 | Initial release |

---

## License

© 2025 Banking System API. All rights reserved.

This API documentation is confidential and proprietary. Unauthorized distribution is prohibited.

---

**End of Document**
