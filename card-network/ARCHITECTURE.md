# Card Network System - Architecture Documentation

## System Overview

The Card Network System is a microservice that acts as an intermediary between ATM/Gateway services and Issuer Banks. It handles card validation, transaction routing, and processing for various banking operations.

## Architecture Diagram

```
┌─────────────┐
│   ATM/POS   │
│  Terminal   │
└──────┬──────┘
       │ gRPC/REST
       ▼
┌─────────────────────────────────────┐
│      API Gateway Service            │
│         (Port 8081)                 │
└──────────────┬──────────────────────┘
               │ gRPC
               ▼
┌─────────────────────────────────────┐
│   Card Network Service (THIS)       │
│         (Port 8082/9092)            │
│                                     │
│  ┌─────────────────────────────┐   │
│  │  Card Validation Service    │   │
│  └─────────────────────────────┘   │
│                                     │
│  ┌─────────────────────────────┐   │
│  │ Transaction Routing Service │   │
│  └─────────────────────────────┘   │
│                                     │
│  ┌─────────────────────────────┐   │
│  │   gRPC Service Impl         │   │
│  └─────────────────────────────┘   │
└──────────┬──────────────────────────┘
           │ gRPC
           ▼
     ┌──────────────┐
     │ Issuer Banks │
     │   (BANK001)  │
     │   (BANK002)  │
     │   (BANK003)  │
     └──────────────┘

     ┌──────────────┐
     │    MySQL     │
     │  (Port 3306) │
     └──────────────┘

     ┌──────────────┐
     │    Redis     │
     │  (Port 6379) │
     └──────────────┘
```

## Component Architecture

### 1. Presentation Layer

#### REST Controllers
- **CardController**: Manages card CRUD operations
- **TransactionController**: Handles transaction queries
- **IssuerBankController**: Manages bank information

### 2. Service Layer

#### gRPC Service Implementation
- **CardNetworkServiceImpl**: Main gRPC service handler
  - Validates cards
  - Processes withdrawals
  - Processes deposits
  - Handles fund transfers
  - Tracks transaction status
  - Routes to issuer banks

#### Business Services
- **CardValidationService**: Card validation logic
  - Verifies card existence
  - Checks card status
  - Validates expiry date
  - Validates CVV
  - Caches validation results

- **TransactionRoutingService**: Transaction routing logic
  - Routes to appropriate issuer bank
  - Handles withdrawal routing
  - Handles deposit routing
  - Manages fund transfer between banks
  - Simulates bank responses (for demo)

### 3. Data Access Layer

#### Repositories
- **CardRepository**: Card data access
- **TransactionRepository**: Transaction data access
- **IssuerBankRepository**: Bank data access

### 4. Domain Model

#### Entities
- **Card**: Card information
  - Card number, type, expiry
  - Issuer bank details
  - Account information
  - Status and activity flags

- **Transaction**: Transaction records
  - Transaction ID, type, status
  - Amount, currency
  - Card and bank information
  - Response codes and messages

- **IssuerBank**: Bank information
  - Bank ID, name, code
  - gRPC and REST endpoints
  - Supported card types
  - Active status

#### Enumerations
- **CardStatus**: ACTIVE, BLOCKED, EXPIRED, etc.
- **TransactionType**: WITHDRAWAL, DEPOSIT, FUND_TRANSFER
- **TransactionStatus**: PENDING, SUCCESS, FAILED, etc.

### 5. Configuration Layer

- **SecurityConfig**: Security and authentication
- **RedisConfig**: Caching configuration
- **Application Properties**: Service configuration

## Data Flow

### Card Validation Flow

```
1. ATM → gRPC ValidateCard Request
2. Card Network → Check Redis Cache
3. If not cached → Query Database
4. Validate card details (status, expiry, CVV)
5. Cache result for 10 minutes
6. Return CardValidationResponse
```

### Withdrawal Flow

```
1. ATM → gRPC ProcessWithdrawal Request
2. Card Network → Create Transaction (PENDING)
3. Validate card existence
4. Get issuer bank details
5. Route to issuer bank via gRPC
6. Issuer bank validates PIN and balance
7. Issuer bank debits account
8. Update transaction status (SUCCESS/FAILED)
9. Return TransactionResponse
```

### Deposit Flow

```
1. ATM → gRPC ProcessDeposit Request
2. Card Network → Create Transaction (PENDING)
3. Validate card existence
4. Get issuer bank details
5. Route to issuer bank via gRPC
6. Issuer bank validates account
7. Issuer bank credits account
8. Update transaction status (SUCCESS/FAILED)
9. Return TransactionResponse
```

### Fund Transfer Flow

```
1. ATM → gRPC ProcessFundTransfer Request
2. Card Network → Create Transaction (PENDING)
3. Validate sender card
4. Get sender bank details
5. Get recipient bank details
6. Route to sender bank (debit)
7. Route to recipient bank (credit)
8. Update transaction status
9. Return TransactionResponse with both bank confirmations
```

## Communication Protocols

### gRPC (Primary)
- **Port**: 9092
- **Protocol**: HTTP/2
- **Serialization**: Protocol Buffers
- **Services**: Card validation, transaction processing
- **Advantages**: Fast, type-safe, bi-directional streaming

### REST (Management)
- **Port**: 8082
- **Protocol**: HTTP/1.1
- **Serialization**: JSON
- **Endpoints**: CRUD operations for cards, transactions, banks
- **Advantages**: Easy to test, widely supported

## Database Schema

### Tables

