# Card Network and Banking Gateway Integration Plan

## Overview
Integrate the Card Network gRPC services into the Banking Gateway for ATM transactions and card operations.

---

## 1. Current Architecture

### Card Network System (Port: 8082, gRPC: 9092)
- **Purpose**: Card transaction routing and processing network
- **Technology**: Spring Boot 3.5.6 + gRPC
- **Services**: 
  - ValidateCard
  - ProcessWithdrawal
  - ProcessDeposit
  - ProcessFundTransfer
  - GetTransactionStatus
  - RouteToIssuerBank

### Banking Gateway (Port: 8080)
- **Purpose**: API Gateway for banking operations
- **Technology**: Spring Boot 3.5.6 (REST only)
- **Current ATM Operations**:
  - ATM Authentication (card validation, PIN verification)
  - ATM Transactions (withdraw, deposit, transfer, balance inquiry, PIN change)

---

## 2. Integration Points

### A. Card Validation (ATM Auth)
**Current**: Gateway validates cards directly from its database
**Target**: Use Card Network's `ValidateCard` gRPC service

**Flow**:
```
ATM → Gateway (REST) → Card Network (gRPC) → Issuer Bank
```

**Use Cases**:
- Initial card validation during ATM authentication
- Card type detection (VISA, MASTERCARD, RUPAY)
- Issuer bank identification

### B. ATM Withdrawals
**Current**: Gateway processes withdrawals directly
**Target**: Route through Card Network's `ProcessWithdrawal` service

**Flow**:
```
ATM → Gateway (REST) → Card Network (gRPC) → Issuer Bank → Account Update
```

**Benefits**:
- Multi-bank support
- Network-level transaction routing
- Centralized transaction logging

### C. ATM Deposits
**Current**: Gateway processes deposits directly
**Target**: Route through Card Network's `ProcessDeposit` service

### D. Fund Transfers
**Current**: Gateway handles transfers internally
**Target**: Use Card Network's `ProcessFundTransfer` for inter-bank transfers

### E. Transaction Status Inquiry
**New Feature**: Add transaction status checking capability

---

## 3. Technical Implementation

### Phase 1: Add gRPC Client to Gateway

#### Step 1.1: Update Gateway POM.xml
```xml
<!-- Add gRPC client dependencies -->
<dependency>
    <groupId>net.devh</groupId>
    <artifactId>grpc-client-spring-boot-starter</artifactId>
    <version>3.1.0.RELEASE</version>
</dependency>
<dependency>
    <groupId>io.grpc</groupId>
    <artifactId>grpc-netty-shaded</artifactId>
    <version>1.62.2</version>
</dependency>
<dependency>
    <groupId>io.grpc</groupId>
    <artifactId>grpc-protobuf</artifactId>
    <version>1.62.2</version>
</dependency>
<dependency>
    <groupId>io.grpc</groupId>
    <artifactId>grpc-stub</artifactId>
    <version>1.62.2</version>
</dependency>
<dependency>
    <groupId>com.google.protobuf</groupId>
    <artifactId>protobuf-java</artifactId>
    <version>3.25.3</version>
</dependency>
<dependency>
    <groupId>javax.annotation</groupId>
    <artifactId>javax.annotation-api</artifactId>
    <version>1.3.2</version>
</dependency>
```

#### Step 1.2: Copy Proto File
Copy `card_network.proto` from card-network to gateway project

#### Step 1.3: Configure Protobuf Maven Plugin
Add build configuration to generate Java classes from proto

#### Step 1.4: Configure gRPC Client
Add to `application.properties`:
```properties
# Card Network gRPC Client
grpc.client.card-network.address=static://localhost:9092
grpc.client.card-network.negotiation-type=plaintext
grpc.client.card-network.enable-keep-alive=true
grpc.client.card-network.keep-alive-time=30s
grpc.client.card-network.keep-alive-timeout=10s
```

### Phase 2: Create Card Network Client Service

