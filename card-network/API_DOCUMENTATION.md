# Card Network System - API Documentation

## Overview

The Card Network System provides both REST and gRPC APIs for card transaction processing and management.

## Base URLs

- **REST API**: `http://localhost:8082`
- **gRPC Server**: `localhost:9092`

## Authentication

REST endpoints require basic authentication:
- Username: `admin`
- Password: `admin123`

## REST API Endpoints

### 1. Card Management

#### Get All Cards
```http
GET /api/cards
```

**Response:**
```json
[
  {
    "id": 1,
    "cardNumber": "4532123456789012",
    "cardType": "VISA",
    "expiryDate": "12/25",
    "cvv": "123",
    "issuerBankId": "BANK001",
    "issuerBankName": "FinSync Bank",
    "accountNumber": "1234567890",
    "cardholderName": "John Doe",
    "status": "ACTIVE",
    "isActive": true,
    "createdAt": "2024-01-01T00:00:00",
    "updatedAt": "2024-01-01T00:00:00"
  }
]
```

#### Get Card by Number
```http
GET /api/cards/{cardNumber}
```

**Parameters:**
- `cardNumber` (path): Card number (e.g., 4532123456789012)

**Response:** Single card object

#### Get Cards by Bank
```http
GET /api/cards/bank/{bankId}
```

**Parameters:**
- `bankId` (path): Bank identifier (e.g., BANK001)

**Response:** Array of cards for specified bank

#### Create Card
```http
POST /api/cards
Content-Type: application/json
```

**Request Body:**
```json
{
  "cardNumber": "4532987654321098",
  "cardType": "VISA",
  "expiryDate": "09/26",
  "cvv": "321",
  "issuerBankId": "BANK001",
  "issuerBankName": "FinSync Bank",
  "accountNumber": "9876543210",
  "cardholderName": "Jane Smith",
  "status": "ACTIVE",
  "isActive": true
}
```

**Response:** Created card object with ID

#### Update Card
```http
PUT /api/cards/{id}
Content-Type: application/json
```

**Parameters:**
- `id` (path): Card ID

**Request Body:** Updated card object

**Response:** Updated card object

#### Delete Card
```http
DELETE /api/cards/{id}
```

**Parameters:**
- `id` (path): Card ID

**Response:** 204 No Content

### 2. Transaction Management

#### Get All Transactions
```http
GET /api/transactions
```

**Response:** Array of all transactions

#### Get Transaction by ID
```http
GET /api/transactions/{transactionId}
```

**Parameters:**
- `transactionId` (path): Transaction ID

**Response:**
```json
{
  "id": 1,
  "transactionId": "TXN123456789",
  "requestId": "REQ123456",
  "cardNumber": "4532123456789012",
  "transactionType": "WITHDRAWAL",
  "amount": 100.00,
  "currency": "USD",
  "atmId": "ATM001",
  "issuerBankId": "BANK001",
  "status": "SUCCESS",
  "responseCode": "SUCCESS",
  "responseMessage": "Transaction successful",
  "createdAt": "2024-01-01T10:30:00",
  "updatedAt": "2024-01-01T10:30:05"
}
```

#### Get Transactions by Card
```http
GET /api/transactions/card/{cardNumber}?limit=10
```

**Parameters:**
- `cardNumber` (path): Card number
- `limit` (query, optional): Number of transactions to return (default: 10)

**Response:** Array of transactions for the card

#### Get Transactions by ATM
```http
GET /api/transactions/atm/{atmId}?from=2024-01-01T00:00:00
```

**Parameters:**
- `atmId` (path): ATM identifier
- `from` (query, optional): Start date for transactions

**Response:** Array of transactions from the ATM

### 3. Bank Management

#### Get All Banks
```http
GET /api/banks
```

**Response:** Array of all registered banks

#### Get Active Banks
```http
GET /api/banks/active
```

**Response:**
```json
[
  {
    "id": 1,
    "bankId": "BANK001",
    "bankName": "FinSync Bank",
    "bankCode": "FSB",
    "grpcEndpoint": "localhost:9091",
    "restEndpoint": "http://localhost:8081",
    "isActive": true,
    "country": "USA",
    "supportedCardTypes": "VISA,MASTERCARD,RUPAY",
    "createdAt": "2024-01-01T00:00:00",
    "updatedAt": "2024-01-01T00:00:00"
  }
]
```

