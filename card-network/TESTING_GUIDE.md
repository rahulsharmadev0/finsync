# Testing Examples & Scenarios

This file contains practical examples and test scenarios for the Card Network System.

## 🧪 Prerequisites

### Install Testing Tools

```bash
# Install grpcurl (for gRPC testing)
brew install grpcurl  # macOS
# or
go install github.com/fullstorydev/grpcurl/cmd/grpcurl@latest

# Install jq (for JSON formatting)
brew install jq  # macOS
```

### Start the Service

```bash
cd card-network
mvn spring-boot:run
```

---

## 📝 Test Scenarios

### Scenario 1: Basic Health Check

```bash
# Check if service is running
curl http://localhost:8082/actuator/health | jq

# Expected output:
{
  "status": "UP",
  "components": {
    "db": { "status": "UP" },
    "redis": { "status": "UP" }
  }
}
```

### Scenario 2: List All Cards

```bash
# Get all cards in the system
curl http://localhost:8082/api/cards | jq

# Expected: Array of 5 test cards
```

### Scenario 3: Get Specific Card

```bash
# Get VISA card details
curl http://localhost:8082/api/cards/4532123456789012 | jq

# Expected output:
{
  "id": 1,
  "cardNumber": "4532123456789012",
  "cardType": "VISA",
  "expiryDate": "12/25",
  "issuerBankId": "BANK001",
  "issuerBankName": "FinSync Bank",
  "status": "ACTIVE",
  "isActive": true
}
```

### Scenario 4: List All Banks

```bash
# Get all registered banks
curl http://localhost:8082/api/banks | jq

# Expected: 3 banks (FinSync, Global, National)
```

### Scenario 5: gRPC - List Services

```bash
# List available gRPC services
grpcurl -plaintext localhost:9092 list

# Expected output:
cardnetwork.CardNetworkService
grpc.health.v1.Health
grpc.reflection.v1alpha.ServerReflection
```

### Scenario 6: gRPC - Describe Service

```bash
# Describe CardNetworkService
grpcurl -plaintext localhost:9092 describe cardnetwork.CardNetworkService

# Expected: List of 6 RPC methods
```

---

## 🎯 Functional Testing

### Test 1: Validate Valid Card

```bash
grpcurl -plaintext -d '{
  "card_number": "4532123456789012",
  "expiry_date": "12/25",
  "cvv": "123",
  "atm_id": "ATM001",
  "request_id": "TEST-001",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ValidateCard

# Expected Response:
{
  "isValid": true,
  "responseCode": "SUCCESS",
  "responseMessage": "Card validation successful",
  "cardType": "VISA",
  "issuerBankId": "BANK001",
  "requestId": "TEST-001"
}
```

### Test 2: Validate with Wrong CVV

```bash
grpcurl -plaintext -d '{
  "card_number": "4532123456789012",
  "expiry_date": "12/25",
  "cvv": "999",
  "atm_id": "ATM001",
  "request_id": "TEST-002",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ValidateCard

# Expected Response:
{
  "isValid": false,
  "responseCode": "INVALID_CVV",
  "responseMessage": "CVV validation failed",
  "cardType": "VISA",
  "issuerBankId": "BANK001",
  "requestId": "TEST-002"
}
```

### Test 3: Validate Non-Existent Card

```bash
grpcurl -plaintext -d '{
  "card_number": "9999999999999999",
  "expiry_date": "12/25",
  "cvv": "123",
  "atm_id": "ATM001",
  "request_id": "TEST-003",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ValidateCard

# Expected Response:
{
  "isValid": false,
  "responseCode": "CARD_NOT_FOUND",
  "responseMessage": "Card not found in network",
  "requestId": "TEST-003"
}
```

### Test 4: Process Withdrawal (Success)

```bash
grpcurl -plaintext -d '{
  "card_number": "4532123456789012",
  "encrypted_pin": "encrypted_pin_value",
  "amount": 100.00,
  "atm_id": "ATM001",
  "currency": "USD",
  "request_id": "TEST-004",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ProcessWithdrawal

# Expected Response:
{
  "success": true,
  "transactionId": "TXN-xxxx",
  "responseCode": "SUCCESS",
  "responseMessage": "Withdrawal approved",
  "amount": 100.0,
  "balance": 5000.0,
  "timestamp": "...",
  "requestId": "TEST-004",
  "details": {
    "bankName": "FinSync Bank",
    "transactionType": "WITHDRAWAL",
    "referenceNumber": "TXN-xxxx"
  }
}
```

