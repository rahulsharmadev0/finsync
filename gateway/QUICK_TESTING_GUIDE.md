# Banking System API - Quick Testing Guide

## Server Information
- **Base URL:** `http://localhost:8080`
- **Environment:** Local Development
- **Authentication:** None required (testing mode)

---

## 1. Customer API

### 1.1 Create Customer
**Endpoint:** `POST /api/customers`

**Request Body:**
```json
{
  "firstName": "Jane",
  "lastName": "Smith",
  "email": "jane.smith@example.com",
  "phone": "9876543210",
  "dateOfBirth": "1990-03-20",
  "gender": "MALE",
  "address": {
    "street": "456 Oak Avenue",
    "city": "Los Angeles",
    "state": "CA",
    "postalCode": "90001",
    "country": "USA"
  },
  "kycDocuments": {
    "documentType": "PASSPORT",
    "documentNumber": "P123456789"
  }
}
```

**Expected Response (201 Created):**
```json
{
  "data": {
    "customerId": "392f5492-a51f-4e9b-9f37-36151dca0b3f",
    "customerNumber": "CUST20251105278219",
    "firstName": "Jane",
    "lastName": "Smith",
    "dateOfBirth": "1990-03-20",
    "gender": "MALE",
    "email": "j***@example.com",
    "phone": "XXXXXX3210",
    "address": "456 Oak Avenue",
    "city": "Los Angeles",
    "state": "CA",
    "postalCode": "90001",
    "country": "USA",
    "kycStatus": "PENDING",
    "customerStatus": "ACTIVE",
    "createdAt": "2025-11-05T00:04:06",
    "updatedAt": "2025-11-05T00:04:06"
  },
  "metadata": {
    "requestId": "3171c532-7342-4b47-8e11-4d2e0b4d5b66",
    "timestamp": [2025, 11, 5, 0, 4, 6, 218379000],
    "version": "v1"
  }
}
```

**Note:** To create account, you need to approve KYC first:
```sql
UPDATE customer SET kyc_status='APPROVED', kyc_approved_date=NOW() WHERE customer_id='<customer_id>';
```

---

### 1.2 Get Customer by ID
**Endpoint:** `GET /api/customers/{customerId}`

**URL Example:** `GET /api/customers/392f5492-a51f-4e9b-9f37-36151dca0b3f`

**Expected Response (200 OK):**
```json
{
  "data": {
    "customerId": "392f5492-a51f-4e9b-9f37-36151dca0b3f",
    "customerNumber": "CUST20251105278219",
    "firstName": "Jane",
    "lastName": "Smith",
    "dateOfBirth": "1990-03-19",
    "gender": "MALE",
    "email": "j***@example.com",
    "phone": "XXXXXX3210",
    "kycStatus": "APPROVED",
    "kycApprovedDate": "2025-11-04T18:32:00",
    "customerStatus": "ACTIVE"
  }
}
```

---

### 1.3 Search Customer by Email
**Endpoint:** `GET /api/customers/search?email={email}`

**URL Example:** `GET /api/customers/search?email=jane.smith@example.com`

**Expected Response (200 OK):**
```json
{
  "data": [
    {
      "customerId": "392f5492-a51f-4e9b-9f37-36151dca0b3f",
      "customerNumber": "CUST20251105278219",
      "firstName": "Jane",
      "lastName": "Smith",
      "email": "j***@example.com",
      "phone": "XXXXXX3210",
      "kycStatus": "APPROVED"
    }
  ],
  "metadata": {
    "totalRecords": 1
  }
}
```

---

### 1.4 Get Customer Accounts
**Endpoint:** `GET /api/customers/{customerId}/accounts`

**URL Example:** `GET /api/customers/392f5492-a51f-4e9b-9f37-36151dca0b3f/accounts`

**Expected Response (200 OK):**
```json
{
  "data": [
    {
      "accountId": "91875c5f-2dd7-4640-81c4-85e30f6487b2",
      "accountNumber": "XXXXXXXXXXXX2554",
      "customerId": "392f5492-a51f-4e9b-9f37-36151dca0b3f",
      "accountType": "SAVINGS",
      "accountStatus": "ACTIVE",
      "balance": 10000.00,
      "availableBalance": 10000.00,
      "currency": "USD"
    }
  ],
  "metadata": {
    "totalRecords": 1
  }
}
```

---

## 2. Account API

### 2.1 Create Account
**Endpoint:** `POST /api/accounts`

**Request Body:**
```json
{
  "customerId": "392f5492-a51f-4e9b-9f37-36151dca0b3f",
  "accountType": "SAVINGS",
  "branchId": "BR001",
  "initialDeposit": 10000.00,
  "currency": "USD"
}
```

