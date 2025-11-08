# Integration Guide: Card Network ↔ Gateway

This guide explains how to integrate the Card Network microservice with your existing Gateway service.

## 🔗 Integration Overview

```
ATM (ZK Frontend) → Gateway (8081) → Card Network (9092) → Issuer Banks
```

## 📋 Step-by-Step Integration

### Step 1: Add gRPC Client to Gateway

Add these dependencies to your gateway's `pom.xml`:

```xml
<!-- gRPC Client Dependencies -->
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
```

### Step 2: Copy Proto File to Gateway

Copy the proto file to your gateway project:

```bash
mkdir -p gateway/src/main/proto
cp card-network/src/main/proto/card_network.proto gateway/src/main/proto/
```

### Step 3: Add Protobuf Plugin to Gateway POM

Add this to gateway's `pom.xml`:

```xml
<build>
    <extensions>
        <extension>
            <groupId>kr.motd.maven</groupId>
            <artifactId>os-maven-plugin</artifactId>
            <version>1.7.1</version>
        </extension>
    </extensions>
    <plugins>
        <plugin>
            <groupId>org.xolstice.maven.plugins</groupId>
            <artifactId>protobuf-maven-plugin</artifactId>
            <version>0.6.1</version>
            <configuration>
                <protocArtifact>com.google.protobuf:protoc:3.25.3:exe:${os.detected.classifier}</protocArtifact>
                <pluginId>grpc-java</pluginId>
                <pluginArtifact>io.grpc:protoc-gen-grpc-java:1.62.2:exe:${os.detected.classifier}</pluginArtifact>
            </configuration>
            <executions>
                <execution>
                    <goals>
                        <goal>compile</goal>
                        <goal>compile-custom</goal>
                    </goals>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

### Step 4: Configure gRPC Client in Gateway

Add to `gateway/src/main/resources/application.properties`:

```properties
# Card Network gRPC Client Configuration
grpc.client.card-network.address=static://localhost:9092
grpc.client.card-network.negotiationType=PLAINTEXT
grpc.client.card-network.enableKeepAlive=true
grpc.client.card-network.keepAliveTime=30s
grpc.client.card-network.keepAliveTimeout=5s
```

### Step 5: Create Card Network Client Service

Create `gateway/src/main/java/com/finsync/bankingsystem/gateway/service/CardNetworkClientService.java`:

```java
package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.cardnetwork.grpc.*;
import io.grpc.StatusRuntimeException;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class CardNetworkClientService {

    @GrpcClient("card-network")
    private CardNetworkServiceGrpc.CardNetworkServiceBlockingStub cardNetworkStub;

    /**
     * Validate card with Card Network
     */
    public CardValidationResponse validateCard(String cardNumber, String expiryDate, 
                                               String cvv, String atmId, String requestId) {
        log.info("Calling Card Network - ValidateCard for ATM: {}", atmId);
        
        try {
            CardValidationRequest request = CardValidationRequest.newBuilder()
                .setCardNumber(cardNumber)
                .setExpiryDate(expiryDate)
                .setCvv(cvv)
                .setAtmId(atmId)
                .setRequestId(requestId)
                .setTimestamp(System.currentTimeMillis())
                .build();
            
            CardValidationResponse response = cardNetworkStub.validateCard(request);
            log.info("Card validation response: {}", response.getResponseCode());
            return response;
            
        } catch (StatusRuntimeException e) {
            log.error("gRPC error calling Card Network", e);
            throw new RuntimeException("Card Network unavailable", e);
        }
    }

    /**
     * Process withdrawal through Card Network
     */
    public TransactionResponse processWithdrawal(String cardNumber, String encryptedPin,
                                                 double amount, String atmId, 
                                                 String currency, String requestId) {
        log.info("Calling Card Network - ProcessWithdrawal, Amount: {}", amount);
        
        try {
            WithdrawalRequest request = WithdrawalRequest.newBuilder()
                .setCardNumber(cardNumber)
                .setEncryptedPin(encryptedPin)
                .setAmount(amount)
                .setAtmId(atmId)
                .setCurrency(currency)
                .setRequestId(requestId)
                .setTimestamp(System.currentTimeMillis())
                .build();
            
            TransactionResponse response = cardNetworkStub.processWithdrawal(request);
            log.info("Withdrawal response: {}", response.getResponseCode());
            return response;
            
        } catch (StatusRuntimeException e) {
            log.error("gRPC error processing withdrawal", e);
            throw new RuntimeException("Withdrawal processing failed", e);
        }
    }

    /**
     * Process deposit through Card Network
     */
    public TransactionResponse processDeposit(String cardNumber, String encryptedPin,
                                             double amount, String atmId, 
                                             String currency, String requestId) {
        log.info("Calling Card Network - ProcessDeposit, Amount: {}", amount);
        
        try {
            DepositRequest request = DepositRequest.newBuilder()
                .setCardNumber(cardNumber)
                .setEncryptedPin(encryptedPin)
                .setAmount(amount)
                .setAtmId(atmId)
                .setCurrency(currency)
                .setRequestId(requestId)
                .setTimestamp(System.currentTimeMillis())
                .build();
            
            TransactionResponse response = cardNetworkStub.processDeposit(request);
            log.info("Deposit response: {}", response.getResponseCode());
            return response;
            
        } catch (StatusRuntimeException e) {
            log.error("gRPC error processing deposit", e);
            throw new RuntimeException("Deposit processing failed", e);
        }
    }

    /**
     * Process fund transfer through Card Network
     */
    public TransactionResponse processFundTransfer(String senderCardNumber, String encryptedPin,
                                                   String recipientAccount, String recipientBankId,
                                                   double amount, String currency, String atmId,
                                                   String requestId, String remarks) {
        log.info("Calling Card Network - ProcessFundTransfer, Amount: {}", amount);
        
        try {
            FundTransferRequest request = FundTransferRequest.newBuilder()
                .setSenderCardNumber(senderCardNumber)
                .setEncryptedPin(encryptedPin)
                .setRecipientAccountNumber(recipientAccount)
                .setRecipientBankId(recipientBankId)
                .setAmount(amount)
                .setCurrency(currency)
                .setAtmId(atmId)
                .setRequestId(requestId)
                .setTimestamp(System.currentTimeMillis())
                .setRemarks(remarks)
                .build();
            
            TransactionResponse response = cardNetworkStub.processFundTransfer(request);
            log.info("Fund transfer response: {}", response.getResponseCode());
            return response;
            
        } catch (StatusRuntimeException e) {
            log.error("gRPC error processing fund transfer", e);
            throw new RuntimeException("Fund transfer failed", e);
        }
    }

    /**
     * Get transaction status from Card Network
     */
    public TransactionStatusResponse getTransactionStatus(String transactionId, String requestId) {
        log.info("Calling Card Network - GetTransactionStatus: {}", transactionId);
        
        try {
            TransactionStatusRequest request = TransactionStatusRequest.newBuilder()
                .setTransactionId(transactionId)
                .setRequestId(requestId)
                .build();
            
            return cardNetworkStub.getTransactionStatus(request);
            
        } catch (StatusRuntimeException e) {
            log.error("gRPC error getting transaction status", e);
            throw new RuntimeException("Status check failed", e);
        }
    }
}
```

### Step 6: Update Gateway Controllers

Example of updating your ATM controller to use Card Network:

```java
package com.finsync.bankingsystem.gateway.controller;