#### cards
- Primary key: `id`
- Unique key: `card_number`
- Indexes: `card_number`, `issuer_bank_id`, `status`
- Relations: N/A (denormalized for performance)

#### transactions
- Primary key: `id`
- Unique key: `transaction_id`
- Indexes: `transaction_id`, `request_id`, `card_number`, `status`, `created_at`
- Relations: Soft relation to cards via `card_number`

#### issuer_banks
- Primary key: `id`
- Unique keys: `bank_id`, `bank_code`
- Indexes: `bank_id`, `bank_code`, `is_active`
- Relations: Referenced by cards and transactions

## Caching Strategy

### Redis Cache
- **Card Validation Results**: 10 minutes TTL
- **Active Bank List**: 10 minutes TTL
- **Cache Key Pattern**: `cardValidation:{cardNumber}_{requestId}`

### Cache Invalidation
- Automatic expiration after TTL
- Manual invalidation on card status change
- Manual invalidation on bank status change

## Security Architecture

### Authentication
- Basic Auth for REST endpoints
- JWT tokens can be integrated
- Service-to-service authentication via mTLS (future)

### Authorization
- Role-based access control (RBAC)
- Method-level security annotations
- Spring Security integration

### Data Protection
- PIN encryption in transit
- Card data masking in logs
- Secure database connections
- TLS for all external communications

## Scalability Considerations

### Horizontal Scaling
- Stateless service design
- Can run multiple instances
- Load balancing via Kubernetes or Nginx

### Vertical Scaling
- Optimized database queries
- Connection pooling
- Efficient caching strategy

### Performance Optimization
- Redis caching for frequent queries
- Database indexes on critical fields
- Async processing for non-critical operations
- Connection reuse for gRPC channels

## Monitoring & Observability

### Health Checks
- `/actuator/health` - Overall service health
- Database connectivity check
- Redis connectivity check

### Metrics
- Transaction processing time
- Success/failure rates
- Cache hit/miss ratio
- Active connections

### Logging
- Structured logging with SLF4J
- Request/response logging
- Error logging with stack traces
- Transaction audit trail

## Error Handling

### Error Categories
1. **Validation Errors**: Invalid card, expired card
2. **Business Errors**: Insufficient funds
3. **Technical Errors**: Database connection, timeout
4. **Network Errors**: Issuer bank unavailable

### Error Response Strategy
- Consistent error codes across all services
- Descriptive error messages
- Request ID for traceability
- Appropriate HTTP/gRPC status codes

## Integration Points

### Upstream Services
- **API Gateway**: Receives requests from ATMs
- **ATM Services**: Direct gRPC calls

### Downstream Services
- **Issuer Banks**: Routes transactions via gRPC
- **MySQL Database**: Data persistence
- **Redis Cache**: Performance optimization

### External Systems
- **Card Networks** (future): Visa, Mastercard APIs
- **Fraud Detection** (future): Real-time fraud checks
- **Notification Service** (future): SMS/Email alerts

## Deployment Architecture

### Containerization
- Docker container with multi-stage build
- Alpine Linux base image
- Optimized image size (~200MB)

### Orchestration
- Docker Compose for local development
- Kubernetes ready (deployment manifests available)
- Health checks and readiness probes

### Environment Configuration
- Development: Local MySQL and Redis
- Testing: In-memory H2 and embedded Redis
- Production: Cloud-based MySQL and Redis cluster

## Future Enhancements

1. **Real Bank Integration**: Connect to actual issuer banks
2. **Fraud Detection**: Real-time transaction monitoring
3. **EMV Support**: Chip card authentication
4. **3D Secure**: Enhanced security for online transactions
5. **Blockchain Ledger**: Immutable transaction records
6. **AI/ML Analytics**: Pattern recognition and fraud prevention
7. **Multi-currency Support**: Handle multiple currencies
8. **Real-time Notifications**: Push notifications for transactions

## Technology Choices Rationale

### Why gRPC?
- High performance with HTTP/2
- Strong typing with Protocol Buffers
- Built-in load balancing and health checking
- Ideal for microservice communication

### Why Spring Boot?
- Rapid development with auto-configuration
- Rich ecosystem of libraries
- Production-ready features (Actuator)
- Easy testing and maintenance

### Why MySQL?
- ACID compliance for financial transactions
- Strong consistency guarantees
- Mature and reliable
- Good performance for transactional workloads

### Why Redis?
- Fast in-memory caching
- Reduces database load
- TTL support for auto-expiration
- Simple key-value operations

## Development Guidelines

### Code Organization
```
com.finsync.bankingsystem.cardnetwork
├── CardNetworkApplication.java
├── config/
│   ├── SecurityConfig.java
│   └── RedisConfig.java
├── controller/
│   ├── CardController.java
│   ├── TransactionController.java
│   └── IssuerBankController.java
├── service/
│   ├── CardNetworkServiceImpl.java
│   ├── CardValidationService.java
│   └── TransactionRoutingService.java
├── repository/
│   ├── CardRepository.java
│   ├── TransactionRepository.java
│   └── IssuerBankRepository.java
├── model/
│   ├── Card.java
│   ├── Transaction.java
│   ├── IssuerBank.java
│   └── enums/
└── grpc/
    └── (Generated from proto files)
```

### Testing Strategy
- Unit tests with Mockito
- Integration tests with TestContainers
- gRPC testing with gRPC testing framework
- Load testing with JMeter or Gatling

## Conclusion

The Card Network System is designed to be scalable, maintainable, and production-ready. It follows microservice best practices and provides a solid foundation for building a complete banking ecosystem.
