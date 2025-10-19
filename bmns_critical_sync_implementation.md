# BMNS - Critical Message Synchronous Processing Implementation

## Overview
This document details the implementation of synchronous response handling for CRITICAL priority messages (OTP, 2FA) where the Core Banking API requires immediate confirmation of delivery success or failure.

---

## 1. Core Concept

### Synchronous Flow (CRITICAL Messages)
```
┌─────────────────┐         ┌──────────────┐         ┌──────────────┐
│ Core Banking API│  gRPC   │     BMNS     │  Send   │   Provider   │
│                 │────────▶│   Critical   │────────▶│ (Twilio/     │
│                 │         │   Endpoint   │         │  SendGrid)   │
│                 │         │   WAIT 3s    │◀────────│              │
│                 │◀────────│   timeout    │ Response│              │
│  Returns Status │ gRPC Res│              │         │              │
└─────────────────┘         └──────────────┘         └──────────────┘
     │                                                       │
     │◀─── Status: SENT/FAILED, DeliveryID, Timestamp ─────┘
     │
     └─── Can proceed with business logic (e.g., validate OTP)
```

### Asynchronous Flow (HIGH/MEDIUM/LOW Messages)
```
┌─────────────────┐         ┌──────────────┐
│ Core Banking API│  gRPC   │     BMNS     │
│                 │────────▶│              │
│                 │◀────────│              │
│  TrackingID     │ Immediate│              │
│  (gRPC response)│         │  ┌─────────┐ │
└─────────────────┘         │  │  Queue  │ │
                            │  └─────────┘ │
                            │      │       │
                            │  Async      │
                            │  Process    │
                            └──────────────┘
```

---

## 2. Service Implementation

### 2.1 Notification Service Interface
```java
package com.banking.bmns.service;

import com.banking.bmns.domain.dto.NotificationRequest;
import com.banking.bmns.domain.dto.NotificationResponse;
import com.banking.bmns.domain.dto.SyncNotificationResponse;

public interface NotificationService {
    
    /**
     * Send CRITICAL notification synchronously
     * Blocks until provider responds (max 3s)
     */
    SyncNotificationResponse sendCriticalNotificationSync(NotificationRequest request);
    
    /**
     * Send notification asynchronously
     * Returns immediately with tracking ID
     */
    NotificationResponse sendNotificationAsync(NotificationRequest request);
    
    /**
     * Get notification status
     */
    NotificationResponse getStatus(String trackingId);
}
```

