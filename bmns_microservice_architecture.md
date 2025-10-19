# Banking Mail & Notification Service (BMNS) - Microservice Architecture

## 1. Executive Summary

BMNS is an event-driven, priority-based notification microservice designed exclusively for internal banking systems. It handles OTPs, transaction confirmations, fraud alerts, and other critical communications with guaranteed delivery for high-priority messages.

---

## 2. Architecture Overview

### 2.1 Architecture Style
- **Event-Driven Microservice Architecture**
- **Hybrid Sync/Async Processing** (Synchronous for CRITICAL, Async for others)
- **Priority Queues with Guaranteed Delivery**
- **Domain-Driven Design (DDD)**

### 2.2 High-Level Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────┐
│                     Core Banking API (Spring Boot)                  │
│                                                                     │
│  ┌──────────┐  ┌──────────┐  ┌──────────┐  ┌──────────┐          │
│  │  Auth    │  │Transaction│  │  Fraud   │  │ Account  │          │
│  │ Service  │  │  Service  │  │ Service  │  │ Service  │          │
│  └────┬─────┘  └────┬─────┘  └────┬─────┘  └────┬─────┘          │
│       │             │              │              │                 │
└───────┼─────────────┼──────────────┼──────────────┼─────────────────┘
        │             │              │              │
        │   (Events via Kafka with mTLS)            │
        │             │              │              │
        ▼             ▼              ▼              ▼
┌─────────────────────────────────────────────────────────────────────┐
│                        API Gateway (mTLS)                           │
│                  Service Account Token Validation                   │
└───────────────────────────────┬─────────────────────────────────────┘
                                │
                                ▼
┌─────────────────────────────────────────────────────────────────────┐
│                    BMNS Microservice                                │
│                                                                     │
│  ┌──────────────────────────────────────────────────────────────┐  │
│  │              Event Ingestion Layer                           │  │
│  │  ┌────────────┐         ┌────────────┐                      │  │
│  │  │   Kafka    │         │  gRPC API  │                      │  │
│  │  │  Consumer  │         │  Endpoint  │                      │  │
│  │  └─────┬──────┘         └─────┬──────┘                      │  │
│  └────────┼──────────────────────┼─────────────────────────────┘  │
│           │                      │                                 │
│  ┌────────▼──────────────────────▼─────────────────────────────┐  │
│  │           Priority Classification Engine                     │  │
│  │  ┌──────────┐  ┌──────────┐  ┌──────────┐  ┌──────────┐   │  │
│  │  │ CRITICAL │  │   HIGH   │  │  MEDIUM  │  │   LOW    │   │  │
│  │  │  (OTP,   │  │ (Fraud   │  │(Transaction│ │(Marketing│   │  │
│  │  │  2FA)    │  │ Alerts)  │  │  Alerts)  │  │ Emails)  │   │  │
│  │  │ SYNC ✓   │  │  ASYNC   │  │  ASYNC   │  │  ASYNC   │   │  │
│  │  └────┬─────┘  └────┬─────┘  └────┬─────┘  └────┬─────┘   │  │
│  └───────┼─────────────┼─────────────┼─────────────┼──────────┘  │
│          │             │             │             │              │
│      ┌───▼──┐      ┌───▼─────────────▼─────────────▼──────────┐  │
│      │DIRECT│      │      Priority Queue Manager              │  │
│      │SYNC  │      │  (Redis Sorted Sets for Async Messages)  │  │
│      │ROUTE │      └───┬─────────────┬─────────────┬──────────┘  │
│      └───┬──┘          │             │             │              │
│          │         ┌───▼─────────────▼─────────────▼──────────┐  │
│          │         │     Multi-Channel Processor (Workers)    │  │
│          │         │  ┌──────────┐  ┌──────────┐  ┌──────────┐│  │
│          │         │  │  Email   │  │   SMS    │  │   Push   ││  │
│          │         │  │ Processor│  │Processor │  │Processor ││  │
│          │         │  └────┬─────┘  └────┬─────┘  └────┬─────┘│  │
│          │         └───────┼─────────────┼─────────────┼──────┘  │
│          │                 │             │             │          │
│          └─────────────────┼─────────────┼─────────────┘          │
│                            │             │                        │
│  ┌─────────────────────────▼─────────────▼────────────────────┐  │
│  │            Template Engine & Personalization               │  │
│  │  (Thymeleaf / FreeMarker with i18n Support)               │  │
│  └───────┬─────────────┬─────────────┬─────────────┬──────────┘  │
│          │             │             │             │              │
│  ┌───────▼─────────────▼─────────────▼─────────────▼──────────┐  │
│  │              Delivery Orchestrator                         │  │
│  │  CRITICAL: Max 3s timeout with immediate response         │  │
│  └───────┬─────────────┬─────────────┬─────────────┬──────────┘  │
│          │             │             │             │              │
└──────────┼─────────────┼─────────────┼─────────────┼──────────────┘
           │             │             │             │
           ▼             ▼             ▼             ▼