### Test 5: Process Large Withdrawal (Insufficient Funds)

```bash
grpcurl -plaintext -d '{
  "card_number": "4532123456789012",
  "encrypted_pin": "encrypted_pin_value",
  "amount": 15000.00,
  "atm_id": "ATM001",
  "currency": "USD",
  "request_id": "TEST-005",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ProcessWithdrawal

# Expected Response:
{
  "success": false,
  "transactionId": "TXN-xxxx",
  "responseCode": "INSUFFICIENT_FUNDS",
  "responseMessage": "Insufficient funds in account",
  "amount": 15000.0,
  "requestId": "TEST-005"
}
```

### Test 6: Process Deposit

```bash
grpcurl -plaintext -d '{
  "card_number": "5412345678901234",
  "encrypted_pin": "encrypted_pin_value",
  "amount": 500.00,
  "atm_id": "ATM002",
  "currency": "USD",
  "request_id": "TEST-006",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ProcessDeposit

# Expected Response:
{
  "success": true,
  "transactionId": "TXN-xxxx",
  "responseCode": "SUCCESS",
  "responseMessage": "Deposit accepted",
  "amount": 500.0,
  "balance": 10000.0,
  "timestamp": "...",
  "requestId": "TEST-006",
  "details": {
    "bankName": "Global Bank",
    "transactionType": "DEPOSIT"
  }
}
```

### Test 7: Fund Transfer (Same Bank)

```bash
grpcurl -plaintext -d '{
  "sender_card_number": "4532123456789012",
  "encrypted_pin": "encrypted_pin_value",
  "recipient_account_number": "9876543210",
  "recipient_bank_id": "BANK001",
  "amount": 200.00,
  "currency": "USD",
  "atm_id": "ATM001",
  "request_id": "TEST-007",
  "timestamp": 1234567890,
  "remarks": "Payment for services"
}' localhost:9092 cardnetwork.CardNetworkService/ProcessFundTransfer

# Expected Response:
{
  "success": true,
  "transactionId": "TXN-xxxx",
  "responseCode": "SUCCESS",
  "responseMessage": "Fund transfer completed successfully",
  "amount": 200.0,
  "balance": 3000.0,
  "requestId": "TEST-007",
  "details": {
    "accountNumber": "9876543210",
    "bankName": "FinSync Bank",
    "transactionType": "FUND_TRANSFER"
  }
}
```

### Test 8: Fund Transfer (Different Banks)

```bash
grpcurl -plaintext -d '{
  "sender_card_number": "4532123456789012",
  "encrypted_pin": "encrypted_pin_value",
  "recipient_account_number": "2345678901",
  "recipient_bank_id": "BANK002",
  "amount": 300.00,
  "currency": "USD",
  "atm_id": "ATM001",
  "request_id": "TEST-008",
  "timestamp": 1234567890,
  "remarks": "Inter-bank transfer"
}' localhost:9092 cardnetwork.CardNetworkService/ProcessFundTransfer

# Expected Response:
{
  "success": true,
  "transactionId": "TXN-xxxx",
  "responseCode": "SUCCESS",
  "responseMessage": "Fund transfer completed successfully",
  "amount": 300.0,
  "balance": 3000.0,
  "requestId": "TEST-008",
  "details": {
    "accountNumber": "2345678901",
    "bankName": "Global Bank",
    "transactionType": "FUND_TRANSFER"
  }
}
```

### Test 9: Get Transaction Status

```bash
# First, note the transaction ID from previous test
# Then query its status

grpcurl -plaintext -d '{
  "transaction_id": "TXN-xxxx",
  "request_id": "TEST-009"
}' localhost:9092 cardnetwork.CardNetworkService/GetTransactionStatus

# Expected Response:
{
  "transactionId": "TXN-xxxx",
  "status": "SUCCESS",
  "responseMessage": "Transaction completed",
  "timestamp": "...",
  "details": {
    "transactionType": "WITHDRAWAL",
    "referenceNumber": "TXN-xxxx"
  }
}
```