import com.finsync.bankingsystem.cardnetwork.grpc.*;
import com.finsync.bankingsystem.gateway.service.CardNetworkClientService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/atm")
@RequiredArgsConstructor
public class ATMController {

    private final CardNetworkClientService cardNetworkClient;

    @PostMapping("/validate-card")
    public ResponseEntity<?> validateCard(@RequestBody CardValidationRequestDto dto) {
        CardValidationResponse response = cardNetworkClient.validateCard(
            dto.getCardNumber(),
            dto.getExpiryDate(),
            dto.getCvv(),
            dto.getAtmId(),
            generateRequestId()
        );
        
        if (response.getIsValid()) {
            return ResponseEntity.ok(Map.of(
                "valid", true,
                "cardType", response.getCardType(),
                "issuerBank", response.getIssuerBankId()
            ));
        } else {
            return ResponseEntity.badRequest().body(Map.of(
                "valid", false,
                "message", response.getResponseMessage()
            ));
        }
    }

    @PostMapping("/withdraw")
    public ResponseEntity<?> withdraw(@RequestBody WithdrawalRequestDto dto) {
        TransactionResponse response = cardNetworkClient.processWithdrawal(
            dto.getCardNumber(),
            dto.getEncryptedPin(),
            dto.getAmount(),
            dto.getAtmId(),
            "USD",
            generateRequestId()
        );
        
        if (response.getSuccess()) {
            return ResponseEntity.ok(Map.of(
                "success", true,
                "transactionId", response.getTransactionId(),
                "balance", response.getBalance()
            ));
        } else {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", response.getResponseMessage()
            ));
        }
    }

    @PostMapping("/deposit")
    public ResponseEntity<?> deposit(@RequestBody DepositRequestDto dto) {
        TransactionResponse response = cardNetworkClient.processDeposit(
            dto.getCardNumber(),
            dto.getEncryptedPin(),
            dto.getAmount(),
            dto.getAtmId(),
            "USD",
            generateRequestId()
        );
        
        if (response.getSuccess()) {
            return ResponseEntity.ok(Map.of(
                "success", true,
                "transactionId", response.getTransactionId(),
                "balance", response.getBalance()
            ));
        } else {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", response.getResponseMessage()
            ));
        }
    }

    private String generateRequestId() {
        return "REQ-" + System.currentTimeMillis() + "-" + 
               UUID.randomUUID().toString().substring(0, 8);
    }
}
```

### Step 7: Build Both Projects

```bash
# Build Card Network
cd card-network
mvn clean install