┌──────────────┐  ┌──────────┐  ┌──────────┐  ┌──────────┐
│   SendGrid   │  │  Twilio  │  │ Firebase │  │  Custom  │
│   / SES      │  │   SNS    │  │   FCM    │  │ Webhooks │
└──────┬───────┘  └────┬─────┘  └──────────┘  └──────────┘
       │               │
       └───────┬───────┘
               │ (Success/Failure Response)
               ▼
┌──────────────────────────────────────────────────────────────┐
│           Synchronous Response Handler (CRITICAL Only)       │
│  ┌────────────────────────────────────────────────────────┐  │
│  │  Response to Core Banking API:                        │  │
│  │  • Status: SENT / FAILED                              │  │
│  │  • Delivery ID from provider                          │  │
│  │  • Timestamp                                          │  │
│  │  • Error details (if failed)                          │  │
│  └────────────────────────────────────────────────────────┘  │
└───────────────────────────┬──────────────────────────────────┘
                            │
                            ▼
              ┌─────────────────────────────┐
              │   Core Banking API          │
              │   (Receives Response)       │
              └─────────────────────────────┘

           ┌──────────────────────────────────┐
           │         Data Storage             │
           ├──────────────────────────────────┤
           │  • Audit Log (MongoDB)           │
           └──────────────────────────────────┘
```

---

## 2.3 Synchronous vs Asynchronous Processing

### CRITICAL Messages (OTP, 2FA) - **SYNCHRONOUS**
```
Core Banking API → gRPC → BMNS → Direct Processing → Provider → Response ← BMNS ← Core Banking API
└─────────────────── Max 3 seconds timeout ──────────────────────┘
```

**Flow:**
1. Core Banking API sends OTP request via **gRPC** (SendCriticalNotification)
2. BMNS **IMMEDIATELY** processes (bypass queue)
3. Send to provider (Twilio/SendGrid) with 3s timeout
4. **WAIT** for provider response
5. Return success/failure to Core Banking API **SYNCHRONOUSLY** via gRPC

**Response Format:**
```json
{
  "trackingId": "TRK-123456",
  "status": "SENT" | "FAILED",
  "deliveryId": "provider-msg-id",
  "timestamp": "2025-10-20T10:30:00Z",
  "latencyMs": 1200,
  "provider": "twilio",
  "error": null
}
```

### HIGH/MEDIUM/LOW Messages - **ASYNCHRONOUS**
```
Core Banking API → Kafka Event OR gRPC → BMNS → Priority Queue → Async Processing → Provider
                   ↓
              Immediate ACK (gRPC response)
```

**Flow:**
1. Core Banking API sends event to Kafka OR calls gRPC (SendNotification)
2. BMNS returns **tracking ID** immediately via gRPC response
3. Message enters priority queue
4. Processed asynchronously
5. Status available via gRPC GetStatus call

---

## 3. Technology Stack

### 3.1 Core Framework & Language
```yaml
Language: Java 17 LTS
Framework: Spring Boot 3.2.x
Build Tool: Maven / Gradle
```

### 3.2 Dependencies & Libraries

#### **Spring Boot Starters**
```xml
<dependencies>
    <!-- Core Spring Boot -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
        <version>3.2.0</version>
    </dependency>
    
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-webflux</artifactId>
        <version>3.2.0</version>
    </dependency>
    
    <!-- Kafka for Event Streaming -->
    <dependency>
        <groupId>org.springframework.kafka</groupId>
        <artifactId>spring-kafka</artifactId>
        <version>3.1.0</version>
    </dependency>
    
    <!-- Redis for Priority Queues & Caching -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-redis</artifactId>
        <version>3.2.0</version>
    </dependency>
    
    <dependency>
        <groupId>io.lettuce</groupId>
        <artifactId>lettuce-core</artifactId>
        <version>6.3.0.RELEASE</version>
    </dependency>
    
    <!-- MongoDB for Audit Logs -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-mongodb</artifactId>
        <version>3.2.0</version>
    </dependency>
    
    <!-- Security & mTLS -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-security</artifactId>
        <version>3.2.0</version>
    </dependency>
    
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-oauth2-resource-server</artifactId>
        <version>3.2.0</version>
    </dependency>
</dependencies>
```

#### **Message Queue & Event Processing**
```xml
<!-- RabbitMQ for Priority Queues (Alternative) -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-amqp</artifactId>
    <version>3.2.0</version>
</dependency>

<!-- Reactor for Reactive Streams -->
<dependency>
    <groupId>io.projectreactor</groupId>
    <artifactId>reactor-core</artifactId>
    <version>3.6.0</version>
</dependency>
```

#### **Template Engines**
```xml
<!-- Thymeleaf for Email Templates -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-thymeleaf</artifactId>
    <version>3.2.0</version>