#### Step 2.1: Create CardNetworkClient Service
```java
@Service
public class CardNetworkClient {
    @GrpcClient("card-network")
    private CardNetworkServiceGrpc.CardNetworkServiceBlockingStub cardNetworkStub;
    
    // Methods for each gRPC operation
}
```

### Phase 3: Refactor ATM Services

#### Step 3.1: Update AtmAuthService
- Replace direct card validation with `CardNetworkClient.validateCard()`
- Keep session management logic in gateway
- Add card network response caching

#### Step 3.2: Update AtmTransactionService
- Route withdrawals through Card Network
- Route deposits through Card Network
- Route transfers through Card Network
- Keep idempotency logic in gateway
- Keep balance inquiry as direct operation

### Phase 4: Add New Features

#### Step 4.1: Transaction Status Endpoint
```java
@GetMapping("/atm/transaction/{transactionId}/status")
public ResponseEntity<TransactionStatusResponse> getStatus(@PathVariable String transactionId)
```

#### Step 4.2: Enhanced Error Handling
- Map gRPC errors to REST responses
- Add circuit breaker for Card Network calls
- Implement retry logic with exponential backoff

---

## 4. Data Flow Examples

### Withdrawal Flow with Card Network

```
1. ATM → Gateway: POST /atm/withdraw
   {
     "sessionToken": "...",
     "atmId": "ATM001",
     "amount": 100.00
   }

2. Gateway validates session (local)

3. Gateway → Card Network (gRPC): ProcessWithdrawal
   {
     "card_number": "4532123456789012",
     "encrypted_pin": "...",
     "amount": 100.00,
     "atm_id": "ATM001",
     "currency": "USD",
     "request_id": "REQ-...",
     "timestamp": 1234567890
   }

4. Card Network → Issuer Bank (Gateway): gRPC or REST
   (Routes to appropriate bank)

5. Issuer Bank (Gateway) processes:
   - Validates account
   - Checks balance
   - Updates account balance
   - Returns response

6. Card Network → Gateway: TransactionResponse
   {
     "success": true,
     "transaction_id": "TXN-...",
     "response_code": "SUCCESS",
     "amount": 100.00,
     "balance": 4900.00
   }

7. Gateway → ATM: REST Response
   {
     "transactionId": "TXN-...",
     "status": "APPROVED",
     "amount": 100.00,
     "balanceAfter": 4900.00
   }
```

### Card Validation Flow

```
1. ATM → Gateway: POST /atm/auth/init
   {
     "cardNumber": "4532123456789012",
     "atmId": "ATM001"
   }

2. Gateway → Card Network: ValidateCard (gRPC)
   {
     "card_number": "4532123456789012",
     "expiry_date": "12/25",
     "cvv": "123",
     "atm_id": "ATM001",
     "request_id": "REQ-..."
   }

3. Card Network validates:
   - Card exists in network
   - Card is active
   - Card not expired
   - Identifies issuer bank

4. Card Network → Gateway: CardValidationResponse
   {
     "is_valid": true,
     "card_type": "VISA",
     "issuer_bank_id": "BANK001",
     "response_code": "SUCCESS"
   }

5. Gateway continues with local validation:
   - Check card in local DB
   - Verify account status
   - Return masked card details

6. Gateway → ATM: REST Response
```

---

## 5. Configuration Changes

### Gateway application.properties
```properties
# Card Network Integration
grpc.client.card-network.address=static://localhost:9092
grpc.client.card-network.negotiation-type=plaintext
grpc.client.card-network.enable-keep-alive=true
grpc.client.card-network.keep-alive-time=30s
grpc.client.card-network.keep-alive-timeout=10s

# Timeout configurations
card-network.timeout.connect=5s
card-network.timeout.request=30s

# Circuit breaker for Card Network
resilience4j.circuitbreaker.instances.card-network.failure-rate-threshold=50
resilience4j.circuitbreaker.instances.card-network.wait-duration-in-open-state=10s
```

---

## 6. Testing Strategy

