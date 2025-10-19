# BMNS Implementation Guide - Code Samples

## 1. Maven POM Configuration

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 
         http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    
    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.2.0</version>
    </parent>
    
    <groupId>com.banking</groupId>
    <artifactId>bmns-service</artifactId>
    <version>1.0.0</version>
    <name>Banking Mail and Notification Service</name>
    
    <properties>
        <java.version>17</java.version>
        <mapstruct.version>1.5.5.Final</mapstruct.version>
    </properties>
    
    <dependencies>
        <!-- Spring Boot Core -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-webflux</artifactId>
        </dependency>
        
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        
        <!-- Kafka -->
        <dependency>
            <groupId>org.springframework.kafka</groupId>
            <artifactId>spring-kafka</artifactId>
        </dependency>
        
        <!-- Redis -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-redis</artifactId>
        </dependency>
        
        <dependency>
            <groupId>io.lettuce</groupId>
            <artifactId>lettuce-core</artifactId>
        </dependency>
        
        <!-- MongoDB -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-mongodb</artifactId>
        </dependency>
        
        <!-- Security -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-security</artifactId>
        </dependency>
        
        <!-- Templates -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-thymeleaf</artifactId>
        </dependency>
        
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-freemarker</artifactId>
        </dependency>
        
        <!-- Email -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-mail</artifactId>
        </dependency>
        
        <dependency>
            <groupId>com.sendgrid</groupId>
            <artifactId>sendgrid-java</artifactId>
            <version>4.10.1</version>
        </dependency>
        
        <dependency>
            <groupId>software.amazon.awssdk</groupId>
            <artifactId>ses</artifactId>
            <version>2.21.0</version>
        </dependency>
        
        <!-- SMS -->
        <dependency>
            <groupId>com.twilio.sdk</groupId>
            <artifactId>twilio</artifactId>
            <version>9.14.0</version>
        </dependency>
        
        <!-- gRPC -->
        <dependency>
            <groupId>net.devh</groupId>
            <artifactId>grpc-spring-boot-starter</artifactId>
            <version>2.15.0.RELEASE</version>
        </dependency>
        
        <!-- Actuator for Health Checks -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-actuator</artifactId>
        </dependency>
        
        <!-- Utilities -->
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <scope>provided</scope>
        </dependency>
        
        <dependency>
            <groupId>org.mapstruct</groupId>
            <artifactId>mapstruct</artifactId>
            <version>${mapstruct.version}</version>
        </dependency>
        
        <dependency>
            <groupId>org.apache.commons</groupId>
            <artifactId>commons-lang3</artifactId>
        </dependency>
        
        <!-- Testing -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
        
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
    </dependencies>
    
    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
            
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <configuration>
                    <annotationProcessorPaths>
                        <path>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                            <version>${lombok.version}</version>
                        </path>
                        <path>
                            <groupId>org.mapstruct</groupId>
                            <artifactId>mapstruct-processor</artifactId>
                            <version>${mapstruct.version}</version>
                        </path>
                    </annotationProcessorPaths>
                </configuration>
            </plugin>
        </plugins>
    </build>
</project>
```

---

## 2. Domain Models

### 2.1 Priority Enum
```java
package com.banking.bmns.domain.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import java.time.Duration;

@Getter
@RequiredArgsConstructor
public enum Priority {
    CRITICAL(0, Duration.ofSeconds(3), 5),
    HIGH(1, Duration.ofSeconds(30), 3),
    MEDIUM(2, Duration.ofMinutes(5), 2),
    LOW(3, Duration.ofHours(1), 1);
    
    private final int level;
    private final Duration sla;
    private final int maxRetries;
    
    public static Priority fromLevel(int level) {
        for (Priority priority : values()) {
            if (priority.level == level) {
                return priority;
            }
        }
        throw new IllegalArgumentException("Invalid priority level: " + level);
    }
}
```

### 2.2 Notification Entity
```java
package com.banking.bmns.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Document(collection = "notifications")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationEntity {
    
    @Id
    private String id;
    
    @Indexed(unique = true)
    private String trackingId;
    
    @NotNull
    private NotificationType type;
    
    @NotNull
    private Priority priority;
    
    @NotNull
    private NotificationChannel channel;
    
    @NotNull
    private String recipient;
    
    private String recipientName;
    
    @Builder.Default
    private Map<String, Object> templateData = new HashMap<>();
    
    private String templateId;
    
    @NotNull
    @Builder.Default
    private NotificationStatus status = NotificationStatus.PENDING;
    
    private String providerId;
    
    @Builder.Default
    private List<DeliveryAttempt> attempts = new ArrayList<>();
    
    @CreatedDate
    private Instant createdAt;
    
    @LastModifiedDate
    private Instant updatedAt;
    
    private Instant deliveredAt;
    
    private String errorMessage;
    
    @Indexed
    private String correlationId;
    
    @Indexed
    private String userId;
    
    private String accountId;
    
    private String transactionId;
    
    private String locale;
    
    public void addAttempt(DeliveryAttempt attempt) {
        this.attempts.add(attempt);
    }
    
    public int getAttemptCount() {
        return this.attempts.size();
    }
    
    public boolean canRetry() {
        return this.attempts.size() < this.priority.getMaxRetries();
    }
}
```

### 2.3 Notification Type Enum
```java
package com.banking.bmns.domain.model;