</dependency>

<!-- FreeMarker (Alternative) -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-freemarker</artifactId>
    <version>3.2.0</version>
</dependency>
```

#### **Email & SMS Providers**
```xml
<!-- Email via SMTP -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-mail</artifactId>
    <version>3.2.0</version>
</dependency>

<!-- SendGrid -->
<dependency>
    <groupId>com.sendgrid</groupId>
    <artifactId>sendgrid-java</artifactId>
    <version>4.10.1</version>
</dependency>

<!-- AWS SES -->
<dependency>
    <groupId>software.amazon.awssdk</groupId>
    <artifactId>ses</artifactId>
    <version>2.21.0</version>
</dependency>

<!-- Twilio SMS -->
<dependency>
    <groupId>com.twilio.sdk</groupId>
    <artifactId>twilio</artifactId>
    <version>9.14.0</version>
</dependency>
```

#### **gRPC Support**
```xml
<!-- gRPC for inter-service communication -->
<dependency>
    <groupId>net.devh</groupId>
    <artifactId>grpc-spring-boot-starter</artifactId>
    <version>2.15.0.RELEASE</version>
</dependency>

<dependency>
    <groupId>io.grpc</groupId>
    <artifactId>grpc-netty-shaded</artifactId>
    <version>1.60.0</version>
</dependency>
```

#### **Validation & Utilities**
```xml
<!-- Bean Validation -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-validation</artifactId>
    <version>3.2.0</version>
</dependency>

<!-- Lombok -->
<dependency>
    <groupId>org.projectlombok</groupId>
    <artifactId>lombok</artifactId>
    <version>1.18.30</version>
    <scope>provided</scope>
</dependency>

<!-- MapStruct for DTO Mapping -->
<dependency>
    <groupId>org.mapstruct</groupId>
    <artifactId>mapstruct</artifactId>
    <version>1.5.5.Final</version>
</dependency>

<!-- Apache Commons -->
<dependency>
    <groupId>org.apache.commons</groupId>
    <artifactId>commons-lang3</artifactId>
    <version>3.14.0</version>
</dependency>

<!-- Jackson for JSON -->
<dependency>
    <groupId>com.fasterxml.jackson.core</groupId>
    <artifactId>jackson-databind</artifactId>
    <version>2.16.0</version>
</dependency>
```

#### **Testing**
```xml
<!-- Spring Boot Test -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-test</artifactId>
    <version>3.2.0</version>
    <scope>test</scope>
</dependency>

<!-- Testcontainers for Integration Tests -->
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>testcontainers</artifactId>
    <version>1.19.3</version>
    <scope>test</scope>
</dependency>

<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>kafka</artifactId>
    <version>1.19.3</version>
    <scope>test</scope>
</dependency>

<!-- Mockito -->
<dependency>
    <groupId>org.mockito</groupId>
    <artifactId>mockito-core</artifactId>
    <version>5.8.0</version>
    <scope>test</scope>
</dependency>

<!-- AssertJ -->
<dependency>
    <groupId>org.assertj</groupId>
    <artifactId>assertj-core</artifactId>
    <version>3.24.2</version>
    <scope>test</scope>
</dependency>
```

---

## 4. Microservice Responsibilities (DDD Bounded Context)

### 4.1 Core Domain Services

#### **NotificationService**
```java
/**
 * Core orchestration service
 * Responsibilities:
 * - Receive notification requests
 * - Classify priority
 * - Route to appropriate channel
 * - Track delivery status
 */
```

#### **PriorityClassificationService**
```java
/**
 * Priority determination engine
 * Responsibilities:
 * - CRITICAL: OTP, 2FA (P0 - immediate)
 * - HIGH: Fraud alerts, security warnings (P1 - <30s)
 * - MEDIUM: Transaction confirmations (P2 - <5min)
 * - LOW: Marketing, newsletters (P3 - best effort)
 */
```

#### **TemplateService**
```java
/**
 * Template management & rendering
 * Responsibilities:
 * - Load pre-built banking templates
 * - Apply personalization (name, amount, etc.)
 * - Support i18n (English, Hindi, Spanish, etc.)
 * - Version control for templates
 */
```

#### **ChannelProcessor Services**
```java
// EmailProcessorService
// SmsProcessorService
// PushNotificationProcessorService
// WebhookProcessorService
/**
 * Responsibilities:
 * - Execute delivery via provider APIs
 * - Handle provider-specific formatting
 * - Retry with exponential backoff
 * - Log delivery attempts
 */
```

#### **AuditService**
```java
/**
 * Compliance & audit logging
 * Responsibilities:
 * - Log all notification attempts
 * - Track delivery receipts
 * - Store for regulatory compliance (7 years)
 * - Generate audit reports
 */
