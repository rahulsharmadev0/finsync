# API Testing Guide

Complete guide for testing the ATM Gateway REST APIs.

## Prerequisites

1. **Start MySQL Database**
   ```bash
   # Ensure MySQL is running on port 3306
   mysql -u root -p
   ```

2. **Create Database and Import Schema**
   ```bash
   mysql -u root -p < src/main/resources/schema.sql
   ```

3. **Start Redis**
   ```bash
   redis-server
   # Or using Docker:
   docker run -d -p 6379:6379 redis:latest
   ```

4. **Start Application**
   ```bash
   mvn spring-boot:run
   ```

## Test Scenario: Complete ATM Transaction Flow

### Step 1: Initialize Authentication

**Request:**
```bash
curl -X POST http://localhost:8080/atm/auth/init \
  -H "Content-Type: application/json" \
  -H "X-ATM-Cert-Serial: 50444FD2A1" \
  -d '{
    "atmId": "ATM1234",
    "cardNumber": "5234567890123456",
    "expiry": "12/28",
    "cvv": "123"
  }' | jq
```

**Expected Response:**
```json
{
  "cardHolderName": "R. Sharma",
  "accountType": "SAVINGS",
  "accountNumber": "78012421422",
  "cardNumber": "523456******3456",
  "expiryDate": "12/12/2028",
  "cardStatus": "ACTIVE",
  "cardType": "DEBIT",
  "status": "PENDING_PIN"
}
```

### Step 2: Verify PIN and Create Session

**Request:**
```bash
curl -X POST http://localhost:8080/atm/auth/pin \
  -H "Content-Type: application/json" \
  -H "X-ATM-Cert-Serial: 50444FD2A1" \
  -d '{
    "atmId": "ATM1234",
    "cardNumber": "5234567890123456",
    "pin": "1234"
  }' | jq
```

**Expected Response:**
```json
{
  "sessionId": "cb5b1d90-f81d-11ef-8eb1-0242ac110003",
  "expiresIn": 180,
  "accountId": "ACCT-100392"
}
```

**Save the sessionId for subsequent requests!**

### Step 3: Check Balance

**Request:**
```bash
# Replace <SESSION_ID> with actual session ID from Step 2
curl -X GET "http://localhost:8080/atm/balance?sessionToken=<SESSION_ID>&atmId=ATM1234" | jq
```

**Expected Response:**
```json
{
  "accountNumber": "78012421422",
  "accountType": "SAVINGS",
  "balance": 50000.00,
  "holdAmount": 0.00,
  "availableBalance": 50000.00,
  "currency": "INR"
}
```

### Step 4: Withdraw Cash

**Request:**
```bash
# Generate a unique idempotency key
IDEMPOTENCY_KEY=$(uuidgen)

curl -X POST http://localhost:8080/atm/withdraw \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: $IDEMPOTENCY_KEY" \
  -d '{
    "sessionToken": "<SESSION_ID>",
    "atmId": "ATM1234",
    "amount": 2000
  }' | jq
```

**Expected Response:**
```json
{
  "transactionId": "TXN-abc123...",
  "status": "APPROVED",
  "amount": 2000,
  "balanceAfter": 48000.00,
  "message": "Withdrawal successful"
}
```

### Step 5: Test Idempotency (Retry Same Request)

**Request:**
```bash
# Use the SAME idempotency key as Step 4
curl -X POST http://localhost:8080/atm/withdraw \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: $IDEMPOTENCY_KEY" \
  -d '{
    "sessionToken": "<SESSION_ID>",
    "atmId": "ATM1234",
    "amount": 2000
  }' | jq
```

**Expected Behavior:**
- Should return the SAME response as Step 4
- Should NOT deduct money again
- Transaction ID should be identical

### Step 6: Deposit Cash

**Request:**
```bash
curl -X POST http://localhost:8080/atm/deposit \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{
    "sessionToken": "<SESSION_ID>",
    "atmId": "ATM1234",
    "amount": 5000
  }' | jq
```

