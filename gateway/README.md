# Bank System API Gateway

A production-grade ATM Gateway REST API implementation based on the ATM-Flow.md design specification.

## Architecture Overview

This project implements a secure ATM ↔ CBS (Core Banking System) communication gateway with:

- **Spring Boot 3.5.6** - Latest Spring Boot framework
- **Spring JDBC** - Direct JDBC without JPA/Hibernate
- **Redis** - Session and idempotency management
- **MySQL** - Core banking data storage
- **mTLS Support** - Mutual TLS for secure ATM communication (configurable)

## Key Features

### 1. **Session Management**
- Redis-based ATM session storage
- 3-minute session timeout
- TLS session binding
- Session validation on every request

### 2. **Idempotency Support**
- Prevents duplicate transaction processing
- 24-hour idempotency key retention
- Cached response replay for duplicate requests

### 3. **Transaction Safety**
- Atomic database operations with Spring @Transactional
- Balance verification before withdrawal/transfer
- ATM cash balance tracking
- Comprehensive transaction logging

### 4. **Security**
- Card validation (status, expiry, fraud checks)
- PIN verification (HSM-ready architecture)
- Account status validation
- Failed PIN attempt tracking (auto-block after 3 attempts)

## REST API Endpoints

### Authentication Flow

#### 1. Initialize Authentication
```http
POST /atm/auth/init
Headers:
  X-ATM-Cert-Serial: <certificate-serial>
  Content-Type: application/json

Request Body:
{
  "atmId": "ATM1234",
  "cardNumber": "5234567890123456",
  "expiry": "12/28",
  "cvv": "123"
}

Response:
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

#### 2. Verify PIN & Create Session
```http
POST /atm/auth/pin
Headers:
  X-ATM-Cert-Serial: <certificate-serial>
  Content-Type: application/json

Request Body:
{
  "atmId": "ATM1234",
  "cardNumber": "5234567890123456",
  "pin": "1234"
}

Response:
{
  "sessionId": "cb5b1d90-f81d-11ef-8eb1-0242ac110003",
  "expiresIn": 180,
  "accountId": "ACCT-100392"
}
```

### Transaction Operations

#### 3. Cash Withdrawal
```http
POST /atm/withdraw
Headers:
  Idempotency-Key: 6f5d0c88-4a4c-43ec-94f0-af6e4a51d7c5
  Content-Type: application/json

Request Body:
{
  "sessionToken": "cb5b1d90-f81d-11ef-8eb1-0242ac110003",
  "atmId": "ATM1234",
  "amount": 2000
}

Response:
{
  "transactionId": "TXN-abc123",
  "status": "APPROVED",
  "amount": 2000,
  "balanceAfter": 48000.00,
  "message": "Withdrawal successful"
}
```

#### 4. Cash Deposit
```http
POST /atm/deposit
Headers:
  Idempotency-Key: <unique-uuid>
  Content-Type: application/json

Request Body:
{
  "sessionToken": "cb5b1d90-f81d-11ef-8eb1-0242ac110003",
  "atmId": "ATM1234",
  "amount": 5000
}
```

#### 5. Fund Transfer
```http
POST /atm/transfer
Headers:
  Idempotency-Key: <unique-uuid>
  Content-Type: application/json

Request Body:
{
  "sessionToken": "cb5b1d90-f81d-11ef-8eb1-0242ac110003",
  "atmId": "ATM1234",
  "toAccountNumber": "12345678901",
  "amount": 1000,
  "remarks": "Transfer to friend"
}
```

#### 6. Balance Inquiry
```http
GET /atm/balance?sessionToken=<session-id>&atmId=ATM1234

Response:
{
  "accountNumber": "78012421422",
  "accountType": "SAVINGS",
  "balance": 50000.00,
  "holdAmount": 0.00,
  "availableBalance": 50000.00,
  "currency": "INR"
}
```

#### 7. End Session
```http
POST /atm/session/end
Headers:
  Content-Type: application/json

Request Body:
{
  "sessionToken": "cb5b1d90-f81d-11ef-8eb1-0242ac110003",
  "atmId": "ATM1234"
}

Response:
{
  "status": "SESSION_CLOSED",
  "message": "Session ended successfully"
}
```

## Setup Instructions

### Prerequisites
- Java 21
- MySQL 8.0+
- Redis 6.0+
- Maven 3.8+

### Database Setup

1. Create MySQL database:
```sql
CREATE DATABASE banking_system;
```

2. Run the schema:
```bash
mysql -u root -p banking_system < src/main/resources/schema.sql
```

### Redis Setup

Start Redis server:
```bash
redis-server
```

Or using Docker:
```bash
docker run -d -p 6379:6379 redis:latest
```

### Application Configuration

Update `application.properties` with your database credentials:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/banking_system
spring.datasource.username=your_username
spring.datasource.password=your_password

spring.data.redis.host=localhost
spring.data.redis.port=6379
```