```

### 4.2 Infrastructure Services

#### **QueueManagementService**
```java
/**
 * Priority queue orchestration
 * Responsibilities:
 * - Maintain 4 priority queues
 * - Ensure CRITICAL messages jump queue
 * - Implement fair scheduling for lower priorities
 * - Monitor queue depths
 */
```

#### **RateLimiterService**
```java
/**
 * Provider rate limiting
 * Responsibilities:
 * - Respect SendGrid/Twilio limits
 * - Implement token bucket algorithm
 * - Prevent account suspension
 * - Dynamic throttling based on time
 */
```

---

## 5. API Design

## 5. API Design

### 5.1 gRPC Service Definition (Protected by mTLS)

```protobuf
// notification_service.proto
syntax = "proto3";

package com.banking.notification;

option java_multiple_files = true;
option java_package = "com.banking.bmns.grpc";
option java_outer_classname = "NotificationServiceProto";

// Main notification service
service NotificationService {
  // SYNCHRONOUS - For CRITICAL messages (OTP, 2FA)
  // Blocks until provider responds (max 3s timeout)
  // Returns actual delivery status
  rpc SendCriticalNotification(NotificationRequest) returns (SyncNotificationResponse);
  
  // ASYNCHRONOUS - For HIGH/MEDIUM/LOW priority messages
  // Returns immediately with tracking ID
  // Message is queued for processing
  rpc SendNotification(NotificationRequest) returns (NotificationResponse);
  
  // Batch send (async)
  rpc SendBatch(BatchRequest) returns (BatchResponse);
  
  // Get notification status by tracking ID
  rpc GetStatus(StatusRequest) returns (NotificationStatusResponse);
  
  // Server streaming for real-time status updates
  rpc WatchStatus(StatusRequest) returns (stream NotificationStatusResponse);
  
  // Bidirectional streaming for high-volume scenarios
  rpc StreamNotifications(stream NotificationRequest) returns (stream NotificationResponse);
}

// Request messages
message NotificationRequest {
  string recipient = 1;              // Email or phone number
  string recipient_name = 2;          // Customer name
  NotificationType type = 3;          // OTP, TRANSACTION_ALERT, etc.
  Priority priority = 4;              // CRITICAL, HIGH, MEDIUM, LOW
  repeated Channel channels = 5;      // EMAIL, SMS, PUSH
  map<string, string> template_data = 6;  // Dynamic template variables
  string idempotency_key = 7;        // Prevent duplicate sends
  string correlation_id = 8;         // Link to banking event
  string user_id = 9;
  string account_id = 10;
  string transaction_id = 11;
  string locale = 12;                // en_US, hi_IN, es_ES
  string template_id = 13;           // Optional custom template
}

message BatchRequest {
  repeated NotificationRequest requests = 1;
}

message StatusRequest {
  string tracking_id = 1;
}

// Response messages
message SyncNotificationResponse {
  string tracking_id = 1;
  DeliveryStatus status = 2;         // SENT, FAILED
  string delivery_id = 3;            // Provider's message ID
  string provider = 4;               // "twilio", "sendgrid"
  int64 timestamp_ms = 5;
  int64 latency_ms = 6;
  string error_code = 7;
  string error_message = 8;
}

message NotificationResponse {
  string tracking_id = 1;
  NotificationStatus status = 2;     // QUEUED, PENDING
  string message = 3;
  int64 timestamp_ms = 4;
}

message BatchResponse {
  repeated NotificationResponse responses = 1;
  int32 total_count = 2;
  int32 success_count = 3;
  int32 failed_count = 4;
}

message NotificationStatusResponse {
  string tracking_id = 1;
  NotificationStatus status = 2;
  NotificationType type = 3;
  Priority priority = 4;
  string recipient = 5;
  repeated DeliveryAttempt attempts = 6;
  int64 created_at_ms = 7;
  int64 updated_at_ms = 8;
  int64 delivered_at_ms = 9;
  string error_message = 10;
}

message DeliveryAttempt {
  int64 attempted_at_ms = 1;
  string provider = 2;
  bool success = 3;
  int32 http_status = 4;
  string error_code = 5;
  string error_message = 6;
  int64 latency_ms = 7;
  int32 attempt_number = 8;
}

// Enums
enum NotificationType {
  NOTIFICATION_TYPE_UNSPECIFIED = 0;
  OTP = 1;
  TWO_FACTOR_AUTH = 2;
  TRANSACTION_ALERT = 3;
  FRAUD_ALERT = 4;
  ACCOUNT_UPDATE = 5;
  PASSWORD_RESET = 6;
  WELCOME = 7;
  KYC_VERIFICATION = 8;
  LARGE_TRANSACTION = 9;
  LOW_BALANCE = 10;
  MARKETING = 11;
  NEWSLETTER = 12;
}

enum Priority {
  PRIORITY_UNSPECIFIED = 0;
  CRITICAL = 1;   // OTP, 2FA - Synchronous, <3s
  HIGH = 2;       // Fraud alerts - <30s
  MEDIUM = 3;     // Transaction alerts - <5min
  LOW = 4;        // Marketing - best effort
}