### Unit Tests
- Mock gRPC stubs
- Test error handling
- Test timeout scenarios

### Integration Tests
1. Start Card Network (port 9092)
2. Start Gateway (port 8080)
3. Test full ATM flows

### Test Scenarios
1. ✅ Successful card validation
2. ✅ Successful withdrawal
3. ✅ Successful deposit
4. ✅ Successful transfer
5. ❌ Invalid card
6. ❌ Insufficient balance
7. ❌ Card Network unavailable
8. ❌ Timeout scenarios
9. ⏱️ Retry with exponential backoff

---

## 7. Deployment Considerations

### Docker Compose Update
```yaml
services:
  card-network:
    build: ./card-network
    ports:
      - "8082:8082"  # REST
      - "9092:9092"  # gRPC
    networks:
      - banking-network
  
  gateway:
    build: ./gateway
    ports:
      - "8080:8080"
    depends_on:
      - card-network
    environment:
      - GRPC_CLIENT_CARD_NETWORK_ADDRESS=card-network:9092
    networks:
      - banking-network
```

### Environment Variables
- `CARD_NETWORK_GRPC_HOST`: Card Network gRPC host
- `CARD_NETWORK_GRPC_PORT`: Card Network gRPC port
- `CARD_NETWORK_TIMEOUT`: Request timeout in seconds

---

## 8. Migration Strategy

### Option A: Parallel Run (Recommended)
1. Deploy new code with feature flag
2. Route 10% traffic through Card Network
3. Monitor and compare results
4. Gradually increase to 100%
5. Remove old direct processing code

### Option B: Big Bang
1. Deploy all changes at once
2. Test thoroughly in staging
3. Have rollback plan ready

---

## 9. Monitoring & Observability

### Metrics to Track
- gRPC call success/failure rate
- Request latency (p50, p95, p99)
- Circuit breaker state
- Card validation cache hit rate
- Transaction routing distribution

### Logging
- Log all gRPC requests/responses
- Log routing decisions
- Log timeout/retry events
- Log circuit breaker state changes

---

## 10. Security Considerations

### Current State
- Both systems use basic auth for REST
- gRPC is currently plaintext

### Production Requirements
1. **mTLS for gRPC**: Enable mutual TLS between Gateway and Card Network
2. **API Keys**: Add API key validation
3. **Rate Limiting**: Implement per-client rate limits
4. **Audit Logging**: Log all card operations
5. **Encryption**: Encrypt sensitive data (PIN, CVV)

---

## 11. Implementation Timeline

### Week 1: Setup
- ✅ Add gRPC dependencies to Gateway
- ✅ Copy and configure proto files
- ✅ Generate gRPC client stubs
- ✅ Configure gRPC client connection

### Week 2: Core Integration
- ✅ Create CardNetworkClient service
- ✅ Integrate card validation
- ✅ Integrate withdrawal processing
- ✅ Integrate deposit processing

### Week 3: Advanced Features
- ✅ Integrate fund transfer
- ✅ Add transaction status endpoint
- ✅ Implement error handling
- ✅ Add circuit breaker

### Week 4: Testing & Deployment
- ✅ Unit tests
- ✅ Integration tests
- ✅ Performance testing
- ✅ Production deployment

---

## 12. Success Criteria

1. ✅ All ATM transactions route through Card Network
2. ✅ No regression in existing functionality
3. ✅ Response time < 2 seconds for 95th percentile
4. ✅ 99.9% success rate for valid transactions
5. ✅ Graceful degradation when Card Network unavailable
6. ✅ Complete audit trail of all transactions

---

## 13. Rollback Plan

If issues occur:
1. Set feature flag to disable Card Network routing
2. Revert to direct processing mode
3. Investigate and fix issues
4. Re-deploy with fixes

---

## Next Steps

1. Review and approve this integration plan
2. Set up development environment
3. Begin Phase 1 implementation
4. Schedule weekly sync meetings
5. Document all changes in code comments