### 2.2 Notification Service Implementation
```java
package com.banking.bmns.service.impl;

import com.banking.bmns.domain.dto.NotificationRequest;
import com.banking.bmns.domain.dto.SyncNotificationResponse;
import com.banking.bmns.domain.model.NotificationEntity;
import com.banking.bmns.domain.model.Priority;
import com.banking.bmns.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {
    
    private final PriorityClassificationService priorityService;
    private final TemplateService templateService;
    private final EmailProcessorService emailProcessor;
    private final SmsProcessorService smsProcessor;
    private final QueueManagementService queueService;
    private final AuditService auditService;
    
    private static final Duration CRITICAL_TIMEOUT = Duration.ofSeconds(3);
    
    @Override
    public SyncNotificationResponse sendCriticalNotificationSync(NotificationRequest request) {
        Instant startTime = Instant.now();
        String trackingId = UUID.randomUUID().toString();
        
        log.info("Processing CRITICAL notification synchronously: {}", trackingId);
        
        try {
            // Validate priority
            if (request.getPriority() != Priority.CRITICAL) {
                throw new IllegalArgumentException("Only CRITICAL priority allowed for sync endpoint");
            }
            
            // Create notification entity
            NotificationEntity notification = NotificationEntity.builder()
                .trackingId(trackingId)
                .type(request.getType())
                .priority(Priority.CRITICAL)
                .channel(request.getChannels().iterator().next())
                .recipient(request.getRecipient())
                .recipientName(request.getRecipientName())
                .templateData(request.getTemplateData())
                .userId(request.getUserId())
                .accountId(request.getAccountId())
                .transactionId(request.getTransactionId())
                .correlationId(request.getCorrelationId())
                .build();
            
            // Render template
            String content = templateService.render(notification);
            
            // Send SYNCHRONOUSLY with timeout
            CompletableFuture<SyncNotificationResponse> future = CompletableFuture.supplyAsync(() -> {
                try {
                    return processCriticalMessage(notification, content, startTime);
                } catch (Exception e) {
                    log.error("Error processing critical notification: {}", e.getMessage());
                    throw new RuntimeException("Delivery failed", e);
                }
            });
            
            // Wait with timeout
            SyncNotificationResponse response = future.get(
                CRITICAL_TIMEOUT.toMillis(), 
                TimeUnit.MILLISECONDS
            );
            
            // Audit log
            auditService.logSuccess(notification, response);
            
            log.info("CRITICAL notification sent successfully in {}ms", response.getLatencyMs());
            return response;
            
        } catch (Exception e) {
            log.error("Failed to send CRITICAL notification: {}", e.getMessage());
            
            Duration latency = Duration.between(startTime, Instant.now());
            
            return SyncNotificationResponse.builder()
                .trackingId(trackingId)
                .status(DeliveryStatus.FAILED)
                .timestamp(Instant.now())
                .latencyMs(latency.toMillis())
                .errorCode("DELIVERY_FAILED")
                .errorMessage(e.getMessage())
                .build();
        }
    }
    
    private SyncNotificationResponse processCriticalMessage(
            NotificationEntity notification, 
            String content,
            Instant startTime) {
        
        SyncNotificationResponse response;
        
        switch (notification.getChannel()) {
            case SMS -> response = smsProcessor.sendSync(notification, content);
            case EMAIL -> response = emailProcessor.sendSync(notification, content);
            default -> throw new IllegalArgumentException(
                "Unsupported channel for CRITICAL: " + notification.getChannel()
            );
        }
        
        // Calculate latency
        Duration latency = Duration.between(startTime, Instant.now());
        response.setLatencyMs(latency.toMillis());
        response.setTrackingId(notification.getTrackingId());
        response.setTimestamp(Instant.now());
        
        return response;
    }
    
    @Override
    public NotificationResponse sendNotificationAsync(NotificationRequest request) {
        String trackingId = UUID.randomUUID().toString();
        
        log.info("Processing notification asynchronously: {}", trackingId);
        
        Priority priority = priorityService.classify(request);
        
        NotificationEntity notification = NotificationEntity.builder()
            .trackingId(trackingId)
            .type(request.getType())
            .priority(priority)
            .channel(request.getChannels().iterator().next())
            .recipient(request.getRecipient())
            .recipientName(request.getRecipientName())
            .templateData(request.getTemplateData())
            .userId(request.getUserId())
            .build();
        
        // Enqueue for async processing
        queueService.enqueue(notification);
        
        return NotificationResponse.builder()
            .trackingId(trackingId)
            .status(NotificationStatus.QUEUED)
            .message("Notification queued for delivery")
            .timestamp(Instant.now())
            .build();
    }
}
```

---

## 3. Channel Processors with Sync Support

