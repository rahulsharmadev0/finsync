# 🏦 Banking System - Quick Reference Card

## 🚀 Starting the System

### 1. Start All Infrastructure (One Command)
```bash
./start-all.sh
```

### 2. Start Applications (3 Separate Terminals)

**Terminal 1 - Card Network:**
```bash
cd card-network
mvn spring-boot:run
```

**Terminal 2 - HDFC Bank:**
```bash
cd gateway
mvn spring-boot:run -Dspring-boot.run.profiles=hdfc
```

**Terminal 3 - SBI Bank:**
```bash
cd gateway
mvn spring-boot:run -Dspring-boot.run.profiles=sbi
```

## 🔍 Verify Setup
```bash
./verify-setup.sh
```

## 🛑 Stop Everything
```bash
./stop-all.sh
```

## 📊 Service Endpoints

| Service | HTTP | gRPC | MySQL | Redis |
|---------|------|------|-------|-------|
| **Card Network** | 8086 | 9096 | 3306 | 6306 |
| **HDFC Bank** | 8081 | 9091 | 3301 | 6301 |
| **SBI Bank** | 8082 | 9092 | 3302 | 6302 |

## 🔗 Quick Access URLs

### Card Network
- HTTP: http://localhost:8086
- Health: http://localhost:8086/actuator/health
- gRPC: localhost:9096

### HDFC Bank
- HTTP: http://localhost:8081
- Health: http://localhost:8081/api/health
- gRPC: localhost:9091

### SBI Bank
- HTTP: http://localhost:8082
- Health: http://localhost:8082/api/health
- gRPC: localhost:9092

## 🐳 Docker Commands

### View Running Containers
```bash
docker ps
```

### View Logs
```bash
# Card Network
docker logs card-network-service -f

# HDFC Infrastructure
docker logs hdfc_mysql -f
docker logs hdfc_redis -f

# SBI Infrastructure
docker logs sbi_mysql -f
docker logs sbi_redis -f
```

### Connect to Database
```bash
# Card Network
mysql -h 127.0.0.1 -P 3306 -u root -proot card_network_db

# HDFC Bank
mysql -h 127.0.0.1 -P 3301 -u root -proot banking_system

# SBI Bank
mysql -h 127.0.0.1 -P 3302 -u root -proot banking_system
```

### Connect to Redis
```bash
# Card Network
redis-cli -h localhost -p 6306

# HDFC Bank
redis-cli -h localhost -p 6301

# SBI Bank
redis-cli -h localhost -p 6302
```

## 🧪 Testing gRPC Endpoints

### Using grpcurl
```bash
# Card Network
grpcurl -plaintext localhost:9096 list

# HDFC Bank
grpcurl -plaintext localhost:9091 list

# SBI Bank
grpcurl -plaintext localhost:9092 list
```

## 🔧 Troubleshooting

### Check Port Conflicts
```bash
lsof -i :8081  # HDFC HTTP
lsof -i :8082  # SBI HTTP
lsof -i :8086  # Card Network HTTP
```

### Clean Restart
```bash
./stop-all.sh
docker system prune -f
./start-all.sh
```

### View Application Logs
```bash
# In each terminal running the Spring Boot apps
# Logs appear in real-time
```

## 📝 Common Operations

### Create Account (HDFC)
```bash
curl -X POST http://localhost:8081/api/accounts \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": 1,
    "accountType": "SAVINGS",
    "balance": 10000
  }'
```

### Create Account (SBI)
```bash
curl -X POST http://localhost:8082/api/accounts \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": 2,
    "accountType": "SAVINGS",
    "balance": 15000
  }'
```

### Transfer (Same Bank - HDFC to HDFC)
```bash
curl -X POST http://localhost:8081/api/transfers \
  -H "Content-Type: application/json" \
  -d '{
    "fromAccountId": 1,
    "toAccountId": 2,
    "amount": 1000
  }'
```

### Transfer (Inter-Bank - HDFC to SBI)
```bash
curl -X POST http://localhost:8081/api/transfers/inter-bank \
  -H "Content-Type: application/json" \
  -d '{
    "fromAccountId": 1,
    "toAccountId": 2,
    "amount": 500
  }'
```

## 🎯 Demo Workflow

1. **Start Infrastructure**: `./start-all.sh`
2. **Wait**: ~30 seconds for containers to be healthy
3. **Verify**: `./verify-setup.sh`
4. **Start Apps**: Open 3 terminals and run the applications
5. **Test**: Use curl or Postman to test endpoints
6. **Monitor**: Watch logs in each terminal
7. **Stop**: `./stop-all.sh` when done

## ⚡ Pro Tips

- Use `./verify-setup.sh` before starting apps to ensure infrastructure is ready
- Each bank has isolated data - perfect for testing multi-bank scenarios
- Card Network must be running for inter-bank transfers
- Check application logs for detailed transaction flow
- Use different browser windows/tabs for testing different banks simultaneously

---

**Quick Start Summary:**
```bash
./start-all.sh           # Start all infrastructure
./verify-setup.sh        # Check if ready
# Then start 3 applications in separate terminals
./stop-all.sh            # Stop everything
```