enum Channel {
  CHANNEL_UNSPECIFIED = 0;
  EMAIL = 1;
  SMS = 2;
  PUSH = 3;
  WEBHOOK = 4;
  IN_APP = 5;
}

enum DeliveryStatus {
  DELIVERY_STATUS_UNSPECIFIED = 0;
  SENT = 1;           // Successfully sent to provider
  FAILED = 2;         // Failed to send
  DELIVERED = 3;      // Provider confirmed delivery
  UNDELIVERED = 4;    // Provider reported failure
}

enum NotificationStatus {
  NOTIFICATION_STATUS_UNSPECIFIED = 0;
  PENDING = 1;
  QUEUED = 2;
  PROCESSING = 3;
  SENT = 4;
  DELIVERED = 5;
  FAILED = 6;
  RETRY_SCHEDULED = 7;
  PERMANENTLY_FAILED = 8;
  CANCELLED = 9;
}
```

### 5.2 gRPC Service Implementation

```java
package com.banking.bmns.grpc;

import com.banking.bmns.service.NotificationService;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;

@Slf4j
@GrpcService
@RequiredArgsConstructor
public class NotificationGrpcService extends NotificationServiceGrpc.NotificationServiceImplBase {
    
    private final NotificationService notificationService;
    
    @Override
    public void sendCriticalNotification(
            NotificationRequest request,
            StreamObserver<SyncNotificationResponse> responseObserver) {
        
        log.info("Received CRITICAL gRPC request: type={}", request.getType());
        
        try {
            SyncNotificationResponse response = notificationService
                .sendCriticalNotificationSync(request);
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("Error processing critical notification: {}", e.getMessage());
            responseObserver.onError(e);
        }
    }
    
    @Override
    public void sendNotification(
            NotificationRequest request,
            StreamObserver<NotificationResponse> responseObserver) {
        
        log.info("Received async gRPC request: type={}, priority={}", 
            request.getType(), request.getPriority());
        
        try {
            NotificationResponse response = notificationService
                .sendNotificationAsync(request);
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("Error queuing notification: {}", e.getMessage());
            responseObserver.onError(e);
        }
    }
    
    @Override
    public void getStatus(
            StatusRequest request,
            StreamObserver<NotificationStatusResponse> responseObserver) {
        
        try {
            NotificationStatusResponse status = notificationService
                .getStatus(request.getTrackingId());
            
            responseObserver.onNext(status);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            responseObserver.onError(e);
        }
    }
    
    @Override
    public void sendBatch(
            BatchRequest request,
            StreamObserver<BatchResponse> responseObserver) {
        
        log.info("Received batch gRPC request: count={}", 
            request.getRequestsCount());
        
        try {
            BatchResponse response = notificationService
                .sendBatch(request.getRequestsList());
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            responseObserver.onError(e);
        }
    }
}
```

### 5.3 Kafka Event Schema (Alternative Async Input)

```json
{
  "event": {
    "eventId": "uuid",
    "eventType": "TRANSACTION_COMPLETED",
    "timestamp": "2025-10-19T10:30:00Z",
    "source": "transaction-service",
    "correlationId": "uuid"
  },
  "payload": {
    "userId": "USR123456",
    "accountId": "ACC789012",
    "transactionId": "TXN345678",
    "amount": 5000.00,
    "currency": "USD",
    "recipientEmail": "user@example.com",
    "recipientPhone": "+1234567890",
    "metadata": {
      "merchantName": "Amazon",
      "category": "E-commerce"
    }
  },
  "notificationConfig": {
    "priority": "MEDIUM",
    "channels": ["EMAIL", "SMS"],
    "templateId": "TRANSACTION_CONFIRMATION_V2",
    "locale": "en_US"
  }
}
```

---

## 6. Priority Queue Implementation

### 6.1 Redis-Based Priority Queue

```java
@Service
public class RedisPriorityQueueService {
    
    @Autowired
    private RedisTemplate<String, NotificationTask> redisTemplate;
    
    public void enqueue(NotificationTask task) {
        String queueKey = "notification:queue:" + task.getPriority();
        double score = calculateScore(task);
        
        redisTemplate.opsForZSet().add(
            queueKey, 
            task, 
            score
        );
    }
    
    private double calculateScore(NotificationTask task) {
        // CRITICAL: current timestamp (process immediately)
        // HIGH: timestamp + 30 seconds
        // MEDIUM: timestamp + 5 minutes
        // LOW: timestamp + 1 hour
        
        long baseTime = System.currentTimeMillis();
        return switch (task.getPriority()) {
            case CRITICAL -> baseTime;
            case HIGH -> baseTime + 30_000;
            case MEDIUM -> baseTime + 300_000;
            case LOW -> baseTime + 3_600_000;
        };
    }
    
