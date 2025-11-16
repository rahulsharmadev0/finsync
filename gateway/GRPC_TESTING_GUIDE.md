# gRPC Testing Guide

## Server Details
- **URL:** `localhost:9091` (plaintext, no TLS)
- **Services:** `atm.AtmService`, `issuerbank.IssuerBankService`, `grpc.health.v1.Health`

## Prerequisites
```bash
brew install grpcurl
```

## Basic Commands

### List Services
```bash
grpcurl -plaintext localhost:9091 list
```

### Describe Service
```bash
grpcurl -plaintext localhost:9091 describe atm.AtmService
```

### Health Check
```bash
grpcurl -plaintext localhost:9091 grpc.health.v1.Health/Check
```

## ATM Service Examples

### 1. InitAuth - Initialize ATM Session
```bash
grpcurl -plaintext -d '{
  "atm_id": "ATM-BLR-001",
  "card_number": "4532123456789001",
  "expiry": "01/29",
  "cvv": "123"
}' localhost:9091 atm.AtmService/InitAuth
```

**Expected Response:**
```json
{
  "card_holder_name": "R. Sharma",
  "account_type": "SAVINGS",
  "account_number": "1001234567890",
  "card_number": "453212******9001",
  "expiry_date": "01/01/2029",
  "card_status": "ACTIVE",
  "card_type": "DEBIT",
  "status": "PENDING_PIN"
}
```

### 2. VerifyPin - Verify PIN and Get Session
```bash
grpcurl -plaintext -d '{
  "atm_id": "ATM-BLR-001",
  "card_number": "4532123456789001",
  "pin": "1234",
  "expiry": "01/29"
}' localhost:9091 atm.AtmService/VerifyPin
```

### 3. GetBalance - Check Account Balance
```bash
grpcurl -plaintext -d '{
  "session_token": "YOUR_SESSION_TOKEN",
  "atm_id": "ATM-BLR-001"
}' localhost:9091 atm.AtmService/GetBalance
```

### 4. Withdraw - Withdraw Cash
```bash
grpcurl -plaintext -d '{
  "session_token": "YOUR_SESSION_TOKEN",
  "atm_id": "ATM-BLR-001",
  "amount": 1000.00,
  "idempotency_key": "withdraw-'$(uuidgen)'"
}' localhost:9091 atm.AtmService/Withdraw
```

### 5. Deposit - Deposit Cash
```bash
grpcurl -plaintext -d '{
  "session_token": "YOUR_SESSION_TOKEN",
  "atm_id": "ATM-BLR-001",
  "amount": 5000.00,
  "idempotency_key": "deposit-'$(uuidgen)'"
}' localhost:9091 atm.AtmService/Deposit
```

### 6. Transfer - Transfer Money
```bash
grpcurl -plaintext -d '{
  "session_token": "YOUR_SESSION_TOKEN",
  "atm_id": "ATM-BLR-001",
  "recipient_account_number": "1002345678901",
  "recipient_ifsc": "FINS0000002",
  "amount": 2000.00,
  "remarks": "Test transfer",
  "idempotency_key": "transfer-'$(uuidgen)'"
}' localhost:9091 atm.AtmService/Transfer
```

### 7. ChangePin - Change Card PIN
```bash
grpcurl -plaintext -d '{
  "session_token": "YOUR_SESSION_TOKEN",
  "atm_id": "ATM-BLR-001",
  "old_pin": "1234",
  "new_pin": "5678"
}' localhost:9091 atm.AtmService/ChangePin
```

### 8. EndSession - End ATM Session
```bash
grpcurl -plaintext -d '{
  "session_token": "YOUR_SESSION_TOKEN",
  "atm_id": "ATM-BLR-001"
}' localhost:9091 atm.AtmService/EndSession
```

## Test Data

### Available ATMs
- `ATM-BLR-001` - MG Road, Bangalore (ONLINE, IFSC: FINS0000001)
- `ATM-BLR-002` - Koramangala, Bangalore (ONLINE, IFSC: FINS0000001)
- `ATM-MUM-001` - Andheri West, Mumbai (ONLINE, IFSC: FINS0000002)
- `ATM-DEL-001` - Connaught Place, Delhi (ONLINE, IFSC: FINS0000007)

### Test Cards
- `4532123456789001` - VISA Debit (Account: 1001234567890, Customer: Rahul Sharma)
- `5234567890123002` - Mastercard Debit (Account: 1001234567891)
- `6011123456789003` - RuPay Debit (Account: 1002345678901)
- `4532234567890004` - VISA Debit (Account: 1003456789012)

### Test Accounts
- `1001234567890` - Rahul Sharma (Balance: ₹50,000)
- `1002345678901` - Priya Patel (Balance: ₹75,000)
- `1003456789012` - Amit Kumar (Balance: ₹120,000)

## Postman Setup

1. Create new gRPC Request
2. Set URL: `localhost:9091`
3. **Disable TLS** (important - server is plaintext)
4. Click "Connect"
5. Select service and method from left panel
6. Fill request JSON
7. Click "Invoke"

## Troubleshooting

### Error: WRONG_VERSION_NUMBER
- **Cause:** TLS is enabled but server is plaintext
- **Fix:** Disable TLS in Postman or use `-plaintext` flag in grpcurl

### Error: Connection refused
- **Cause:** Server not running
- **Fix:** Start gateway: `mvn -f gateway spring-boot:run`

### Error: bad SQL grammar / column not found
- **Cause:** Database schema out of sync
- **Fix:** Restart Docker: `cd gateway && docker compose down -v && docker compose up -d`

## Database Reset

To always load fresh schema.sql on every Docker startup:
```bash
cd gateway
docker compose down -v  # Remove volumes and containers
docker compose up -d    # Start with fresh schema
```

The docker-compose.yml is configured to NOT persist data, so schema.sql always loads fresh.
