```mermaid
%% BMNS Microservice Architecture Diagram
%% Use this with Mermaid.js or VS Code Mermaid extension

graph TB
    subgraph "Core Banking System"
        CBS[Core Banking API<br/>Spring Boot]
        AUTH[Auth Service]
        TXN[Transaction Service]
        FRAUD[Fraud Detection]
        ACC[Account Service]
    end

    subgraph "Event Streaming Layer"
        KAFKA[Apache Kafka<br/>Event Bus]
        KAFKA_TXN[Topic: banking.transactions]
        KAFKA_FRAUD[Topic: banking.fraud.alerts]
        KAFKA_AUTH[Topic: banking.auth.events]
    end

    subgraph "BMNS Microservice - API Gateway"
        MTLS[mTLS Gateway<br/>Service Token Validator]
        GRPC[gRPC API<br/>:9090]
    end

    subgraph "BMNS Core - Priority Classification"
        CLASSIFIER[Priority Classifier]
        SYNC_ROUTE[Synchronous Route<br/>CRITICAL Only]
        P0[CRITICAL Queue<br/>OTP, 2FA<br/>SYNC Response]
        P1[HIGH Queue<br/>Fraud Alerts]
        P2[MEDIUM Queue<br/>Transaction Alerts]
        P3[LOW Queue<br/>Marketing]
    end

    subgraph "BMNS Core - Queue Management"
        REDIS[(Redis Sorted Sets<br/>Priority Queues)]
        SCHEDULER[Queue Scheduler<br/>Polling: 100ms]
    end

    subgraph "BMNS Core - Template Engine"
        TEMPLATE[Template Service<br/>Thymeleaf/FreeMarker]
        TBANK[Banking Templates<br/>OTP, Txn, Fraud]
        I18N[i18n Support<br/>EN, HI, ES]
    end

    subgraph "BMNS Core - Channel Processors"
        EMAIL_PROC[Email Processor<br/>Worker Pool]
        SMS_PROC[SMS Processor<br/>Worker Pool]
        PUSH_PROC[Push Processor<br/>Worker Pool]
        WEBHOOK_PROC[Webhook Processor<br/>Worker Pool]
    end

    subgraph "External Providers"
        SENDGRID[SendGrid<br/>Primary Email]
        SES[AWS SES<br/>Fallback Email]
        TWILIO[Twilio SMS<br/>Primary SMS]
        SNS[AWS SNS<br/>Fallback SMS]
        FCM[Firebase FCM<br/>Push Notifications]
    end

    subgraph "BMNS Data Store"
        MONGO[(MongoDB<br/>Audit Logs)]
    end

    %% Connections
    AUTH --> KAFKA
    TXN --> KAFKA
    FRAUD --> KAFKA
    ACC --> KAFKA
    
    KAFKA --> KAFKA_TXN
    KAFKA --> KAFKA_FRAUD
    KAFKA --> KAFKA_AUTH
    
    KAFKA_TXN --> MTLS
    KAFKA_FRAUD --> MTLS
    KAFKA_AUTH --> MTLS
    
    CBS --> MTLS
    
    MTLS --> GRPC
    
    GRPC --> CLASSIFIER
    
    CLASSIFIER --> SYNC_ROUTE
    CLASSIFIER --> P1
    CLASSIFIER --> P2
    CLASSIFIER --> P3
    
    SYNC_ROUTE -.Direct Sync.-> EMAIL_PROC
    SYNC_ROUTE -.Direct Sync.-> SMS_PROC
    
    P0 --> REDIS
    P1 --> REDIS
    P2 --> REDIS
    P3 --> REDIS
    
    REDIS --> SCHEDULER
    
    SCHEDULER --> TEMPLATE
    
    TEMPLATE --> TBANK
    TEMPLATE --> I18N
    
    TEMPLATE --> EMAIL_PROC
    TEMPLATE --> SMS_PROC
    TEMPLATE --> PUSH_PROC
    TEMPLATE --> WEBHOOK_PROC
    
    EMAIL_PROC --> SENDGRID
    EMAIL_PROC --> SES
    SMS_PROC --> TWILIO
    SMS_PROC --> SNS
    PUSH_PROC --> FCM
    WEBHOOK_PROC --> SENDGRID
    
    %% Synchronous response flow for CRITICAL messages
    SENDGRID -.Success/Failure Response.-> SYNC_ROUTE
    TWILIO -.Success/Failure Response.-> SYNC_ROUTE
    SYNC_ROUTE -.Sync Response.-> GRPC
    GRPC -.gRPC Response.-> CBS
    
    CLASSIFIER --> MONGO
    EMAIL_PROC --> MONGO
    SMS_PROC --> MONGO
```