public enum NotificationType {
    OTP,
    TWO_FACTOR_AUTH,
    TRANSACTION_ALERT,
    FRAUD_ALERT,
    ACCOUNT_UPDATE,
    PASSWORD_RESET,
    WELCOME,
    KYC_VERIFICATION,
    LARGE_TRANSACTION,
    LOW_BALANCE,
    MARKETING,
    NEWSLETTER
}
```

### 2.4 Notification Channel Enum
```java
package com.banking.bmns.domain.model;

public enum NotificationChannel {
    EMAIL,
    SMS,
    PUSH,
    WEBHOOK,
    IN_APP
}
```

### 2.5 Notification Status Enum
```java
package com.banking.bmns.domain.model;

public enum NotificationStatus {
    PENDING,
    QUEUED,
    PROCESSING,
    SENT,
    DELIVERED,
    FAILED,
    RETRY_SCHEDULED,
    PERMANENTLY_FAILED,
    CANCELLED
}
```

### 2.6 Delivery Attempt
```java
package com.banking.bmns.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryAttempt {
    private Instant attemptedAt;
    private String provider;
    private boolean success;
    private int httpStatus;
    private String errorCode;
    private String errorMessage;
    private Duration latency;
    private int attemptNumber;
}
```

---

## 3. DTOs

### 3.1 Notification Request DTO
```java
package com.banking.bmns.domain.dto;

import com.banking.bmns.domain.model.NotificationChannel;
import com.banking.bmns.domain.model.NotificationType;
import com.banking.bmns.domain.model.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationRequest {
    
    @NotBlank(message = "Recipient is required")
    private String recipient;
    
    private String recipientName;
    
    @NotNull(message = "Notification type is required")
    private NotificationType type;
    
    @NotNull(message = "Priority is required")
    private Priority priority;
    
    @NotNull(message = "At least one channel is required")
    private Set<NotificationChannel> channels;
    
    private Map<String, Object> templateData;
    
    private String templateId;
    
    @NotBlank(message = "Idempotency key is required")
    private String idempotencyKey;
    
    private String correlationId;
    
    private String userId;
    private String accountId;
    private String transactionId;
    
    private String locale;
}
```

### 3.2 Notification Response DTO
```java
package com.banking.bmns.domain.dto;

import com.banking.bmns.domain.model.NotificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponse {
    private String trackingId;
    private NotificationStatus status;
    private String message;
    private Instant timestamp;
}
```

---

## 4. Core Services

### 4.1 Priority Classification Service
```java
package com.banking.bmns.service;

import com.banking.bmns.domain.dto.NotificationRequest;
import com.banking.bmns.domain.model.NotificationType;
import com.banking.bmns.domain.model.Priority;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.Map;

@Slf4j
@Service
public class PriorityClassificationService {
    
    private static final Map<NotificationType, Priority> PRIORITY_MAP = 
        new EnumMap<>(NotificationType.class);
    
    static {
        // CRITICAL - Immediate delivery required
        PRIORITY_MAP.put(NotificationType.OTP, Priority.CRITICAL);
        PRIORITY_MAP.put(NotificationType.TWO_FACTOR_AUTH, Priority.CRITICAL);
        
        // HIGH - Urgent security/fraud alerts
        PRIORITY_MAP.put(NotificationType.FRAUD_ALERT, Priority.HIGH);
        PRIORITY_MAP.put(NotificationType.LARGE_TRANSACTION, Priority.HIGH);
        
        // MEDIUM - Important transactional messages
        PRIORITY_MAP.put(NotificationType.TRANSACTION_ALERT, Priority.MEDIUM);
        PRIORITY_MAP.put(NotificationType.ACCOUNT_UPDATE, Priority.MEDIUM);
        PRIORITY_MAP.put(NotificationType.PASSWORD_RESET, Priority.MEDIUM);
        PRIORITY_MAP.put(NotificationType.LOW_BALANCE, Priority.MEDIUM);
        
        // LOW - Non-urgent messages
        PRIORITY_MAP.put(NotificationType.WELCOME, Priority.LOW);
        PRIORITY_MAP.put(NotificationType.KYC_VERIFICATION, Priority.LOW);
        PRIORITY_MAP.put(NotificationType.MARKETING, Priority.LOW);
        PRIORITY_MAP.put(NotificationType.NEWSLETTER, Priority.LOW);
    }
    