### 3.1 SMS Processor (Twilio)
```java
package com.banking.bmns.service.impl;

import com.banking.bmns.domain.dto.SyncNotificationResponse;
import com.banking.bmns.domain.model.DeliveryAttempt;
import com.banking.bmns.domain.model.NotificationEntity;
import com.banking.bmns.service.SmsProcessorService;
import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
public class TwilioSmsProcessorService implements SmsProcessorService {
    
    @Value("${notification.providers.sms.primary.account-sid}")
    private String accountSid;
    
    @Value("${notification.providers.sms.primary.auth-token}")
    private String authToken;
    
    @Value("${notification.providers.sms.primary.from}")
    private String fromNumber;
    
    @Override
    public SyncNotificationResponse sendSync(NotificationEntity notification, String content) {
        Instant start = Instant.now();
        
        log.info("Sending SMS synchronously to: {}", notification.getRecipient());
        
        try {
            // Initialize Twilio
            Twilio.init(accountSid, authToken);
            
            // Send SMS
            Message message = Message.creator(
                new PhoneNumber(notification.getRecipient()),
                new PhoneNumber(fromNumber),
                content
            ).create();
            
            Duration latency = Duration.between(start, Instant.now());
            
            // Log attempt
            DeliveryAttempt attempt = DeliveryAttempt.builder()
                .attemptedAt(Instant.now())
                .provider("twilio")
                .success(true)
                .latency(latency)
                .attemptNumber(1)
                .build();
            
            notification.addAttempt(attempt);
            
            log.info("SMS sent successfully via Twilio: {} in {}ms", 
                message.getSid(), latency.toMillis());
            
            return SyncNotificationResponse.builder()
                .status(DeliveryStatus.SENT)
                .deliveryId(message.getSid())
                .provider("twilio")
                .latencyMs(latency.toMillis())
                .build();
            
        } catch (Exception e) {
            log.error("Failed to send SMS via Twilio: {}", e.getMessage());
            
            Duration latency = Duration.between(start, Instant.now());
            
            // Log failed attempt
            DeliveryAttempt attempt = DeliveryAttempt.builder()
                .attemptedAt(Instant.now())
                .provider("twilio")
                .success(false)
                .errorMessage(e.getMessage())
                .latency(latency)
                .attemptNumber(1)
                .build();
            
            notification.addAttempt(attempt);
            
            return SyncNotificationResponse.builder()
                .status(DeliveryStatus.FAILED)
                .provider("twilio")
                .errorCode("TWILIO_ERROR")
                .errorMessage(e.getMessage())
                .latencyMs(latency.toMillis())
                .build();
        }
    }
}
```

### 3.2 Email Processor (SendGrid)
```java
package com.banking.bmns.service.impl;

import com.banking.bmns.domain.dto.SyncNotificationResponse;
import com.banking.bmns.domain.model.NotificationEntity;
import com.banking.bmns.service.EmailProcessorService;
import com.sendgrid.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
public class SendGridEmailProcessorService implements EmailProcessorService {
    
    @Value("${notification.providers.email.primary.api-key}")
    private String apiKey;
    
    @Value("${notification.providers.email.primary.from}")
    private String fromEmail;
    
    @Override
    public SyncNotificationResponse sendSync(NotificationEntity notification, String content) {
        Instant start = Instant.now();
        
        log.info("Sending email synchronously to: {}", notification.getRecipient());
        
        try {
            Email from = new Email(fromEmail);
            Email to = new Email(notification.getRecipient());
            String subject = getSubjectForType(notification.getType());
            Content emailContent = new Content("text/html", content);
            
            Mail mail = new Mail(from, subject, to, emailContent);
            
            SendGrid sg = new SendGrid(apiKey);
            Request request = new Request();
            
            request.setMethod(Method.POST);
            request.setEndpoint("mail/send");
            request.setBody(mail.build());
            
            Response response = sg.api(request);
            
            Duration latency = Duration.between(start, Instant.now());
            
            if (response.getStatusCode() >= 200 && response.getStatusCode() < 300) {
                log.info("Email sent successfully via SendGrid in {}ms", latency.toMillis());
                
                return SyncNotificationResponse.builder()
                    .status(DeliveryStatus.SENT)
                    .deliveryId(response.getHeaders().get("X-Message-Id"))
                    .provider("sendgrid")
                    .latencyMs(latency.toMillis())
                    .build();
            } else {
                log.error("SendGrid returned error: {}", response.getStatusCode());
                
                return SyncNotificationResponse.builder()
                    .status(DeliveryStatus.FAILED)
                    .provider("sendgrid")
                    .errorCode("SENDGRID_ERROR_" + response.getStatusCode())
                    .errorMessage(response.getBody())
                    .latencyMs(latency.toMillis())
                    .build();
            }
            
        } catch (IOException e) {
            log.error("Failed to send email via SendGrid: {}", e.getMessage());
            
            Duration latency = Duration.between(start, Instant.now());
            
            return SyncNotificationResponse.builder()
                .status(DeliveryStatus.FAILED)
                .provider("sendgrid")
                .errorCode("SENDGRID_EXCEPTION")
                .errorMessage(e.getMessage())
                .latencyMs(latency.toMillis())
                .build();
        }
    }
    
    private String getSubjectForType(NotificationType type) {
        return switch (type) {
            case OTP -> "Your One-Time Password (OTP)";
            case TWO_FACTOR_AUTH -> "Two-Factor Authentication Code";
            default -> "Notification from SecureBank";
        };
    }
}
```

