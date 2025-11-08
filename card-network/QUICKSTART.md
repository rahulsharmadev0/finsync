# Card Network System - Quick Start Guide

## 🚀 Quick Start in 5 Minutes

### Step 1: Prerequisites Check

Make sure you have installed:
```bash
java -version  # Should be Java 21+
mvn -version   # Should be Maven 3.8+
docker --version  # For easy database setup
```

### Step 2: Start Dependencies

Using Docker (Recommended):
```bash
# Start MySQL and Redis
docker-compose up -d mysql redis
```

Or manually:
```bash
# Start MySQL
brew services start mysql  # macOS
# Create database: card_network_db

# Start Redis
brew services start redis  # macOS
```

### Step 3: Build and Run

```bash
# Navigate to project directory
cd card-network

# Build the project
mvn clean install

# Run the application
mvn spring-boot:run
```

### Step 4: Verify Installation

Open browser and check:
- Health: http://localhost:8082/actuator/health
- Cards: http://localhost:8082/api/cards
- Banks: http://localhost:8082/api/banks

Expected response:
```json
{
  "status": "UP"
}
```

## 🧪 Test the Service

### Test 1: Card Validation (REST)

```bash
curl http://localhost:8082/api/cards/4532123456789012
```

Expected: Returns card details with VISA type

### Test 2: Get All Transactions

```bash
curl http://localhost:8082/api/transactions
```

Expected: Returns empty array (no transactions yet)

### Test 3: Get Active Banks

```bash
curl http://localhost:8082/api/banks/active
```

Expected: Returns 3 banks (FinSync, Global, National)

## 🎯 Using gRPC

### Install grpcurl

```bash
# macOS
brew install grpcurl

# Other platforms
go install github.com/fullstorydev/grpcurl/cmd/grpcurl@latest
```

### List Available Services

```bash
grpcurl -plaintext localhost:9092 list
```

### Validate a Card

```bash
grpcurl -plaintext -d '{
  "card_number": "4532123456789012",
  "expiry_date": "12/25",
  "cvv": "123",
  "atm_id": "ATM001",
  "request_id": "REQ123456",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ValidateCard
```

### Process a Withdrawal

```bash
grpcurl -plaintext -d '{
  "card_number": "4532123456789012",
  "encrypted_pin": "encrypted_pin_value",
  "amount": 100.00,
  "atm_id": "ATM001",
  "currency": "USD",
  "request_id": "REQ123457",
  "timestamp": 1234567890
}' localhost:9092 cardnetwork.CardNetworkService/ProcessWithdrawal
```

## 📊 Sample Test Data

The database is pre-populated with test data:

### Test Cards

1. **VISA Card**
   - Number: `4532123456789012`
   - Expiry: `12/25`
   - CVV: `123`
   - Bank: FinSync Bank

2. **Mastercard**
   - Number: `5412345678901234`
   - Expiry: `06/26`
   - CVV: `456`
   - Bank: Global Bank

3. **RuPay Card**
   - Number: `6012345678901234`
   - Expiry: `03/27`
   - CVV: `789`
   - Bank: National Bank

## 🔧 Configuration

### Change Ports

Edit `src/main/resources/application.properties`:

```properties
# REST API port
server.port=8082

# gRPC server port
grpc.server.port=9092
```

### Use Different Database

```properties
spring.datasource.url=jdbc:mysql://your-host:3306/your_database
spring.datasource.username=your_username
spring.datasource.password=your_password
```

## 🐛 Troubleshooting

### Port Already in Use

```bash
# Find process using port 8082
lsof -i :8082

# Kill the process
kill -9 <PID>
```

### Database Connection Failed

```bash
# Check MySQL is running
mysql -u root -p

# Verify database exists
SHOW DATABASES;
```

### Redis Connection Failed

```bash
# Check Redis is running
redis-cli ping
# Should return: PONG
```

### gRPC Generation Failed

```bash
# Clean and rebuild
mvn clean
mvn protobuf:compile
mvn protobuf:compile-custom
mvn install
```

## 📦 Run with Docker

### Build Image

```bash
docker build -t card-network:latest .
```

### Run Container

```bash
docker run -p 8082:8082 -p 9092:9092 \
  -e SPRING_DATASOURCE_URL=jdbc:mysql://host.docker.internal:3306/card_network_db \
  -e SPRING_DATA_REDIS_HOST=host.docker.internal \
  card-network:latest
```

### Run Complete Stack

```bash
docker-compose up -d
```

Access services:
- REST API: http://localhost:8082
- gRPC: localhost:9092
- MySQL: localhost:3307
- Redis: localhost:6380

## 🎓 Next Steps

1. **Explore the API**: Check out the REST endpoints in `README.md`
2. **Test gRPC**: Use the proto file to generate clients in your language
3. **Integrate**: Connect your ATM/Gateway service to this card network
4. **Customize**: Modify the business logic in service classes

## 📚 Additional Resources

- [gRPC Documentation](https://grpc.io/docs/)
- [Spring Boot Guide](https://spring.io/guides/gs/spring-boot/)
- [Protocol Buffers](https://developers.google.com/protocol-buffers)

## 🆘 Getting Help

Check logs for detailed error messages:
```bash
# Real-time logs
tail -f logs/card-network.log

# Or view in console
mvn spring-boot:run
```

## ✅ Success Checklist

- [ ] Java 21+ installed
- [ ] Maven installed
- [ ] MySQL running on port 3306
- [ ] Redis running on port 6379
- [ ] Application starts successfully
- [ ] Health endpoint returns UP
- [ ] Can retrieve test cards via API
- [ ] gRPC service responds to requests

Congratulations! Your Card Network System is up and running! 🎉
