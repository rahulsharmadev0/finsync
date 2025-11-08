# Card Network System

A microservice for handling card network operations in a banking system. This service acts as the intermediary between ATMs/banks and issuer banks, similar to real-world card networks like Visa, Mastercard, and RuPay.

## 🏗️ Architecture

This microservice implements the **Card Network** layer that sits between:
- **ATM/Gateway Services** (clients)
- **Issuer Banks** (card-issuing financial institutions)

### Key Responsibilities

1. **Card Validation**: Verify card authenticity and status
2. **Transaction Routing**: Route transactions to appropriate issuer banks
3. **Withdrawal Processing**: Handle cash withdrawal requests
4. **Deposit Processing**: Process cash deposit transactions
5. **Fund Transfer**: Facilitate inter-bank fund transfers
6. **Transaction Tracking**: Monitor and log all transactions

## 🚀 Technology Stack

- **Java 21**
- **Spring Boot 3.5.6**
- **gRPC** for inter-service communication
- **MySQL** for persistent storage
- **Redis** for caching
- **Spring Security** for authentication
- **Lombok** for boilerplate reduction

## 📋 Prerequisites

- Java 21 or higher
- Maven 3.8+
- MySQL 8.0+
- Redis 6.0+

## 🛠️ Installation & Setup

### 1. Clone the Repository

```bash
cd card-network
```

### 2. Configure Database

Create a MySQL database:

```sql
CREATE DATABASE card_network_db;
```

Update `src/main/resources/application.properties` with your database credentials:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/card_network_db
spring.datasource.username=your_username
spring.datasource.password=your_password
```

### 3. Start Redis

```bash
# Using Docker
docker run -d -p 6379:6379 redis:latest

# Or using Homebrew (macOS)
brew services start redis
```

### 4. Build the Project

```bash
mvn clean install
```

### 5. Generate gRPC Classes

The protobuf Maven plugin will automatically generate gRPC classes during the build:

```bash
mvn protobuf:compile
mvn protobuf:compile-custom
```

### 6. Run the Application

```bash
mvn spring-boot:run
```

The service will start on:
- **REST API**: `http://localhost:8082`
- **gRPC Server**: `localhost:9092`

## 📡 API Endpoints

### REST Endpoints

#### Card Management
- `GET /api/cards` - Get all cards
- `GET /api/cards/{cardNumber}` - Get card by number
- `GET /api/cards/bank/{bankId}` - Get cards by bank
- `POST /api/cards` - Create new card
- `PUT /api/cards/{id}` - Update card
- `DELETE /api/cards/{id}` - Delete card

#### Transaction Management
- `GET /api/transactions` - Get all transactions
- `GET /api/transactions/{transactionId}` - Get transaction by ID
- `GET /api/transactions/card/{cardNumber}` - Get transactions by card

#### Bank Management
- `GET /api/banks` - Get all banks
- `GET /api/banks/active` - Get active banks
- `GET /api/banks/{bankId}` - Get bank by ID
- `POST /api/banks` - Create new bank
- `PUT /api/banks/{id}` - Update bank
- `DELETE /api/banks/{id}` - Delete bank

### gRPC Services

#### CardNetworkService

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

## 🔄 Transaction Flow

### 1. Card Validation Flow
```
ATM → Card Network (ValidateCard) → Verify Card Details → Response
```

### 2. Withdrawal Flow
```
ATM → Card Network (ProcessWithdrawal) → Route to Issuer Bank → Process Transaction → Response
```

### 3. Deposit Flow
```
ATM → Card Network (ProcessDeposit) → Route to Issuer Bank → Credit Account → Response
```

### 4. Fund Transfer Flow
```
ATM → Card Network (ProcessFundTransfer) → Sender Bank (Debit) → Recipient Bank (Credit) → Response
```

## 🗄️ Database Schema

### Tables

1. **cards** - Stores card information
   - card_number, card_type, expiry_date, cvv
   - issuer_bank_id, account_number, cardholder_name
   - status, is_active

2. **transactions** - Transaction history
   - transaction_id, request_id, card_number
   - transaction_type, amount, currency
   - status, response_code, response_message

3. **issuer_banks** - Registered issuer banks
   - bank_id, bank_name, bank_code
   - grpc_endpoint, rest_endpoint
   - supported_card_types, is_active