**Expected Response:**
```json
{
  "transactionId": "TXN-xyz789...",
  "status": "APPROVED",
  "amount": 5000,
  "balanceAfter": 53000.00,
  "message": "Deposit successful"
}
```

### Step 7: Fund Transfer

**Request:**
```bash
curl -X POST http://localhost:8080/atm/transfer \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{
    "sessionToken": "<SESSION_ID>",
    "atmId": "ATM1234",
    "toAccountNumber": "12345678901",
    "amount": 1000,
    "remarks": "Transfer via ATM"
  }' | jq
```

**Expected Response (if receiver account doesn't exist):**
```json
{
  "error": "TRANSFER_FAILED",
  "message": "Receiver account not found"
}
```

### Step 8: End Session

**Request:**
```bash
curl -X POST http://localhost:8080/atm/session/end \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{
    "sessionToken": "<SESSION_ID>",
    "atmId": "ATM1234"
  }' | jq
```

**Expected Response:**
```json
{
  "status": "SESSION_CLOSED",
  "message": "Session ended successfully"
}
```

### Step 9: Try Using Expired Session

**Request:**
```bash
# Try to check balance with closed session
curl -X GET "http://localhost:8080/atm/balance?sessionToken=<SESSION_ID>&atmId=ATM1234" | jq
```

**Expected Response:**
```json
{
  "error": "BALANCE_INQUIRY_FAILED",
  "message": "SESSION_EXPIRED"
}
```

## Error Scenarios to Test

### 1. Invalid Card Number
```bash
curl -X POST http://localhost:8080/atm/auth/init \
  -H "Content-Type: application/json" \
  -d '{
    "atmId": "ATM1234",
    "cardNumber": "9999999999999999",
    "expiry": "12/28",
    "cvv": "123"
  }' | jq
```

**Expected:** Card not found error

### 2. Invalid PIN
```bash
curl -X POST http://localhost:8080/atm/auth/pin \
  -H "Content-Type: application/json" \
  -d '{
    "atmId": "ATM1234",
    "cardNumber": "5234567890123456",
    "pin": "9999"
  }' | jq
```

**Expected:** Invalid PIN error

### 3. Insufficient Balance
```bash
# Try to withdraw more than available balance
curl -X POST http://localhost:8080/atm/withdraw \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{
    "sessionToken": "<SESSION_ID>",
    "atmId": "ATM1234",
    "amount": 100000
  }' | jq
```

**Expected:** Insufficient balance error

### 4. Session Timeout
```bash
# Wait for 3+ minutes after creating session
# Then try to perform a transaction
curl -X GET "http://localhost:8080/atm/balance?sessionToken=<OLD_SESSION>&atmId=ATM1234" | jq
```

**Expected:** SESSION_EXPIRED error

## Monitoring Redis

### View Active Sessions
```bash
redis-cli
> KEYS atm:session:*
> GET atm:session:<session-id>
```

### View Idempotency Records
```bash
redis-cli
> KEYS idempotency:*
> GET idempotency:ATM1234:<idempotency-key>
```

## Database Verification

### Check Account Balance After Transactions
```sql
SELECT account_number, balance, hold_amount 
FROM account 
WHERE account_number = '78012421422';
```

### View Transaction History
```sql
SELECT transaction_id, transaction_type, amount, 
       sender_balance_before, sender_balance_after,
       transaction_status, created_at
FROM transaction
WHERE sender_account_id = 'ACCT-100392'
ORDER BY created_at DESC
LIMIT 10;
```

### Check Failed PIN Attempts
```sql
SELECT card_number, failed_pin_attempts, card_status, blocked_at
FROM cards
WHERE card_number = '5234567890123456';
```

### View ATM Cash Balance
```sql
SELECT atm_id, current_cash_balance, total_cash_capacity, atm_status
FROM atm
WHERE atm_id = 'ATM1234';
```

## Performance Testing

### Concurrent Requests (using Apache Bench)
```bash
# Install Apache Bench
# macOS: already installed
# Ubuntu: sudo apt-get install apache2-utils

# Test balance inquiry endpoint (read-only)
ab -n 1000 -c 10 "http://localhost:8080/atm/balance?sessionToken=<SESSION>&atmId=ATM1234"
```

### Load Testing Script
```bash
#!/bin/bash
# test-load.sh

for i in {1..100}; do
  echo "Request $i"
  curl -X POST http://localhost:8080/atm/auth/init \
    -H "Content-Type: application/json" \
    -d '{
      "atmId": "ATM1234",
      "cardNumber": "5234567890123456",
      "expiry": "12/28",
      "cvv": "123"
    }' &
done

wait
echo "All requests completed"
```

## Postman Collection

Import this JSON into Postman for easier testing:

```json
{
  "info": {
    "name": "ATM Gateway API",
    "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
  },
  "item": [
    {
      "name": "1. Auth Init",
      "request": {
        "method": "POST",
        "header": [
          {
            "key": "X-ATM-Cert-Serial",
            "value": "50444FD2A1"
          }
        ],
        "body": {
          "mode": "raw",
          "raw": "{\n  \"atmId\": \"ATM1234\",\n  \"cardNumber\": \"5234567890123456\",\n  \"expiry\": \"12/28\",\n  \"cvv\": \"123\"\n}",
          "options": {
            "raw": {
              "language": "json"
            }
          }
        },
        "url": {
          "raw": "http://localhost:8080/atm/auth/init",
          "protocol": "http",
          "host": ["localhost"],
          "port": "8080",
          "path": ["atm", "auth", "init"]
        }
      }
    },
    {
      "name": "2. Verify PIN",
      "request": {
        "method": "POST",
        "header": [],
        "body": {
          "mode": "raw",
          "raw": "{\n  \"atmId\": \"ATM1234\",\n  \"cardNumber\": \"5234567890123456\",\n  \"pin\": \"1234\"\n}",
          "options": {
            "raw": {
              "language": "json"
            }
          }
        },
        "url": {
          "raw": "http://localhost:8080/atm/auth/pin",
          "protocol": "http",
          "host": ["localhost"],
          "port": "8080",
          "path": ["atm", "auth", "pin"]
        }
      }
    },
    {
      "name": "3. Get Balance",
      "request": {
        "method": "GET",
        "url": {
          "raw": "http://localhost:8080/atm/balance?sessionToken={{sessionId}}&atmId=ATM1234",
          "protocol": "http",
          "host": ["localhost"],
          "port": "8080",
          "path": ["atm", "balance"],
          "query": [
            {
              "key": "sessionToken",
              "value": "{{sessionId}}"
            },
            {
              "key": "atmId",
              "value": "ATM1234"
            }
          ]
        }
      }
    },
    {
      "name": "4. Withdraw",
      "request": {
        "method": "POST",
        "header": [
          {
            "key": "Idempotency-Key",
            "value": "{{$guid}}"
          }
        ],
        "body": {
          "mode": "raw",
          "raw": "{\n  \"sessionToken\": \"{{sessionId}}\",\n  \"atmId\": \"ATM1234\",\n  \"amount\": 2000\n}",
          "options": {
            "raw": {
              "language": "json"
            }
          }
        },
        "url": {
          "raw": "http://localhost:8080/atm/withdraw",
          "protocol": "http",
          "host": ["localhost"],
          "port": "8080",
          "path": ["atm", "withdraw"]
        }
      }
    }
  ]
}
```

## Troubleshooting

### Application won't start
- Check MySQL is running: `mysql -u root -p`
- Check Redis is running: `redis-cli ping`
- Verify database exists: `SHOW DATABASES;`
- Check port 8080 is free: `lsof -i :8080`

### Session expires immediately
- Check Redis connection
- Verify Redis TTL: `TTL atm:session:<id>`
- Check system time synchronization

### Transactions fail
- Verify account has sufficient balance
- Check transaction logs in MySQL
- Review application logs: `tail -f logs/application.log`

### Idempotency not working
- Verify Redis is storing keys: `KEYS idempotency:*`
- Check idempotency key format
- Review application logs for errors
