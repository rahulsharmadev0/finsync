# Banking System - Production Demo Setup

This document describes the complete configuration for running a production-ready demo of the banking system with two banks (HDFC and SBI) and a Card Network.

## 🏗️ Architecture Overview

The system consists of:
- **2 Banks**: HDFC and SBI (each with isolated infrastructure)
- **1 Card Network**: Handles inter-bank card transactions
- Each component has its own MySQL database and Redis cache

## 📋 Port Configuration

### HDFC Bank
- **HTTP Server**: `http://localhost:8081`
- **gRPC Server**: `localhost:9091`
- **MySQL Database**: `localhost:3301`
- **Redis Cache**: `localhost:6301`

### SBI Bank
- **HTTP Server**: `http://localhost:8082`
- **gRPC Server**: `localhost:9092`
- **MySQL Database**: `localhost:3302`
- **Redis Cache**: `localhost:6302`

### Card Network
- **HTTP Server**: `http://localhost:8086`
- **gRPC Server**: `localhost:9096`
- **MySQL Database**: `localhost:3306`
- **Redis Cache**: `localhost:6306`

## 🚀 Quick Start

### Option 1: Start Everything (Recommended for Demo)

```bash
# Start all infrastructure (Card Network, HDFC, and SBI)
./start-all.sh

# Then in separate terminals, start each application:
# Terminal 1 - Card Network
cd card-network
mvn spring-boot:run

# Terminal 2 - HDFC Bank
cd gateway
mvn spring-boot:run -Dspring-boot.run.profiles=hdfc

# Terminal 3 - SBI Bank
cd gateway
mvn spring-boot:run -Dspring-boot.run.profiles=sbi
```

### Option 2: Start Components Individually

#### Start Card Network
```bash
cd card-network
docker-compose up -d
mvn spring-boot:run
```

#### Start HDFC Bank
```bash
cd gateway
docker-compose -f docker-compose-hdfc.yml up -d
mvn spring-boot:run -Dspring-boot.run.profiles=hdfc
```

#### Start SBI Bank
```bash
cd gateway
docker-compose -f docker-compose-sbi.yml up -d
mvn spring-boot:run -Dspring-boot.run.profiles=sbi
```

## 🛑 Stopping Services

```bash
# Stop all services at once
./stop-all.sh

# Or stop individually:
cd gateway && docker-compose -f docker-compose-hdfc.yml down
cd gateway && docker-compose -f docker-compose-sbi.yml down
cd card-network && docker-compose down
```

## 📁 Configuration Files

### Gateway (Banks)
- `application.properties` - Base configuration
- `application-hdfc.properties` - HDFC-specific settings
- `application-sbi.properties` - SBI-specific settings
- `docker-compose-hdfc.yml` - HDFC infrastructure
- `docker-compose-sbi.yml` - SBI infrastructure

### Card Network
- `application.properties` - Card Network configuration
- `docker-compose.yml` - Card Network infrastructure

## 🔍 Verifying the Setup

### Check if all containers are running:
```bash
docker ps
```

You should see:
- `hdfc_mysql` (port 3301)
- `hdfc_redis` (port 6301)
- `sbi_mysql` (port 3302)
- `sbi_redis` (port 6302)
- `card-network-mysql` (port 3306)
- `card-network-redis` (port 6306)

### Check application health:
```bash
# Card Network
curl http://localhost:8086/actuator/health

# HDFC Bank
curl http://localhost:8081/api/health

# SBI Bank
curl http://localhost:8082/api/health
```

## 🎯 Demo Scenarios

### Scenario 1: Same Bank Transfer (HDFC to HDFC)
```bash
# Create accounts and perform transfer within HDFC
curl -X POST http://localhost:8081/api/accounts/...
```

### Scenario 2: Inter-Bank Transfer (HDFC to SBI)
```bash
# Transfer from HDFC account to SBI account via Card Network
curl -X POST http://localhost:8081/api/transfers/...
```

### Scenario 3: Card Transaction
```bash
# Card transaction through Card Network
curl -X POST http://localhost:8086/api/card-transactions/...
```

## 🔧 Troubleshooting

### Port conflicts
If you encounter port conflicts, ensure no other services are using the configured ports:
```bash
lsof -i :8081  # Check HDFC HTTP port
lsof -i :8082  # Check SBI HTTP port
lsof -i :8086  # Check Card Network HTTP port
lsof -i :9091  # Check HDFC gRPC port
lsof -i :9092  # Check SBI gRPC port
lsof -i :9096  # Check Card Network gRPC port
```

### Database connection issues
Check if MySQL containers are healthy:
```bash
docker logs hdfc_mysql
docker logs sbi_mysql
docker logs card-network-mysql
```

### Redis connection issues
Check Redis containers:
```bash
docker logs hdfc_redis
docker logs sbi_redis
docker logs card-network-redis
```

### Clean restart
For a complete clean restart:
```bash
./stop-all.sh
docker system prune -f
./start-all.sh
```

## 📊 Database Schema

Each bank has its own isolated `banking_system` database with tables:
- accounts
- transactions
- customers
- cards
- etc.

The Card Network has a separate `card_network_db` database with:
- card_registry
- transaction_routing
- settlement_records
- etc.

## 🔐 Security Notes

**Development Mode**: Current configuration is for development/demo purposes.

For production deployment:
1. Change all default passwords
2. Enable SSL/TLS for HTTP endpoints
3. Configure proper JWT secrets
4. Set up network security groups
5. Enable database encryption
6. Configure proper Redis security

## 📝 Notes

- Each bank runs on a separate Spring profile (`hdfc` or `sbi`)
- All databases start fresh with schema initialization
- Redis caches are isolated per bank
- Card Network must be started first as banks connect to it
- gRPC is used for inter-service communication
- REST APIs are available for external/frontend access

## 🎓 Development Tips

### Running in IDE (IntelliJ/Eclipse)
1. Import the gateway project
2. Create run configurations with different profiles:
   - VM Options for HDFC: `-Dspring.profiles.active=hdfc`
   - VM Options for SBI: `-Dspring.profiles.active=sbi`

### Debugging
Enable debug logging by adding to application properties:
```properties
logging.level.com.finsync.bankingsystem=DEBUG
logging.level.io.grpc=DEBUG
```

### Testing gRPC endpoints
Use tools like:
- BloomRPC
- grpcurl
- Postman (with gRPC support)

Example with grpcurl:
```bash
grpcurl -plaintext localhost:9091 list
grpcurl -plaintext localhost:9092 list
grpcurl -plaintext localhost:9096 list
```

---

**Ready for Production Demo! 🎉**