### Build & Run

```bash
# Build the project
mvn clean package

# Run the application
mvn spring-boot:run
```

The API will be available at `http://localhost:8080`

## Testing

### Using cURL

1. Initialize authentication:
```bash
curl -X POST http://localhost:8080/atm/auth/init \
  -H "Content-Type: application/json" \
  -H "X-ATM-Cert-Serial: 50444FD2A1" \
  -d '{
    "atmId": "ATM1234",
    "cardNumber": "5234567890123456",
    "expiry": "12/28",
    "cvv": "123"
  }'
```

2. Verify PIN:
```bash
curl -X POST http://localhost:8080/atm/auth/pin \
  -H "Content-Type: application/json" \
  -H "X-ATM-Cert-Serial: 50444FD2A1" \
  -d '{
    "atmId": "ATM1234",
    "cardNumber": "5234567890123456",
    "pin": "1234"
  }'
```

3. Withdraw cash (replace <SESSION_ID> with actual session ID from step 2):
```bash
curl -X POST http://localhost:8080/atm/withdraw \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{
    "sessionToken": "<SESSION_ID>",
    "atmId": "ATM1234",
    "amount": 2000
  }'
```

## Project Structure

```
src/
├── main/
│   ├── java/com/finsync/bankingsystem/gateway/
│   │   ├── config/                  # Configuration classes
│   │   │   ├── DataConfig.java      # JDBC & ObjectMapper config
│   │   │   ├── RedisConfig.java     # Redis configuration
│   │   │   └── SecurityConfig.java  # Security configuration
│   │   ├── controller/              # REST Controllers
│   │   │   ├── AtmAuthController.java
│   │   │   └── AtmTransactionController.java
│   │   ├── domain/
│   │   │   ├── model/              # Entity models
│   │   │   │   ├── Account.java
│   │   │   │   ├── Atm.java
│   │   │   │   ├── AtmSession.java
│   │   │   │   ├── Card.java
│   │   │   │   ├── Customer.java
│   │   │   │   ├── IdempotencyRecord.java
│   │   │   │   └── Transaction.java
│   │   │   └── repository/         # Spring Data JDBC repositories
│   │   │       ├── AccountRepository.java
│   │   │       ├── AtmRepository.java
│   │   │       ├── CardRepository.java
│   │   │       ├── CustomerRepository.java
│   │   │       └── TransactionRepository.java
│   │   ├── dto/                    # Request/Response DTOs
│   │   ├── repository/             # Custom Redis repositories
│   │   │   ├── AtmSessionRepository.java
│   │   │   └── IdempotencyRepository.java
│   │   └── service/                # Business logic
│   │       ├── AtmAuthService.java
│   │       └── AtmTransactionService.java
│   └── resources/
│       ├── application.properties  # Application configuration
│       └── schema.sql             # Database schema
```

## Design Decisions

### Why Spring JDBC over JPA?

1. **Direct Control**: Explicit SQL queries for critical banking operations
2. **Performance**: No overhead of ORM abstraction layer
3. **Transparency**: Clear understanding of database operations
4. **Simplicity**: Simpler for this use case

### Session Management

- **Redis** for fast session lookups
- **3-minute TTL** as per ATM-Flow.md specification
- **Automatic expiration** using Redis TTL
- **Session validation** on every request

### Idempotency

- **24-hour retention** for duplicate detection
- **Cached responses** to avoid reprocessing
- **ATM ID scoping** prevents cross-ATM replay attacks

### Transaction Safety

- **Spring @Transactional** for ACID compliance
- **Balance checks** before debit operations
- **Optimistic approach** - simple and effective for ATM use case

## Production Considerations

### Security Enhancements Needed

1. **Mutual TLS (mTLS)**
   - Configure client certificate authentication
   - Implement certificate pinning
   - Add OCSP/CRL validation

2. **HSM Integration**
   - Replace stub PIN validation with HSM calls
   - Encrypt sensitive data at rest
   - Key rotation policies

3. **Rate Limiting**
   - Add request rate limiting per ATM
   - Implement velocity checks
   - Geographic anomaly detection

4. **Monitoring & Alerting**
   - Transaction monitoring
   - Failed authentication tracking
   - ATM health monitoring
   - Fraud detection integration

### Performance Optimizations

1. **Connection Pooling** (already configured)
2. **Redis Clustering** for high availability
3. **Database Read Replicas** for balance inquiries
4. **Caching Strategy** for reference data

## License

Proprietary - FinSync Banking System

## Contact

For support or questions, contact the development team.