**Expected Response (201 Created):**
```json
{
  "data": {
    "accountId": "91875c5f-2dd7-4640-81c4-85e30f6487b2",
    "accountNumber": "XXXXXXXXXXXX2554",
    "customerId": "392f5492-a51f-4e9b-9f37-36151dca0b3f",
    "branchId": "BR001",
    "accountType": "SAVINGS",
    "accountStatus": "ACTIVE",
    "balance": 10000.00,
    "holdAmount": 0,
    "availableBalance": 10000.00,
    "currency": "USD",
    "openedAt": "2025-11-05T00:05:28",
    "createdAt": "2025-11-05T00:05:28",
    "updatedAt": "2025-11-05T00:05:28"
  }
}
```

**Business Rules:**
- Customer KYC must be APPROVED
- Valid account types: SAVINGS, CHECKING, CURRENT
- initialDeposit must be >= 0

---

### 2.2 Get Account by ID
**Endpoint:** `GET /api/accounts/{accountId}`

**URL Example:** `GET /api/accounts/91875c5f-2dd7-4640-81c4-85e30f6487b2`

**Expected Response (200 OK):**
```json
{
  "data": {
    "accountId": "91875c5f-2dd7-4640-81c4-85e30f6487b2",
    "accountNumber": "XXXXXXXXXXXX2554",
    "accountType": "SAVINGS",
    "accountStatus": "ACTIVE",
    "balance": 10000.00,
    "holdAmount": 0.00,
    "availableBalance": 10000.00,
    "currency": "USD"
  }
}
```

---

### 2.3 Get Accounts by Customer
**Endpoint:** `GET /api/accounts/customer/{customerId}`

**URL Example:** `GET /api/accounts/customer/392f5492-a51f-4e9b-9f37-36151dca0b3f`

**Expected Response (200 OK):**
```json
{
  "data": [
    {
      "accountId": "91875c5f-2dd7-4640-81c4-85e30f6487b2",
      "accountNumber": "XXXXXXXXXXXX2554",
      "accountType": "SAVINGS",
      "balance": 10000.00
    }
  ],
  "metadata": {
    "totalRecords": 1
  }
}
```

---

## 3. Card API

### 3.1 Issue Card
**Endpoint:** `POST /api/cards`

**Request Body:**
```json
{
  "accountId": "91875c5f-2dd7-4640-81c4-85e30f6487b2",
  "cardType": "DEBIT",
  "network": "VISA",
  "isInternationalAllowed": false,
  "twoFactorEnabled": true,
  "isVirtual": false
}
```

**For Credit Card:**
```json
{
  "accountId": "91875c5f-2dd7-4640-81c4-85e30f6487b2",
  "cardType": "CREDIT",
  "network": "MASTERCARD",
  "creditLimit": "50000.00",
  "isInternationalAllowed": true,
  "twoFactorEnabled": true,
  "isVirtual": false
}
```

**Expected Response (201 Created):**
```json
{
  "data": {
    "cardId": "7a87a562-2f59-4f61-acea-11a6e777a25f",
    "accountId": "91875c5f-2dd7-4640-81c4-85e30f6487b2",
    "maskedCardNumber": "XXXX-XXXX-XXXX-5122",
    "cardType": "DEBIT",
    "cardStatus": "PENDING_ACTIVATION",
    "network": "VISA",
    "creditLimit": 0,
    "availableCredit": 0,
    "twoFactorEnabled": true,
    "isVirtual": false,
    "isKycVerified": true,
    "isInternationalAllowed": false,
    "issuedAt": [2025, 11, 5],
    "expiryAt": [2030, 11, 5],
    "createdAt": [2025, 11, 5, 0, 8, 43, 772857000]
  }
}
```

**Business Rules:**
- Account must be ACTIVE
- Customer KYC must be APPROVED
- Maximum 5 cards per account
- Credit cards require creditLimit
- Card validity: 5 years
- Default PIN generated (check logs)

**Card Activation:**
```sql
UPDATE cards SET card_status='ACTIVE', activated_at=NOW() WHERE card_id='<card_id>';
```

---

### 3.2 Get Card by ID
**Endpoint:** `GET /api/cards/{cardId}`

**URL Example:** `GET /api/cards/7a87a562-2f59-4f61-acea-11a6e777a25f`

**Expected Response (200 OK):**
```json
{
  "data": {
    "cardId": "7a87a562-2f59-4f61-acea-11a6e777a25f",
    "accountId": "91875c5f-2dd7-4640-81c4-85e30f6487b2",
    "maskedCardNumber": "XXXX-XXXX-XXXX-5122",
    "cardType": "DEBIT",
    "cardStatus": "ACTIVE",
    "network": "VISA",
    "issuedAt": [2025, 11, 4],
    "expiryAt": [2030, 11, 4]
  }
}
```