---

## 4. gRPC Service Implementation

```java
package com.banking.bmns.grpc;

import com.banking.bmns.grpc.NotificationServiceGrpc.NotificationServiceImplBase;
import com.banking.bmns.service.NotificationService;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;

@Slf4j
@GrpcService
@RequiredArgsConstructor
public class NotificationGrpcService extends NotificationServiceImplBase {
    
    private final NotificationService notificationService;
    
    /**
     * SYNCHRONOUS RPC for CRITICAL messages (OTP, 2FA)
     * Blocks until provider responds (max 3s timeout)
     * Returns actual delivery status
     */
    @Override
    @Timed(value = "grpc.notification.critical.send", description = "Time to send critical notification via gRPC")
    public void sendCriticalNotification(
            NotificationRequest request,
            StreamObserver<SyncNotificationResponse> responseObserver) {
        
        log.info("Received CRITICAL gRPC request: type={}, recipient={}", 
            request.getType(), maskRecipient(request.getRecipient()));
        
        try {
            // Force CRITICAL priority
            NotificationRequest criticalRequest = request.toBuilder()
                .setPriority(Priority.CRITICAL)
                .build();
            
            com.banking.bmns.domain.dto.NotificationRequest serviceRequest = 
                mapToServiceRequest(criticalRequest);
            
            com.banking.bmns.domain.dto.SyncNotificationResponse serviceResponse = 
                notificationService.sendCriticalNotificationSync(serviceRequest);
            
            SyncNotificationResponse grpcResponse = mapToGrpcResponse(serviceResponse);
            
            responseObserver.onNext(grpcResponse);
            responseObserver.onCompleted();
            
            log.info("CRITICAL notification sent successfully: trackingId={}, latency={}ms", 
                grpcResponse.getTrackingId(), grpcResponse.getLatencyMs());
            
        } catch (Exception e) {
            log.error("Error processing CRITICAL gRPC request: {}", e.getMessage(), e);
            
            // Return error response instead of throwing
            SyncNotificationResponse errorResponse = SyncNotificationResponse.newBuilder()
                .setTrackingId(java.util.UUID.randomUUID().toString())
                .setStatus(DeliveryStatus.FAILED)
                .setTimestampMs(System.currentTimeMillis())
                .setErrorCode("INTERNAL_ERROR")
                .setErrorMessage(e.getMessage())
                .build();
            
            responseObserver.onNext(errorResponse);
            responseObserver.onCompleted();
        }
    }
    
    /**
     * ASYNCHRONOUS RPC for non-critical messages
     * Returns immediately with tracking ID
     */
    @Override
    @Timed(value = "grpc.notification.async.send", description = "Time to queue notification via gRPC")
    public void sendNotification(
            NotificationRequest request,
            StreamObserver<NotificationResponse> responseObserver) {
        
        log.info("Received async gRPC request: type={}, priority={}", 
            request.getType(), request.getPriority());
        
        try {
            com.banking.bmns.domain.dto.NotificationRequest serviceRequest = 
                mapToServiceRequest(request);
            
            com.banking.bmns.domain.dto.NotificationResponse serviceResponse = 
                notificationService.sendNotificationAsync(serviceRequest);
            
            NotificationResponse grpcResponse = NotificationResponse.newBuilder()
                .setTrackingId(serviceResponse.getTrackingId())
                .setStatus(mapStatus(serviceResponse.getStatus()))
                .setMessage(serviceResponse.getMessage())
                .setTimestampMs(serviceResponse.getTimestamp().toEpochMilli())
                .build();
            
            responseObserver.onNext(grpcResponse);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("Error queuing notification: {}", e.getMessage());
            responseObserver.onError(io.grpc.Status.INTERNAL
                .withDescription(e.getMessage())
                .asRuntimeException());
        }
    }
    
    @Override
    public void getStatus(
            StatusRequest request,
            StreamObserver<NotificationStatusResponse> responseObserver) {
        
        log.debug("gRPC status check for tracking ID: {}", request.getTrackingId());
        
        try {
            com.banking.bmns.domain.dto.NotificationStatusResponse serviceStatus = 
                notificationService.getStatus(request.getTrackingId());
            
            NotificationStatusResponse grpcStatus = mapToGrpcStatus(serviceStatus);
            
            responseObserver.onNext(grpcStatus);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("Error getting status: {}", e.getMessage());
            responseObserver.onError(io.grpc.Status.NOT_FOUND
                .withDescription("Notification not found")
                .asRuntimeException());
        }
    }
    
    @Override
    public void sendBatch(
            BatchRequest request,
            StreamObserver<BatchResponse> responseObserver) {
        
        log.info("Received batch gRPC request: count={}", request.getRequestsCount());
        
        try {
            List<com.banking.bmns.domain.dto.NotificationRequest> serviceRequests = 
                request.getRequestsList().stream()
                    .map(this::mapToServiceRequest)
                    .collect(Collectors.toList());
            
            com.banking.bmns.domain.dto.BatchResponse serviceResponse = 
                notificationService.sendBatch(serviceRequests);
            
            BatchResponse grpcResponse = mapToBatchResponse(serviceResponse);
            
            responseObserver.onNext(grpcResponse);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("Error processing batch: {}", e.getMessage());
            responseObserver.onError(io.grpc.Status.INTERNAL
                .withDescription(e.getMessage())
                .asRuntimeException());
        }
    }
    
    // Helper methods for mapping between protobuf and service DTOs
    private com.banking.bmns.domain.dto.NotificationRequest mapToServiceRequest(
            NotificationRequest grpcRequest) {
        // Map protobuf message to service DTO
        // Implementation details...
    }
    
    private SyncNotificationResponse mapToGrpcResponse(
            com.banking.bmns.domain.dto.SyncNotificationResponse serviceResponse) {
        return SyncNotificationResponse.newBuilder()
            .setTrackingId(serviceResponse.getTrackingId())
            .setStatus(mapDeliveryStatus(serviceResponse.getStatus()))
            .setDeliveryId(serviceResponse.getDeliveryId() != null ? serviceResponse.getDeliveryId() : "")
            .setProvider(serviceResponse.getProvider() != null ? serviceResponse.getProvider() : "")
            .setTimestampMs(serviceResponse.getTimestamp().toEpochMilli())
            .setLatencyMs(serviceResponse.getLatencyMs())
            .setErrorCode(serviceResponse.getErrorCode() != null ? serviceResponse.getErrorCode() : "")
            .setErrorMessage(serviceResponse.getErrorMessage() != null ? serviceResponse.getErrorMessage() : "")
            .build();
    }
    
    private String maskRecipient(String recipient) {
        if (recipient == null || recipient.length() < 4) {
            return "***";
        }
        return recipient.substring(0, 3) + "***" + recipient.substring(recipient.length() - 2);
    }
}
```