    public Priority classify(NotificationRequest request) {
        // If priority is explicitly set, use it
        if (request.getPriority() != null) {
            log.debug("Using explicit priority: {} for type: {}", 
                request.getPriority(), request.getType());
            return request.getPriority();
        }
        
        // Otherwise, determine from notification type
        Priority priority = PRIORITY_MAP.getOrDefault(
            request.getType(), 
            Priority.MEDIUM
        );
        
        log.debug("Classified notification type: {} as priority: {}", 
            request.getType(), priority);
        
        return priority;
    }
    
    public boolean isCritical(Priority priority) {
        return priority == Priority.CRITICAL;
    }
    
    public boolean requiresImmedateDelivery(Priority priority) {
        return priority == Priority.CRITICAL || priority == Priority.HIGH;
    }
}
```

### 4.2 Queue Management Service
```java
package com.banking.bmns.service;

import com.banking.bmns.domain.model.NotificationEntity;
import com.banking.bmns.domain.model.Priority;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class QueueManagementService {
    
    private final RedisTemplate<String, NotificationEntity> redisTemplate;
    private final NotificationProcessorService processorService;
    
    private static final String QUEUE_PREFIX = "notification:queue:";
    
    public void enqueue(NotificationEntity notification) {
        String queueKey = getQueueKey(notification.getPriority());
        double score = calculateScore(notification);
        
        Boolean added = redisTemplate.opsForZSet().add(queueKey, notification, score);
        
        if (Boolean.TRUE.equals(added)) {
            log.info("Enqueued notification {} to {} queue with score {}", 
                notification.getTrackingId(), 
                notification.getPriority(), 
                score);
        } else {
            log.warn("Failed to enqueue notification {}", notification.getTrackingId());
        }
    }
    
    private double calculateScore(NotificationEntity notification) {
        long baseTime = Instant.now().toEpochMilli();
        
        return switch (notification.getPriority()) {
            case CRITICAL -> baseTime; // Process immediately
            case HIGH -> baseTime + TimeUnit.SECONDS.toMillis(30);
            case MEDIUM -> baseTime + TimeUnit.MINUTES.toMillis(5);
            case LOW -> baseTime + TimeUnit.HOURS.toMillis(1);
        };
    }
    
    private String getQueueKey(Priority priority) {
        return QUEUE_PREFIX + priority.name().toLowerCase();
    }
    
    // Poll CRITICAL queue every 100ms
    @Scheduled(fixedRate = 100)
    public void processCriticalQueue() {
        processQueue(Priority.CRITICAL, 10);
    }
    
    // Poll HIGH queue every 500ms
    @Scheduled(fixedRate = 500)
    public void processHighQueue() {
        processQueue(Priority.HIGH, 20);
    }
    
    // Poll MEDIUM queue every 2 seconds
    @Scheduled(fixedRate = 2000)
    public void processMediumQueue() {
        processQueue(Priority.MEDIUM, 50);
    }
    
    // Poll LOW queue every 10 seconds
    @Scheduled(fixedRate = 10000)
    public void processLowQueue() {
        processQueue(Priority.LOW, 100);
    }
    
    private void processQueue(Priority priority, int batchSize) {
        String queueKey = getQueueKey(priority);
        long currentTime = Instant.now().toEpochMilli();
        
        Set<NotificationEntity> notifications = redisTemplate.opsForZSet()
            .rangeByScore(queueKey, 0, currentTime, 0, batchSize);
        
        if (notifications != null && !notifications.isEmpty()) {
            log.debug("Processing {} notifications from {} queue", 
                notifications.size(), priority);
            
            notifications.forEach(notification -> {
                try {
                    processorService.process(notification);
                    // Remove from queue after successful processing
                    redisTemplate.opsForZSet().remove(queueKey, notification);
                } catch (Exception e) {
                    log.error("Error processing notification {}: {}", 
                        notification.getTrackingId(), e.getMessage());
                    // Will be retried in next poll
                }
            });
        }
    }
    
    public Long getQueueDepth(Priority priority) {
        String queueKey = getQueueKey(priority);
        return redisTemplate.opsForZSet().size(queueKey);
    }
}
```

---

## 5. REST Controller

```java
package com.banking.bmns.controller;