### Test 10: Route to Issuer Bank

```bash
grpcurl -plaintext -d '{
  "card_number": "6012345678901234",
  "transaction_type": "WITHDRAWAL",
  "payload": "base64_encoded_data",
  "request_id": "TEST-010"
}' localhost:9092 cardnetwork.CardNetworkService/RouteToIssuerBank

# Expected Response:
{
  "routed": true,
  "issuerBankId": "BANK003",
  "issuerBankEndpoint": "localhost:9094",
  "responseMessage": "Successfully routed to issuer bank"
}
```

---

## 🔄 REST API Testing

### Test 11: Create New Card

```bash
curl -X POST http://localhost:8082/api/cards \
  -H "Content-Type: application/json" \
  -d '{
    "cardNumber": "4111111111111111",
    "cardType": "VISA",
    "expiryDate": "06/27",
    "cvv": "456",
    "issuerBankId": "BANK001",
    "issuerBankName": "FinSync Bank",
    "accountNumber": "1122334455",
    "cardholderName": "Test User",
    "status": "ACTIVE",
    "isActive": true
  }' | jq

# Expected: Created card with ID
```

### Test 12: Update Card Status

```bash
# First get a card ID, then update it
curl -X PUT http://localhost:8082/api/cards/1 \
  -H "Content-Type: application/json" \
  -d '{
    "cardNumber": "4532123456789012",
    "cardType": "VISA",
    "expiryDate": "12/25",
    "cvv": "123",
    "issuerBankId": "BANK001",
    "issuerBankName": "FinSync Bank",
    "accountNumber": "1234567890",
    "cardholderName": "John Doe",
    "status": "BLOCKED",
    "isActive": false
  }' | jq

# Card should now be blocked
```

### Test 13: Get Transactions by Card

```bash
curl "http://localhost:8082/api/transactions/card/4532123456789012?limit=5" | jq

# Expected: Last 5 transactions for this card
```

### Test 14: Get All Transactions

```bash
curl http://localhost:8082/api/transactions | jq

# Expected: All transactions in the system
```

### Test 15: Get Active Banks

```bash
curl http://localhost:8082/api/banks/active | jq

# Expected: 3 active banks
```

---

## 📊 Performance Testing

### Test 16: Card Validation Performance (10 requests)

```bash
# Test caching - first request hits DB, rest hit cache
for i in {1..10}; do
  echo "Request $i:"
  time grpcurl -plaintext -d '{
    "card_number": "4532123456789012",
    "expiry_date": "12/25",
    "cvv": "123",
    "atm_id": "ATM001",
    "request_id": "PERF-'$i'",
    "timestamp": 1234567890
  }' localhost:9092 cardnetwork.CardNetworkService/ValidateCard
  echo "---"
done

# First request: ~20ms (database)
# Subsequent requests: ~5ms (cache hit)
```

### Test 17: Concurrent Withdrawals

```bash
# Run 5 withdrawals concurrently
for i in {1..5}; do
  grpcurl -plaintext -d '{
    "card_number": "4532123456789012",
    "encrypted_pin": "pin",
    "amount": 50.00,
    "atm_id": "ATM001",
    "currency": "USD",
    "request_id": "CONCURRENT-'$i'",
    "timestamp": 1234567890
  }' localhost:9092 cardnetwork.CardNetworkService/ProcessWithdrawal &
done
wait

# Check if all transactions are recorded
curl http://localhost:8082/api/transactions | jq
```

---

## 🐛 Error Handling Tests

### Test 18: Invalid Card Number Format

```bash
grpcurl -plaintext -d '{
  "card_number": "invalid",
  "expiry_date": "12/25",
  "cvv": "123",
  "atm_id": "ATM001",
  "request_id": "ERROR-001",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ValidateCard

# Expected: CARD_NOT_FOUND error
```

### Test 19: Negative Amount

```bash
grpcurl -plaintext -d '{
  "card_number": "4532123456789012",
  "encrypted_pin": "pin",
  "amount": -100.00,
  "atm_id": "ATM001",
  "currency": "USD",
  "request_id": "ERROR-002",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ProcessWithdrawal

# Expected: Validation error or failure
```

### Test 20: Empty Request