    @Scheduled(fixedRate = 100) // Poll every 100ms
    public void processCriticalQueue() {
        processQueue(Priority.CRITICAL);
    }
    
    @Scheduled(fixedRate = 500)
    public void processHighQueue() {
        processQueue(Priority.HIGH);
    }
    
    private void processQueue(Priority priority) {
        String queueKey = "notification:queue:" + priority;
        Set<NotificationTask> tasks = redisTemplate
            .opsForZSet()
            .rangeByScore(queueKey, 0, System.currentTimeMillis(), 0, 10);
        
        tasks.forEach(task -> {
            // Process task
            // Remove from queue on success
            redisTemplate.opsForZSet().remove(queueKey, task);
        });
    }
}
```

---

## 7. Security Architecture

### 7.1 Mutual TLS (mTLS) Configuration

```yaml
# application.yml
server:
  port: 8443
  ssl:
    enabled: true
    key-store: classpath:keystore.p12
    key-store-password: ${KEYSTORE_PASSWORD}
    key-store-type: PKCS12
    key-alias: bmns-service
    
    # Client certificate validation
    client-auth: need
    trust-store: classpath:truststore.p12
    trust-store-password: ${TRUSTSTORE_PASSWORD}
    trust-store-type: PKCS12

security:
  require-ssl: true
  allowed-services:
    - core-banking-api
    - transaction-service
    - fraud-detection-service
```

### 7.2 Service Account Token Validation

```java
@Component
public class ServiceTokenValidator {
    
    @Value("${security.service-tokens}")
    private Map<String, String> validTokens;
    
    public boolean validateToken(String token, String serviceName) {
        String expectedToken = validTokens.get(serviceName);
        
        if (expectedToken == null) {
            return false;
        }
        
        // Use constant-time comparison to prevent timing attacks
        return MessageDigest.isEqual(
            token.getBytes(StandardCharsets.UTF_8),
            expectedToken.getBytes(StandardCharsets.UTF_8)
        );
    }
}
```

---

## 8. Configuration Management

### 8.1 Application Properties Structure

```yaml
# application.yml
spring:
  application:
    name: bmns-service
    version: 1.0.0
  
  kafka:
    bootstrap-servers: ${KAFKA_BROKERS}
    consumer:
      group-id: bmns-consumer-group
      auto-offset-reset: earliest
    topics:
      transaction-events: banking.transactions
      fraud-alerts: banking.fraud.alerts
      auth-events: banking.auth.events
  
  data:
    redis:
      host: ${REDIS_HOST}
      port: ${REDIS_PORT}
      password: ${REDIS_PASSWORD}
      ssl: true
    mongodb:
      uri: ${MONGO_URI}
      database: bmns_audit
  
notification:
  providers:
    email:
      primary:
        type: sendgrid
        api-key: ${SENDGRID_API_KEY}
        rate-limit: 100/second
      fallback:
        type: ses
        region: us-east-1
        access-key: ${AWS_ACCESS_KEY}
    
    sms:
      primary:
        type: twilio
        account-sid: ${TWILIO_SID}
        auth-token: ${TWILIO_TOKEN}
        rate-limit: 50/second
  
  priorities:
    critical:
      max-retry: 5
      retry-interval: [1s, 2s, 4s, 8s, 16s]
      timeout: 3s
    high:
      max-retry: 3
      retry-interval: [5s, 15s, 30s]
      timeout: 10s
    medium:
      max-retry: 2
      retry-interval: [30s, 60s]
      timeout: 30s
    low:
      max-retry: 1
      retry-interval: [5m]
      timeout: 60s
```

---

## 9. Domain Models

### 9.1 Core Entities

```java
@Document(collection = "notifications")
@Data
@Builder
public class NotificationEntity {
    
    @Id
    private String id;
    
    @Indexed
    private String trackingId;
    
    @NotNull
    private NotificationType type;
    
    @NotNull
    private Priority priority;
    
    @NotNull
    private NotificationChannel channel;
    
    @NotNull
    private String recipient;
    
    private Map<String, Object> templateData;
    
    private String templateId;
    
    @NotNull
    private NotificationStatus status;
    
    private String providerId; // External provider's tracking ID
    
    private List<DeliveryAttempt> attempts;
    
    @CreatedDate
    private Instant createdAt;
    
    @LastModifiedDate
    private Instant updatedAt;
    
    private Instant deliveredAt;
    
    private String errorMessage;
    
    @Indexed
    private String correlationId; // Link to banking event
    
    private String userId;
    private String accountId;
    private String transactionId;
}

@Embeddable
@Data
public class DeliveryAttempt {
    private Instant attemptedAt;
    private String provider;
    private boolean success;
    private int httpStatus;
    private String errorCode;
    private String errorMessage;
    private Duration latency;
}