#### Get Bank by ID
```http
GET /api/banks/{bankId}
```

**Parameters:**
- `bankId` (path): Bank identifier

**Response:** Single bank object

#### Get Bank by Code
```http
GET /api/banks/code/{bankCode}
```

**Parameters:**
- `bankCode` (path): Bank code (e.g., FSB)

**Response:** Single bank object

#### Create Bank
```http
POST /api/banks
Content-Type: application/json
```

**Request Body:**
```json
{
  "bankId": "BANK004",
  "bankName": "International Bank",
  "bankCode": "IBK",
  "grpcEndpoint": "localhost:9095",
  "restEndpoint": "http://localhost:8085",
  "isActive": true,
  "country": "USA",
  "supportedCardTypes": "VISA,MASTERCARD"
}
```

**Response:** Created bank object with ID

#### Update Bank
```http
PUT /api/banks/{id}
Content-Type: application/json
```

**Parameters:**
- `id` (path): Bank ID

**Request Body:** Updated bank object

**Response:** Updated bank object

#### Delete Bank
```http
DELETE /api/banks/{id}
```

**Parameters:**
- `id` (path): Bank ID

**Response:** 204 No Content

### 4. Health & Monitoring

#### Health Check
```http
GET /actuator/health
```

**Response:**
```json
{
  "status": "UP",
  "components": {
    "db": {
      "status": "UP"
    },
    "redis": {
      "status": "UP"
    }
  }
}
```

#### Metrics
```http
GET /actuator/metrics
```

**Response:** Available metrics list

#### Specific Metric
```http
GET /actuator/metrics/{metricName}
```

**Response:** Detailed metric information

## gRPC API

### Service Definition

```protobuf
service CardNetworkService {
  rpc ValidateCard(CardValidationRequest) returns (CardValidationResponse);
  rpc ProcessWithdrawal(WithdrawalRequest) returns (TransactionResponse);
  rpc ProcessDeposit(DepositRequest) returns (TransactionResponse);
  rpc ProcessFundTransfer(FundTransferRequest) returns (TransactionResponse);
  rpc GetTransactionStatus(TransactionStatusRequest) returns (TransactionStatusResponse);
  rpc RouteToIssuerBank(RoutingRequest) returns (RoutingResponse);
}
```

### 1. ValidateCard

**Request:**
```json
{
  "card_number": "4532123456789012",
  "expiry_date": "12/25",
  "cvv": "123",
  "atm_id": "ATM001",
  "request_id": "REQ123456",
  "timestamp": 1234567890
}
```

**Response:**
```json
{
  "is_valid": true,
  "response_code": "SUCCESS",
  "response_message": "Card validation successful",
  "card_type": "VISA",
  "issuer_bank_id": "BANK001",
  "request_id": "REQ123456"
}
```

### 2. ProcessWithdrawal

**Request:**
```json
{
  "card_number": "4532123456789012",
  "encrypted_pin": "encrypted_pin_hash",
  "amount": 100.00,
  "atm_id": "ATM001",
  "currency": "USD",
  "request_id": "REQ123457",
  "timestamp": 1234567890
}
```

**Response:**
```json
{
  "success": true,
  "transaction_id": "TXN123456789",
  "response_code": "SUCCESS",
  "response_message": "Withdrawal approved",
  "amount": 100.00,
  "balance": 5000.00,
  "timestamp": 1234567895,
  "request_id": "REQ123457",
  "details": {
    "account_number": "1234567890",
    "bank_name": "FinSync Bank",
    "transaction_type": "WITHDRAWAL",
    "reference_number": "TXN123456789"
  }
}
```

### 3. ProcessDeposit

**Request:**
```json
{
  "card_number": "4532123456789012",
  "encrypted_pin": "encrypted_pin_hash",
  "amount": 500.00,
  "atm_id": "ATM001",
  "currency": "USD",
  "request_id": "REQ123458",
  "timestamp": 1234567890
}
```