```bash
grpcurl -plaintext -d '{}' \
  localhost:9092 cardnetwork.CardNetworkService/ValidateCard

# Expected: gRPC error about missing required fields
```

---

## 📈 Monitoring Tests

### Test 21: Check Metrics

```bash
# Get all available metrics
curl http://localhost:8082/actuator/metrics | jq

# Check specific metric (e.g., JVM memory)
curl http://localhost:8082/actuator/metrics/jvm.memory.used | jq
```

### Test 22: Health Check Details

```bash
curl http://localhost:8082/actuator/health | jq

# Expected: UP status for all components
{
  "status": "UP",
  "components": {
    "db": { "status": "UP", "details": {...} },
    "redis": { "status": "UP", "details": {...} }
  }
}
```

---

## 🔍 Cache Testing

### Test 23: Verify Cache Behavior

```bash
# First request (cache miss - hits database)
echo "First request (cache miss):"
time curl http://localhost:8082/api/cards/4532123456789012

# Second request (cache hit - from Redis)
echo "Second request (cache hit):"
time curl http://localhost:8082/api/cards/4532123456789012

# Notice the second is faster
```

---

## 📝 Integration Testing Script

Save this as `test_all.sh`:

```bash
#!/bin/bash

echo "🧪 Running Card Network System Tests"
echo "====================================="

BASE_URL="http://localhost:8082"
GRPC_URL="localhost:9092"

# Test 1: Health Check
echo "✓ Test 1: Health Check"
curl -s $BASE_URL/actuator/health | jq -r '.status'

# Test 2: List Cards
echo "✓ Test 2: List Cards"
curl -s $BASE_URL/api/cards | jq 'length'

# Test 3: List Banks
echo "✓ Test 3: List Banks"
curl -s $BASE_URL/api/banks | jq 'length'

# Test 4: gRPC Card Validation
echo "✓ Test 4: gRPC Card Validation"
grpcurl -plaintext -d '{
  "card_number": "4532123456789012",
  "expiry_date": "12/25",
  "cvv": "123",
  "atm_id": "ATM001",
  "request_id": "AUTO-001",
  "timestamp": 1234567890
}' $GRPC_URL cardnetwork.CardNetworkService/ValidateCard | jq -r '.responseCode'

# Test 5: gRPC Withdrawal
echo "✓ Test 5: gRPC Withdrawal"
grpcurl -plaintext -d '{
  "card_number": "4532123456789012",
  "encrypted_pin": "pin",
  "amount": 100.00,
  "atm_id": "ATM001",
  "currency": "USD",
  "request_id": "AUTO-002",
  "timestamp": 1234567890
}' $GRPC_URL cardnetwork.CardNetworkService/ProcessWithdrawal | jq -r '.responseCode'

echo ""
echo "✅ All tests completed!"
```

Run it:
```bash
chmod +x test_all.sh
./test_all.sh
```

---

## 🎯 Expected Results Summary

| Test | Expected Result | Response Time |
|------|----------------|---------------|
| Health Check | status: UP | <10ms |
| List Cards | 5 cards | <50ms |
| List Banks | 3 banks | <50ms |
| Validate Card (first) | SUCCESS | ~20ms |
| Validate Card (cached) | SUCCESS | ~5ms |
| Withdrawal (valid) | SUCCESS | ~50ms |
| Withdrawal (excess) | INSUFFICIENT_FUNDS | ~50ms |
| Deposit | SUCCESS | ~50ms |
| Fund Transfer | SUCCESS | ~100ms |
| Transaction Status | SUCCESS/PENDING | ~10ms |

---

## 📚 Additional Resources

- Use `grpcurl -plaintext localhost:9092 describe` to explore all messages
- Use `jq` to format JSON responses for better readability
- Check logs at `logs/card-network.log` for debugging
- Monitor Redis cache: `redis-cli monitor`
- Watch MySQL queries: Enable query logging in MySQL

---

## 🎉 Success Criteria

Your Card Network System is working correctly if:
- ✅ All health checks pass
- ✅ Card validation returns correct responses
- ✅ Transactions are created and tracked
- ✅ gRPC and REST APIs both work
- ✅ Cache improves performance
- ✅ Error handling works properly
- ✅ Database records transactions
- ✅ Logs show proper execution

Happy Testing! 🧪✨