public enum Priority {
    CRITICAL(0, Duration.ofSeconds(3)),
    HIGH(1, Duration.ofSeconds(30)),
    MEDIUM(2, Duration.ofMinutes(5)),
    LOW(3, Duration.ofHours(1));
    
    private final int level;
    private final Duration sla;
}

public enum NotificationStatus {
    PENDING,
    QUEUED,
    PROCESSING,
    SENT,
    DELIVERED,
    FAILED,
    RETRY_SCHEDULED,
    PERMANENTLY_FAILED
}
```

---

## 10. Template Structure

### 10.1 Pre-built Banking Templates

```
templates/
├── email/
│   ├── otp/
│   │   ├── otp-email-en.html
│   │   ├── otp-email-hi.html
│   │   └── otp-email-es.html
│   ├── transaction/
│   │   ├── credit-alert-en.html
│   │   ├── debit-alert-en.html
│   │   └── large-transaction-en.html
│   ├── fraud/
│   │   ├── suspicious-activity-en.html
│   │   └── account-locked-en.html
│   └── account/
│       ├── welcome-en.html
│       ├── password-reset-en.html
│       └── kyc-verification-en.html
├── sms/
│   ├── otp-sms.txt
│   ├── transaction-alert.txt
│   └── fraud-alert.txt
└── push/
    ├── otp-push.json
    └── transaction-push.json
```

### 10.2 Template Example ( )

```html
<!-- templates/email/otp/otp-email-en.html -->
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head>
    <meta charset="UTF-8">
    <title>Your OTP Code</title>
</head>
<body style="font-family: Arial, sans-serif;">
    <div style="max-width: 600px; margin: 0 auto; padding: 20px;">
        <h2>One-Time Password (OTP)</h2>
        <p>Dear <span th:text="${customerName}">Customer</span>,</p>
        
        <p>Your OTP for <span th:text="${action}">login</span> is:</p>
        
        <div style="font-size: 32px; font-weight: bold; color: #0066cc; 
                    padding: 20px; background: #f0f0f0; text-align: center;">
            <span th:text="${otpCode}">123456</span>
        </div>
        
        <p>This code is valid for <span th:text="${validityMinutes}">5</span> minutes.</p>
        
        <p style="color: #cc0000;">
            <strong>Security Notice:</strong> Never share this code with anyone.
            Our staff will never ask for your OTP.
        </p>
        
        <p>If you didn't request this code, please contact us immediately.</p>
        
        <hr>
        <p style="font-size: 12px; color: #666;">
            This is an automated message from SecureBank. 
            Transaction ID: <span th:text="${transactionId}">TXN123</span>
        </p>
    </div>
</body>
</html>
```

---

## 11. Deployment Architecture

### 11.1 Kubernetes Deployment

```yaml
# k8s/deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: bmns-service
  namespace: banking
spec:
  replicas: 3
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 1
      maxUnavailable: 0
  selector:
    matchLabels:
      app: bmns-service
  template:
    metadata:
      labels:
        app: bmns-service
        version: v1
    spec:
      containers:
      - name: bmns
        image: registry.bank.com/bmns:1.0.0
        ports:
        - containerPort: 8443
          name: https
        - containerPort: 9090
          name: metrics
        env:
        - name: SPRING_PROFILES_ACTIVE
          value: production
        - name: JAVA_OPTS
          value: "-Xmx2g -Xms2g -XX:+UseG1GC"
        resources:
          requests:
            memory: "2Gi"
            cpu: "1000m"
          limits:
            memory: "4Gi"
            cpu: "2000m"
        livenessProbe:
          httpGet:
            path: /actuator/health/liveness
            port: 8443
            scheme: HTTPS
          initialDelaySeconds: 60
          periodSeconds: 10
        readinessProbe:
          httpGet:
            path: /actuator/health/readiness
            port: 8443
            scheme: HTTPS
          initialDelaySeconds: 30
          periodSeconds: 5
        volumeMounts:
        - name: tls-certs
          mountPath: /etc/ssl/certs
          readOnly: true
      volumes:
      - name: tls-certs
        secret:
          secretName: bmns-tls-certs
---
apiVersion: v1
kind: Service
metadata:
  name: bmns-service
  namespace: banking
spec:
  type: ClusterIP
  ports:
  - port: 8443
    targetPort: 8443
    name: https
  - port: 9090
    targetPort: 9090
    name: metrics
  selector:
    app: bmns-service
---
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: bmns-hpa
  namespace: banking
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: bmns-service
  minReplicas: 3
  maxReplicas: 10
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
  - type: Resource
    resource:
      name: memory
      target:
        type: Utilization
        averageUtilization: 80
```

---

## 12. Monitoring & Observability

### 12.1 Key Metrics to Track

```java
@Component
public class NotificationMetrics {
    
    private final MeterRegistry registry;
    
    // Counters
    private final Counter notificationsReceived;
    private final Counter notificationsSent;
    private final Counter notificationsFailed;
    