import com.banking.bmns.domain.dto.NotificationRequest;
import com.banking.bmns.domain.dto.NotificationResponse;
import com.banking.bmns.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {
    
    private final NotificationService notificationService;
    
    @PostMapping
    @PreAuthorize("hasRole('SERVICE_ACCOUNT')")
    public ResponseEntity<NotificationResponse> sendNotification(
            @Valid @RequestBody NotificationRequest request,
            @RequestHeader("X-Service-Token") String serviceToken,
            @RequestHeader("X-Correlation-ID") String correlationId) {
        
        log.info("Received notification request for type: {}, priority: {}", 
            request.getType(), request.getPriority());
        
        NotificationResponse response = notificationService.sendNotification(request);
        
        return ResponseEntity
            .status(HttpStatus.ACCEPTED)
            .body(response);
    }
    
    @PostMapping("/batch")
    @PreAuthorize("hasRole('SERVICE_ACCOUNT')")
    public ResponseEntity<List<NotificationResponse>> sendBatch(
            @Valid @RequestBody List<NotificationRequest> requests,
            @RequestHeader("X-Service-Token") String serviceToken) {
        
        log.info("Received batch notification request with {} items", requests.size());
        
        List<NotificationResponse> responses = notificationService.sendBatch(requests);
        
        return ResponseEntity
            .status(HttpStatus.ACCEPTED)
            .body(responses);
    }
    
    @GetMapping("/{trackingId}")
    @PreAuthorize("hasRole('SERVICE_ACCOUNT')")
    public ResponseEntity<NotificationResponse> getStatus(
            @PathVariable String trackingId) {
        
        log.debug("Status check for tracking ID: {}", trackingId);
        
        NotificationResponse response = notificationService.getStatus(trackingId);
        
        return ResponseEntity.ok(response);
    }
}
```

---

## 6. Application Configuration

```yaml
# application.yml
spring:
  application:
    name: bmns-service
    version: 1.0.0
  
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:dev}
  
  kafka:
    bootstrap-servers: ${KAFKA_BROKERS:localhost:9092}
    consumer:
      group-id: bmns-consumer-group
      auto-offset-reset: earliest
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.JsonDeserializer
      properties:
        spring.json.trusted.packages: com.banking.bmns.domain
    topics:
      transaction-events: banking.transactions
      fraud-alerts: banking.fraud.alerts
      auth-events: banking.auth.events
  
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      password: ${REDIS_PASSWORD:}
      ssl: ${REDIS_SSL:false}
      timeout: 2000ms
      lettuce:
        pool:
          max-active: 20
          max-idle: 10
          min-idle: 5
    
    mongodb:
      uri: ${MONGO_URI:mongodb://localhost:27017/bmns}
      auto-index-creation: true

server:
  port: 8443
  ssl:
    enabled: true
    key-store: ${SSL_KEYSTORE_PATH:classpath:keystore.p12}
    key-store-password: ${SSL_KEYSTORE_PASSWORD}
    key-store-type: PKCS12
    key-alias: bmns-service
    client-auth: need
    trust-store: ${SSL_TRUSTSTORE_PATH:classpath:truststore.p12}
    trust-store-password: ${SSL_TRUSTSTORE_PASSWORD}

management:
  endpoints:
    web:
      exposure:
        include: health,metrics,prometheus,info
  metrics:
    export:
      prometheus:
        enabled: true
    tags:
      application: ${spring.application.name}
      environment: ${spring.profiles.active}

notification:
  enabled: true
  async:
    core-pool-size: 10
    max-pool-size: 50
    queue-capacity: 1000
  
  providers:
    email:
      primary:
        type: sendgrid
        api-key: ${SENDGRID_API_KEY}
        from: noreply@securebank.com
        from-name: SecureBank Notifications
      fallback:
        type: ses
        region: us-east-1
    
    sms:
      primary:
        type: twilio
        account-sid: ${TWILIO_SID}
        auth-token: ${TWILIO_TOKEN}
        from: ${TWILIO_PHONE_NUMBER}

resilience4j:
  circuitbreaker:
    instances:
      emailProvider:
        register-health-indicator: true
        sliding-window-size: 10
        minimum-number-of-calls: 5
        permitted-number-of-calls-in-half-open-state: 3
        wait-duration-in-open-state: 60s
        failure-rate-threshold: 50
        slow-call-duration-threshold: 5s
        slow-call-rate-threshold: 50
  
  retry:
    instances:
      notificationRetry:
        max-attempts: 3
        wait-duration: 1s
        exponential-backoff-multiplier: 2
        retry-exceptions:
          - java.io.IOException
          - org.springframework.web.client.RestClientException
  
  ratelimiter:
    instances:
      emailProvider:
        limit-for-period: 100
        limit-refresh-period: 1s
        timeout-duration: 500ms
```

This implementation guide provides production-ready code samples for the BMNS microservice with proper priority handling, queue management, and resilience patterns!