## 🧪 Testing

### Sample Card Data

The schema includes test cards:

```
Card Number: 4532123456789012
Type: VISA
Expiry: 12/25
CVV: 123
Bank: FinSync Bank (BANK001)

Card Number: 5412345678901234
Type: MASTERCARD
Expiry: 06/26
CVV: 456
Bank: Global Bank (BANK002)
```

### Testing with gRPC Client

You can use tools like [BloomRPC](https://github.com/bloomrpc/bloomrpc) or [grpcurl](https://github.com/fullstorydev/grpcurl) to test gRPC endpoints:

```bash
# Validate Card
grpcurl -plaintext -d '{
  "card_number": "4532123456789012",
  "expiry_date": "12/25",
  "cvv": "123",
  "atm_id": "ATM001",
  "request_id": "REQ123",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ValidateCard
```

### Testing REST API

```bash
# Get all cards
curl http://localhost:8082/api/cards

# Get card by number
curl http://localhost:8082/api/cards/4532123456789012

# Get all transactions
curl http://localhost:8082/api/transactions
```

## 🐳 Docker Support

### Build Docker Image

```bash
docker build -t card-network:latest .
```

### Run with Docker Compose

Create a `docker-compose.yml`:

```yaml
version: '3.8'
services:
  mysql:
    image: mysql:8.0
    environment:
      MYSQL_ROOT_PASSWORD: root
      MYSQL_DATABASE: card_network_db
    ports:
      - "3306:3306"
  
  redis:
    image: redis:latest
    ports:
      - "6379:6379"
  
  card-network:
    build: .
    ports:
      - "8082:8082"
      - "9092:9092"
    depends_on:
      - mysql
      - redis
    environment:
      SPRING_DATASOURCE_URL: jdbc:mysql://mysql:3306/card_network_db
      SPRING_DATA_REDIS_HOST: redis
```

Run:
```bash
docker-compose up -d
```

## 📊 Monitoring

The service includes Spring Boot Actuator endpoints:

- **Health Check**: `http://localhost:8082/actuator/health`
- **Metrics**: `http://localhost:8082/actuator/metrics`
- **Info**: `http://localhost:8082/actuator/info`

## 🔒 Security

- JWT-based authentication for REST APIs
- Encrypted PIN handling in gRPC calls
- Card data masking in logs
- Secure communication channels

## 📝 Logging

Logs are written to:
- Console output
- File: `logs/card-network.log`

## 🔧 Configuration

Key configuration properties in `application.properties`:

```properties
# Server Ports
server.port=8082
grpc.server.port=9092

# Database
spring.datasource.url=jdbc:mysql://localhost:3306/card_network_db

# Redis Cache
spring.data.redis.host=localhost
spring.data.redis.port=6379
spring.cache.redis.time-to-live=600000

# Logging
logging.level.com.finsync.bankingsystem.cardnetwork=DEBUG
```

## 🤝 Integration with Other Services

This service integrates with:

1. **Gateway Service** (Port 8081) - Receives ATM requests
2. **Issuer Banks** - Routes transactions to respective banks
3. **Redis** - Caches frequently accessed data
4. **MySQL** - Persists transaction and card data

## 📚 API Documentation

For detailed gRPC API documentation, refer to:
- `src/main/proto/card_network.proto`

## 🚦 Response Codes

| Code | Description |
|------|-------------|
| SUCCESS | Operation completed successfully |
| CARD_NOT_FOUND | Card not found in network |
| CARD_INACTIVE | Card is not active |
| CARD_EXPIRED | Card has expired |
| INVALID_CVV | CVV validation failed |
| INSUFFICIENT_FUNDS | Insufficient balance |
| BANK_NOT_FOUND | Issuer bank unavailable |
| ROUTING_ERROR | Error routing to bank |

## 🐛 Troubleshooting

### Common Issues

1. **Port Already in Use**
   - Change ports in `application.properties`

2. **Database Connection Error**
   - Verify MySQL is running
   - Check credentials in configuration

3. **Redis Connection Error**
   - Ensure Redis is running on port 6379

4. **gRPC Generation Failed**
   - Run `mvn clean install` to regenerate classes

## 📄 License

This project is part of the FinSync Banking System.

## 👥 Authors

- Banking System Development Team

## 📞 Support

For issues and questions, please contact the development team.