---

### 3.3 Get Cards by Account
**Endpoint:** `GET /api/cards/account/{accountId}`

**URL Example:** `GET /api/cards/account/91875c5f-2dd7-4640-81c4-85e30f6487b2`

**Expected Response (200 OK):**
```json
{
  "data": [
    {
      "cardId": "7a87a562-2f59-4f61-acea-11a6e777a25f",
      "maskedCardNumber": "XXXX-XXXX-XXXX-5122",
      "cardType": "DEBIT",
      "cardStatus": "ACTIVE",
      "network": "VISA"
    }
  ]
}
```

---

### 3.4 Get Card Transactions
**Endpoint:** `GET /api/cards/{cardId}/transactions`

**URL Example:** `GET /api/cards/7a87a562-2f59-4f61-acea-11a6e777a25f/transactions`

**Expected Response (200 OK):**
```json
{
  "data": [
    {
      "transactionId": "TXN-6c1d2fd8-ee5e-43c7-8f00-ce2167f43c20",
      "transactionType": "WITHDRAWAL",
      "amount": 100.00,
      "transactionStatus": "COMPLETED",
      "createdAt": "2025-11-05T00:10:15"
    }
  ]
}
```

---

## 4. Transaction API

### 4.1 Get Transaction History
**Endpoint:** `GET /api/transactions?accountId={accountId}`

**URL Example:** `GET /api/transactions?accountId=91875c5f-2dd7-4640-81c4-85e30f6487b2`

**Expected Response (200 OK):**
```json
{
  "data": [
    {
      "transactionId": "TXN-6c1d2fd8-ee5e-43c7-8f00-ce2167f43c20",
      "transactionType": "WITHDRAWAL",
      "amount": 100.00,
      "senderAccountId": "91875c5f-2dd7-4640-81c4-85e30f6487b2",
      "transactionStatus": "COMPLETED",
      "balanceBefore": 10000.00,
      "balanceAfter": 9900.00,
      "createdAt": "2025-11-05T00:10:15"
    }
  ]
}
```

---

### 4.2 Get Transaction by ID
**Endpoint:** `GET /api/transactions/{transactionId}`

**URL Example:** `GET /api/transactions/TXN-6c1d2fd8-ee5e-43c7-8f00-ce2167f43c20`

**Expected Response (200 OK):**
```json
{
  "data": {
    "transactionId": "TXN-6c1d2fd8-ee5e-43c7-8f00-ce2167f43c20",
    "transactionType": "WITHDRAWAL",
    "amount": 100.00,
    "transactionStatus": "COMPLETED",
    "channelType": "ATM",
    "balanceBefore": 10000.00,
    "balanceAfter": 9900.00,
    "createdAt": "2025-11-05T00:10:15"
  }
}
```

---

## 5. ATM Authentication API

### 5.1 Initialize Authentication
**Endpoint:** `POST /atm/auth/init`

**Request Body:**
```json
{
  "atmId": "ATM-TEST-001",
  "cardNumber": "4532742391645122"
}
```

**Expected Response (200 OK):**
```json
{
  "cardHolderName": "J. Smith",
  "accountType": "SAVINGS",
  "accountNumber": "2025110504582554",
  "cardNumber": "453274******5122",
  "expiryDate": "11/04/2030",
  "cardStatus": "ACTIVE",
  "cardType": "DEBIT",
  "status": "PENDING_PIN"
}
```

**Prerequisites:**
- Card must be ACTIVE
- ATM must be ONLINE
- Card not expired

---

### 5.2 Verify PIN
**Endpoint:** `POST /atm/auth/pin`

**Request Body:**
```json
{
  "atmId": "ATM-TEST-001",
  "cardNumber": "4532742391645122",
  "pin": "6708"
}
```

**Expected Response (200 OK):**
```json
{
  "sessionId": "09296ada-956c-4fd3-b716-40ce2a75c92f",
  "expiresIn": 180,
  "accountId": "91875c5f-2dd7-4640-81c4-85e30f6487b2"
}
```

**Business Rules:**
- PIN must be 4 digits
- Maximum 3 failed attempts before card blocking
- Session expires in 180 seconds (3 minutes)

**Note:** Default PIN is generated during card issuance (check application logs)

---

### 5.3 End Session
**Endpoint:** `POST /atm/auth/session/end`