---

## 5. Configuration Updates

```yaml
# application.yml
notification:
  critical:
    timeout-seconds: 3
    max-retries: 2
    retry-delay-ms: 500
  
  providers:
    email:
      primary:
        type: sendgrid
        api-key: ${SENDGRID_API_KEY}
        from: noreply@securebank.com
        from-name: SecureBank
        timeout-ms: 2000  # 2 seconds for provider call
      
    sms:
      primary:
        type: twilio
        account-sid: ${TWILIO_SID}
        auth-token: ${TWILIO_TOKEN}
        from: ${TWILIO_PHONE}
        timeout-ms: 2000
```

---

## 6. Usage Example from Core Banking API

### gRPC Client Example (Java)
```java
@Service
@Slf4j
public class AuthService {
    
    @Autowired
    private NotificationServiceBlockingStub bmnsBlockingStub;
    
    public boolean sendOtpAndVerify(String userId, String phoneNumber) {
        // Generate OTP
        String otp = generateOTP();
        
        // Build gRPC request
        NotificationRequest grpcRequest = NotificationRequest.newBuilder()
            .setRecipient(phoneNumber)
            .setRecipientName(getUserName(userId))
            .setType(NotificationType.OTP)
            .setPriority(Priority.CRITICAL)
            .addChannels(Channel.SMS)
            .putTemplateData("otpCode", otp)
            .putTemplateData("validityMinutes", "5")
            .putTemplateData("customerName", getUserName(userId))
            .setUserId(userId)
            .setIdempotencyKey(UUID.randomUUID().toString())
            .setCorrelationId("auth-otp-" + UUID.randomUUID().toString())
            .setLocale("en_US")
            .build();
        
        try {
            // SYNCHRONOUS gRPC call - blocks until response (max 3s)
            SyncNotificationResponse response = bmnsBlockingStub
                .withDeadlineAfter(3, TimeUnit.SECONDS)
                .sendCriticalNotification(grpcRequest);
            
            if (response.getStatus() == DeliveryStatus.SENT) {
                log.info("OTP sent successfully via gRPC: deliveryId={}, provider={}, latency={}ms", 
                    response.getDeliveryId(),
                    response.getProvider(),
                    response.getLatencyMs());
                
                // Store OTP for verification
                storeOtpForVerification(userId, otp, response.getTrackingId());
                
                return true;
                
            } else {
                log.error("Failed to send OTP: errorCode={}, message={}", 
                    response.getErrorCode(), 
                    response.getErrorMessage());
                return false;
            }
            
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.DEADLINE_EXCEEDED) {
                log.error("OTP send timeout after 3 seconds");
            } else {
                log.error("gRPC error calling BMNS: {}", e.getStatus());
            }
            return false;
        } catch (Exception e) {
            log.error("Error calling BMNS via gRPC: {}", e.getMessage());
            return false;
        }
    }
    
    private String generateOTP() {
        return String.format("%06d", new Random().nextInt(999999));
    }
    
    private String getUserName(String userId) {
        // Fetch user name from database
        return "John Doe";
    }
    
    private void storeOtpForVerification(String userId, String otp, String trackingId) {
        // Store in Redis with 5-minute expiry
        redisTemplate.opsForValue().set(
            "otp:" + userId, 
            otp + ":" + trackingId,
            5, 
            TimeUnit.MINUTES
        );
    }
}
```