    // Timers
    private final Timer processingTime;
    private final Timer deliveryTime;
    
    // Gauges
    private final AtomicInteger queueDepthCritical;
    private final AtomicInteger queueDepthHigh;
    
    public NotificationMetrics(MeterRegistry registry) {
        this.registry = registry;
        
        notificationsReceived = Counter.builder("notifications.received")
            .tag("service", "bmns")
            .register(registry);
        
        notificationsSent = Counter.builder("notifications.sent")
            .tags("service", "bmns", "status", "success")
            .register(registry);
        
        processingTime = Timer.builder("notifications.processing.time")
            .tag("service", "bmns")
            .register(registry);
    }
}
```

---

## 13. Testing Strategy

### 13.1 Unit Tests
```java
@SpringBootTest
class NotificationServiceTest {
    
    @MockBean
    private EmailProcessorService emailProcessor;
    
    @Test
    void shouldPrioritizeCriticalNotifications() {
        // Test priority queue ordering
    }
    
    @Test
    void shouldRetryFailedNotifications() {
        // Test retry logic
    }
}
```

### 13.2 Integration Tests
```java
@Testcontainers
@SpringBootTest
class KafkaIntegrationTest {
    
    @Container
    static KafkaContainer kafka = new KafkaContainer(
        DockerImageName.parse("confluentinc/cp-kafka:7.5.0")
    );
    
    @Test
    void shouldConsumeTransactionEvents() {
        // Test end-to-end flow
    }
}
```

---

## 14. Project Structure

```
bmns-service/
├── src/
│   ├── main/
│   │   ├── java/com/banking/bmns/
│   │   │   ├── config/
│   │   │   │   ├── KafkaConfig.java
│   │   │   │   ├── RedisConfig.java
│   │   │   │   ├── SecurityConfig.java
│   │   │   │   └── ResilienceConfig.java
│   │   │   ├── controller/
│   │   │   │   ├── NotificationController.java
│   │   │   │   └── HealthController.java
│   │   │   ├── service/
│   │   │   │   ├── NotificationService.java
│   │   │   │   ├── PriorityClassificationService.java
│   │   │   │   ├── TemplateService.java
│   │   │   │   ├── EmailProcessorService.java
│   │   │   │   ├── SmsProcessorService.java
│   │   │   │   ├── QueueManagementService.java
│   │   │   │   └── AuditService.java
│   │   │   ├── domain/
│   │   │   │   ├── model/
│   │   │   │   ├── repository/
│   │   │   │   └── event/
│   │   │   ├── infrastructure/
│   │   │   │   ├── kafka/
│   │   │   │   ├── redis/
│   │   │   │   └── mongodb/
│   │   │   ├── grpc/
│   │   │   │   ├── NotificationGrpcService.java
│   │   │   │   └── proto/
│   │   │   └── BmnsApplication.java
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── application-prod.yml
│   │       ├── templates/
│   │       ├── keystore.p12
│   │       └── truststore.p12
│   └── test/
│       └── java/com/banking/bmns/
├── k8s/
│   ├── deployment.yaml
│   ├── service.yaml
│   ├── configmap.yaml
│   └── secrets.yaml
├── docker/
│   └── Dockerfile
├── pom.xml
└── README.md
```

---

## 15. Versioning & Release Strategy

- **Semantic Versioning**: `MAJOR.MINOR.PATCH`
- **Independent Deployment**: Zero downtime rolling updates
- **Backward Compatibility**: API v1, v2 concurrent support
- **Feature Flags**: Gradual rollout of new features

---

## 16. Compliance & Audit

### 16.1 Data Retention
- **Audit Logs**: 7 years (regulatory requirement)
- **Notification Content**: 90 days
- **Delivery Receipts**: 1 year

### 16.2 PII Handling
- Encrypt sensitive data at rest (AES-256)
- Mask PII in logs
- GDPR right-to-erasure support

---

## 17. Future Enhancements

1. **AI-Powered Delivery Optimization**
   - Best channel prediction
   - Optimal send time prediction

2. **Multi-Tenancy Support**
   - Support multiple banks on same infrastructure

3. **Rich Media Support**
   - HTML emails with attachments
   - MMS for SMS

4. **Real-time Analytics Dashboard**
   - Live delivery metrics
   - Customer engagement tracking

---

## Conclusion

This architecture ensures **BMNS** operates as a:
- ✅ **Highly available** microservice (99.99% uptime)
- ✅ **Priority-aware** system (OTPs delivered in <3s)
- ✅ **Secure** service (mTLS + service tokens)
- ✅ **Observable** platform (metrics, traces, logs)
- ✅ **Scalable** solution (auto-scaling to 10+ pods)

**Next Steps:**
1. Set up development environment
2. Implement core domain services
3. Configure priority queues
4. Integrate with Core Banking API
5. Deploy to staging for testing