# Build Gateway
cd ../gateway
mvn clean install
```

### Step 8: Run the Services

Terminal 1 - Card Network:
```bash
cd card-network
mvn spring-boot:run
```

Terminal 2 - Gateway:
```bash
cd gateway
mvn spring-boot:run
```

### Step 9: Test the Integration

```bash
# Test through Gateway
curl -X POST http://localhost:8081/api/atm/validate-card \
  -H "Content-Type: application/json" \
  -d '{
    "cardNumber": "4532123456789012",
    "expiryDate": "12/25",
    "cvv": "123",
    "atmId": "ATM001"
  }'
```

## 🔍 Monitoring Integration

Check if services can communicate:

```bash
# Gateway logs should show
INFO - Calling Card Network - ValidateCard for ATM: ATM001

# Card Network logs should show
INFO - Validating card - RequestID: REQ-xxx, ATM: ATM001
INFO - Card validation completed - RequestID: REQ-xxx, Valid: true
```

## ⚙️ Configuration for Production

### Use Service Discovery (Optional)

Instead of hardcoded addresses, use Consul or Eureka:

```properties
# Gateway application.properties
grpc.client.card-network.address=discovery:///card-network-service
spring.cloud.consul.host=localhost
spring.cloud.consul.port=8500
```

### Enable TLS (Production)

```properties
# Card Network
grpc.server.security.enabled=true
grpc.server.security.certificate-chain=classpath:cert.pem
grpc.server.security.private-key=classpath:key.pem

# Gateway
grpc.client.card-network.negotiationType=TLS
grpc.client.card-network.security.trust-cert-collection=classpath:ca.pem
```

## 🐛 Troubleshooting

### Connection Refused

```bash
# Check Card Network is running
curl http://localhost:8082/actuator/health

# Check port is open
lsof -i :9092
```

### gRPC Classes Not Found

```bash
cd gateway
mvn protobuf:compile
mvn protobuf:compile-custom
```

### Version Mismatch

Ensure both projects use the same gRPC and protobuf versions.

## 📊 Performance Tuning

```properties
# Gateway - Connection Pool
grpc.client.card-network.max-inbound-message-size=10485760
grpc.client.card-network.negotiationType=PLAINTEXT

# Enable connection pooling
grpc.client.card-network.enableRetry=true
grpc.client.card-network.maxRetryAttempts=3
```

## ✅ Integration Checklist

- [ ] gRPC dependencies added to Gateway
- [ ] Proto file copied and compiled
- [ ] Client service created
- [ ] Controllers updated to use client
- [ ] Both services can start
- [ ] Health checks pass
- [ ] Test transaction succeeds
- [ ] Logs show communication
- [ ] Error handling works

## 🎉 Success!

Your Gateway now communicates with the Card Network service via gRPC, enabling:
- Fast, type-safe communication
- Efficient binary serialization
- Production-ready integration

**Next**: Build the Issuer Bank services to complete the flow!