### gRPC Client Configuration
```java
@Configuration
public class GrpcClientConfig {
    
    @Value("${bmns.grpc.host}")
    private String bmnsHost;
    
    @Value("${bmns.grpc.port}")
    private int bmnsPort;
    
    @Value("${bmns.grpc.tls.cert-chain}")
    private String certChainFile;
    
    @Value("${bmns.grpc.tls.private-key}")
    private String privateKeyFile;
    
    @Value("${bmns.grpc.tls.trust-cert}")
    private String trustCertFile;
    
    @Bean
    public ManagedChannel bmnsChannel() throws SSLException {
        SslContext sslContext = GrpcSslContexts.forClient()
            .trustManager(new File(trustCertFile))
            .keyManager(
                new File(certChainFile), 
                new File(privateKeyFile)
            )
            .build();
        
        return NettyChannelBuilder
            .forAddress(bmnsHost, bmnsPort)
            .sslContext(sslContext)
            .build();
    }
    
    @Bean
    public NotificationServiceBlockingStub bmnsBlockingStub(ManagedChannel bmnsChannel) {
        return NotificationServiceGrpc.newBlockingStub(bmnsChannel)
            .withInterceptors(new AuthInterceptor());
    }
    
    @Bean
    public NotificationServiceStub bmnsAsyncStub(ManagedChannel bmnsChannel) {
        return NotificationServiceGrpc.newStub(bmnsChannel)
            .withInterceptors(new AuthInterceptor());
    }
    
    @PreDestroy
    public void shutdown() throws InterruptedException {
        if (bmnsChannel != null) {
            bmnsChannel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
        }
    }
}

// Interceptor for adding service token
class AuthInterceptor implements ClientInterceptor {
    
    @Value("${bmns.service.token}")
    private String serviceToken;
    
    @Override
    public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(
            MethodDescriptor<ReqT, RespT> method,
            CallOptions callOpts,
            Channel next) {
        
        return new ForwardingClientCall.SimpleForwardingClientCall<ReqT, RespT>(
                next.newCall(method, callOpts)) {
            
            @Override
            public void start(Listener<RespT> responseListener, Metadata headers) {
                // Add service token to metadata
                headers.put(
                    Metadata.Key.of("x-service-token", Metadata.ASCII_STRING_MARSHALLER),
                    serviceToken
                );
                super.start(responseListener, headers);
            }
        };
    }
}
```