**Request Body:**
```json
{
  "sessionToken": "09296ada-956c-4fd3-b716-40ce2a75c92f",
  "atmId": "ATM-TEST-001"
}
```

**Expected Response (200 OK):**
```json
{
  "status": "SESSION_CLOSED",
  "message": "Session ended successfully"
}
```

---

## 6. ATM Transaction API

### 6.1 Get Balance
**Endpoint:** `GET /atm/balance?sessionToken={sessionToken}&atmId={atmId}`

**URL Example:** `GET /atm/balance?sessionToken=09296ada-956c-4fd3-b716-40ce2a75c92f&atmId=ATM-TEST-001`

**Expected Response (200 OK):**
```json
{
  "accountNumber": "2025110504582554",
  "accountType": "SAVINGS",
  "balance": 10000.00,
  "holdAmount": 0.00,
  "availableBalance": 10000.00,
  "currency": "USD"
}
```

---

### 6.2 Withdraw Cash
**Endpoint:** `POST /atm/withdraw`

**Headers:**
```
Content-Type: application/json
Idempotency-Key: IDM-1736088615123456789
```

**Request Body:**
```json
{
  "sessionToken": "09296ada-956c-4fd3-b716-40ce2a75c92f",
  "atmId": "ATM-TEST-001",
  "amount": 100.00
}
```

**Expected Response (200 OK):**
```json
{
  "transactionId": "TXN-6c1d2fd8-ee5e-43c7-8f00-ce2167f43c20",
  "status": "APPROVED",
  "amount": 100.00,
  "balanceAfter": 9900.00,
  "message": "Withdrawal successful"
}
```

**Business Rules:**
- Amount must be positive
- Amount must be multiple of denomination (10, 20, 50, 100)
- Sufficient balance required
- ATM must have sufficient cash
- Idempotency-Key prevents duplicate withdrawals

---

### 6.3 Deposit Cash
**Endpoint:** `POST /atm/deposit`

**Headers:**
```
Content-Type: application/json
Idempotency-Key: IDM-1736088625987654321
```

**Request Body:**
```json
{
  "sessionToken": "09296ada-956c-4fd3-b716-40ce2a75c92f",
  "atmId": "ATM-TEST-001",
  "amount": 50.00
}
```

**Expected Response (200 OK):**
```json
{
  "transactionId": "TXN-51eeee4c-a36d-4cb2-b997-7a51d05e2f5d",
  "status": "APPROVED",
  "amount": 50.00,
  "balanceAfter": 9950.00,
  "message": "Deposit successful"
}
```

**Business Rules:**
- Amount must be positive
- ATM must have deposit enabled
- Idempotency-Key prevents duplicate deposits

---

### 6.4 Transfer Funds
**Endpoint:** `POST /atm/transfer`

**Headers:**
```
Content-Type: application/json
Idempotency-Key: IDM-1736088635111222333
```

**Request Body:**
```json
{
  "sessionToken": "09296ada-956c-4fd3-b716-40ce2a75c92f",
  "atmId": "ATM-TEST-001",
  "toAccountNumber": "2025110504582999",
  "amount": 200.00,
  "remarks": "Transfer to savings"
}
```

**Expected Response (200 OK):**
```json
{
  "transactionId": "TXN-abc123def456",
  "status": "APPROVED",
  "amount": 200.00,
  "balanceAfter": 9750.00,
  "message": "Transfer successful"
}
```

---

### 6.5 Change PIN
**Endpoint:** `POST /atm/pin-change`

**Request Body:**
```json
{
  "sessionToken": "09296ada-956c-4fd3-b716-40ce2a75c92f",
  "atmId": "ATM-TEST-001",
  "oldPin": "6708",
  "newPin": "1234"
}
```

**Expected Response (200 OK):**
```json
{
  "status": "SUCCESS",
  "message": "PIN changed successfully"
}
```

**Business Rules:**
- Old PIN must be correct
- New PIN must be 4 digits
- New PIN cannot be same as old PIN
- Maximum 3 failed attempts

---

## Setup Instructions

### 1. Setup ATM in Database
```sql
INSERT INTO atm (atm_id, address, atm_type, atm_status, total_cash_capacity, current_cash_balance, cash_withdrawal_enabled, cash_deposit_enabled, balance_inquiry_enabled, pin_change_enabled, created_at) 
VALUES ('ATM-TEST-001', 'Test Location NYC', 'OFFSITE', 'ONLINE', 2000000, 500000, TRUE, TRUE, TRUE, TRUE, NOW());
```

### 2. Approve Customer KYC
```sql
UPDATE customer SET kyc_status='APPROVED', kyc_approved_date=NOW() WHERE customer_id='<customer_id>';
```