**Response:**
```json
{
  "success": true,
  "transaction_id": "TXN123456790",
  "response_code": "SUCCESS",
  "response_message": "Deposit accepted",
  "amount": 500.00,
  "balance": 10000.00,
  "timestamp": 1234567895,
  "request_id": "REQ123458",
  "details": {
    "account_number": "1234567890",
    "bank_name": "FinSync Bank",
    "transaction_type": "DEPOSIT",
    "reference_number": "TXN123456790"
  }
}
```

### 4. ProcessFundTransfer

**Request:**
```json
{
  "sender_card_number": "4532123456789012",
  "encrypted_pin": "encrypted_pin_hash",
  "recipient_account_number": "9876543210",
  "recipient_bank_id": "BANK002",
  "amount": 200.00,
  "currency": "USD",
  "atm_id": "ATM001",
  "request_id": "REQ123459",
  "timestamp": 1234567890,
  "remarks": "Payment for invoice"
}
```

**Response:**
```json
{
  "success": true,
  "transaction_id": "TXN123456791",
  "response_code": "SUCCESS",
  "response_message": "Fund transfer completed successfully",
  "amount": 200.00,
  "balance": 3000.00,
  "timestamp": 1234567895,
  "request_id": "REQ123459",
  "details": {
    "account_number": "9876543210",
    "bank_name": "Global Bank",
    "transaction_type": "FUND_TRANSFER",
    "reference_number": "TXN123456791"
  }
}
```

### 5. GetTransactionStatus

**Request:**
```json
{
  "transaction_id": "TXN123456789",
  "request_id": "REQ123460"
}
```

**Response:**
```json
{
  "transaction_id": "TXN123456789",
  "status": "SUCCESS",
  "response_message": "Transaction completed",
  "timestamp": 1234567895,
  "details": {
    "transaction_type": "WITHDRAWAL",
    "reference_number": "TXN123456789"
  }
}
```

### 6. RouteToIssuerBank

**Request:**
```json
{
  "card_number": "4532123456789012",
  "transaction_type": "WITHDRAWAL",
  "payload": "base64_encoded_data",
  "request_id": "REQ123461"
}
```

**Response:**
```json
{
  "routed": true,
  "issuer_bank_id": "BANK001",
  "issuer_bank_endpoint": "localhost:9091",
  "response_message": "Successfully routed to issuer bank"
}
```

## Response Codes

### Success Codes
- `SUCCESS` - Operation completed successfully

### Error Codes
- `CARD_NOT_FOUND` - Card not found in network
- `CARD_INACTIVE` - Card is not active
- `CARD_EXPIRED` - Card has expired
- `INVALID_CVV` - CVV validation failed
- `INVALID_EXPIRY` - Expiry date mismatch
- `INSUFFICIENT_FUNDS` - Insufficient balance
- `BANK_NOT_FOUND` - Issuer bank not available
- `ROUTING_ERROR` - Error routing to bank
- `TRANSFER_FAILED` - Fund transfer failed
- `TIMEOUT` - Transaction timeout

## Transaction Statuses

- `PENDING` - Transaction initiated
- `SUCCESS` - Transaction completed
- `FAILED` - Transaction failed
- `REVERSED` - Transaction reversed
- `TIMEOUT` - Transaction timed out
- `DECLINED` - Transaction declined

## Card Types

- `VISA`
- `MASTERCARD`
- `RUPAY`

## Testing with cURL

### Validate Card (REST)
```bash
curl -u admin:admin123 \
  http://localhost:8082/api/cards/4532123456789012
```

### Create Transaction (gRPC via grpcurl)
```bash
grpcurl -plaintext -d '{
  "card_number": "4532123456789012",
  "encrypted_pin": "pin123",
  "amount": 100,
  "atm_id": "ATM001",
  "currency": "USD",
  "request_id": "REQ001",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ProcessWithdrawal
```

## Rate Limiting

- REST API: 1000 requests per minute per IP
- gRPC: No limit (controlled by issuer banks)

## Caching

Card validation responses are cached for 10 minutes to improve performance.

## Best Practices

1. Always include a unique `request_id` for traceability
2. Use encrypted PIN in production
3. Implement retry logic for timeout scenarios
4. Log all transactions for audit purposes
5. Validate card details before transaction
6. Handle all error codes appropriately

## Support

For API support, check application logs or contact the development team.