### Application Configuration
```yaml
# application.yml (Core Banking API)
bmns:
  grpc:
    host: bmns-service.banking.svc.cluster.local
    port: 9090
    tls:
      cert-chain: /etc/ssl/certs/client-cert.pem
      private-key: /etc/ssl/certs/client-key.pem
      trust-cert: /etc/ssl/certs/ca-cert.pem
  service:
    token: ${BMNS_SERVICE_TOKEN}
```

---

## 7. Monitoring & Metrics

### Key Metrics for CRITICAL Messages
```java
@Component
public class CriticalNotificationMetrics {
    
    private final MeterRegistry registry;
    
    // Success rate
    Counter criticalSuccess = Counter.builder("notification.critical.success")
        .tag("channel", "all")
        .register(registry);
    
    // Failure rate
    Counter criticalFailure = Counter.builder("notification.critical.failure")
        .tag("channel", "all")
        .register(registry);
    
    // Latency distribution
    Timer criticalLatency = Timer.builder("notification.critical.latency")
        .description("Time to send critical notification")
        .publishPercentiles(0.5, 0.95, 0.99)
        .register(registry);
    
    // SLA compliance (< 3s)
    Counter slaBreaches = Counter.builder("notification.critical.sla.breach")
        .description("Critical notifications exceeding 3s SLA")
        .register(registry);
}
```

---

## 8. Testing

### Integration Test
```java
@SpringBootTest
@Testcontainers
class CriticalNotificationIntegrationTest {
    
    @Autowired
    private NotificationService notificationService;
    
    @Test
    void shouldSendOtpSynchronously() {
        NotificationRequest request = NotificationRequest.builder()
            .recipient("+1234567890")
            .type(NotificationType.OTP)
            .priority(Priority.CRITICAL)
            .channels(Set.of(NotificationChannel.SMS))
            .templateData(Map.of("otpCode", "123456"))
            .build();
        
        SyncNotificationResponse response = notificationService
            .sendCriticalNotificationSync(request);
        
        assertThat(response.getStatus()).isEqualTo(DeliveryStatus.SENT);
        assertThat(response.getDeliveryId()).isNotNull();
        assertThat(response.getLatencyMs()).isLessThan(3000);
    }
    
    @Test
    void shouldFailFastOnTimeout() {
        // Mock provider to delay > 3s
        
        NotificationRequest request = buildCriticalRequest();
        
        SyncNotificationResponse response = notificationService
            .sendCriticalNotificationSync(request);
        
        assertThat(response.getStatus()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(response.getErrorCode()).isNotNull();
    }
}
```

---

## Summary

✅ **CRITICAL messages (OTP, 2FA)**: Synchronous with 3s max timeout, immediate response  
✅ **HIGH/MEDIUM/LOW messages**: Asynchronous, queue-based processing  
✅ **Timeout handling**: Built-in timeout mechanism to fail-fast on delays  
✅ **Core Banking API**: Gets immediate confirmation of delivery success/failure via gRPC