### 3. Activate Card
```sql
UPDATE cards SET card_status='ACTIVE', activated_at=NOW() WHERE card_id='<card_id>';
```

### 4. Get Card Number (for ATM operations)
```sql
SELECT card_number FROM cards WHERE card_id='<card_id>';
```

---

## Testing Flow

### Complete End-to-End Flow:

1. **Create Customer** → `POST /api/customers`
2. **Approve KYC** (SQL) → Update customer table
3. **Create Account** → `POST /api/accounts`
4. **Issue Card** → `POST /api/cards`
5. **Activate Card** (SQL) → Update cards table
6. **Setup ATM** (SQL) → Insert into atm table
7. **Init ATM Auth** → `POST /atm/auth/init`
8. **Verify PIN** → `POST /atm/auth/pin`
9. **Check Balance** → `GET /atm/balance`
10. **Withdraw Cash** → `POST /atm/withdraw`
11. **Deposit Cash** → `POST /atm/deposit`
12. **View Transactions** → `GET /api/transactions?accountId={id}`
13. **End Session** → `POST /atm/auth/session/end`

---

## Common Error Responses

### 400 Bad Request - Validation Error
```json
{
  "error": {
    "code": 400,
    "status": "INVALID_PHONE_FORMAT",
    "message": "Invalid phone number format",
    "retryable": false
  }
}
```

### 404 Not Found
```json
{
  "error": {
    "code": 404,
    "status": "CUSTOMER_NOT_FOUND",
    "message": "Customer not found",
    "retryable": false
  }
}
```

### 409 Conflict - Duplicate Entry
```json
{
  "error": {
    "code": 409,
    "status": "EMAIL_ALREADY_REGISTERED",
    "message": "Email already registered",
    "retryable": false
  }
}
```

### 500 Internal Server Error
```json
{
  "error": {
    "code": 500,
    "status": "INTERNAL_ERROR",
    "message": "An unexpected error occurred",
    "retryable": true,
    "supportContact": "support@finsync.com"
  }
}
```

---

## Tips for Testing

1. **Phone Number Format:** Must be exactly 10 digits (e.g., "9876543210")
2. **Idempotency Keys:** Use unique keys for each transaction (e.g., `IDM-${timestamp}`)
3. **Session Timeout:** ATM sessions expire in 180 seconds (3 minutes)
4. **PIN Security:** Default PIN is logged during card issuance (check application logs)
5. **Email Uniqueness:** Each customer must have a unique email
6. **Phone Uniqueness:** Each customer must have a unique phone number
7. **KYC Requirement:** Must approve KYC before creating accounts
8. **Card Activation:** Must activate card before ATM operations

---

## Database Connection Details

**MySQL:**
- Host: localhost
- Port: 3307
- Database: banking_system
- Username: root
- Password: root

**Redis:**
- Host: localhost
- Port: 6379

---

## Postman Environment Variables

Set these variables in your Postman environment:

| Variable | Value |
|----------|-------|
| `base_url` | `http://localhost:8080` |
| `customer_id` | (Set after creating customer) |
| `account_id` | (Set after creating account) |
| `card_id` | (Set after issuing card) |
| `card_number` | (Get from database) |
| `session_token` | (Set after PIN verification) |
| `atm_id` | `ATM-TEST-001` |

---

## Quick cURL Commands

### Create Customer
```bash
curl -X POST http://localhost:8080/api/customers \
  -H "Content-Type: application/json" \
  -d '{"firstName":"Jane","lastName":"Smith","email":"jane@example.com","phone":"9876543210","dateOfBirth":"1990-03-20","gender":"FEMALE","address":{"street":"123 Main St","city":"NYC","state":"NY","postalCode":"10001","country":"USA"},"kycDocuments":{"documentType":"PASSPORT","documentNumber":"P123456"}}'
```

### Create Account
```bash
curl -X POST http://localhost:8080/api/accounts \
  -H "Content-Type: application/json" \
  -d '{"customerId":"<customer_id>","accountType":"SAVINGS","branchId":"BR001","initialDeposit":10000.00,"currency":"USD"}'
```

### Issue Card
```bash
curl -X POST http://localhost:8080/api/cards \
  -H "Content-Type: application/json" \
  -d '{"accountId":"<account_id>","cardType":"DEBIT","network":"VISA"}'
```

### ATM Withdraw
```bash
curl -X POST http://localhost:8080/atm/withdraw \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: IDM-$(date +%s%N)" \
  -d '{"sessionToken":"<session_token>","atmId":"ATM-TEST-001","amount":100.00}'
```

---

**Last Updated:** November 5, 2025  
**Version:** 1.0
