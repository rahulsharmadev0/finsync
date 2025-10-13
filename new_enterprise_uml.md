# Enterprise Banking Platform - UML Diagrams

## 1. Enhanced Class Diagram - Core Domain Model

```mermaid
classDiagram
    %% Aggregate Roots
    class Transaction {
        -TransactionId id
        -CorrelationId correlationId
        -AccountId senderId
        -AccountId receiverId
        -Money amount
        -Currency currency
        -TransactionType type
        -TransactionMetadata metadata
        -TransactionContext context
        -TransactionStatus status
        -List~TransactionEvent~ events
        -AuditInfo auditInfo
        +validate(List~Policy~) ValidationResult
        +approve(String, String) void
        +reject(String, String) void
        +flag(String, FlagType) void
        +canTransition(TransactionStatus) boolean
        +getDomainEvents() List~TransactionEvent~
    }

    class Policy {
        -PolicyId id
        -PolicyMetadata metadata
        -PolicyConfiguration configuration
        -PolicyScope scope
        -PolicySchedule schedule
        -PolicyVersion version
        -PolicyStatus status
        +isApplicable(Transaction) boolean
        +isCritical() boolean
        +isActive() boolean
    }

    %% Value Objects
    class TransactionId {
        -String value
        +equals(Object) boolean
        +hashCode() int
    }

    class Money {
        -BigDecimal amount
        -Currency currency
        +add(Money) Money
        +subtract(Money) Money
        +isGreaterThan(Money) boolean
        +isLessThan(Money) boolean
    }

    class TransactionMetadata {
        -ChannelType channelType
        -String channelId
        -String deviceId
        -GeoLocation geoLocation
        -String ipAddress
        -OffsetDateTime timestamp
    }

    class PolicyConfiguration {
        -String ruleArtifact
        -Map~String,Object~ parameters
        -boolean failFast
        -int priority
        -Duration timeout
    }

    class PolicyScope {
        -Set~ChannelType~ channels
        -Set~TransactionType~ transactionTypes
        -Set~String~ customerSegments
        -Set~String~ regions
        +matches(Transaction) boolean
    }

    %% Results
    class ValidationResult {
        -ValidationStatus status
        -List~PolicyEvaluation~ evaluations
        -ValidationSummary summary
        -ValidationMetrics metrics
        +isApproved() boolean
        +isRejected() boolean
        +requiresReview() boolean
        +getDecisionRationale() String
    }

    class PolicyEvaluation {
        -PolicyId policyId
        -String policyLabel
        -EvaluationResult result
        -String reason
        -Map~String,Object~ evidence
        -Duration executionTime
        -int confidence
    }

    %% Relationships
    Transaction "1" *-- "1" TransactionId
    Transaction "1" *-- "1" Money
    Transaction "1" *-- "1" TransactionMetadata
    Transaction "1" --> "*" Policy : validates against
    Policy "1" *-- "1" PolicyConfiguration
    Policy "1" *-- "1" PolicyScope
    ValidationResult "1" *-- "*" PolicyEvaluation
    PolicyEvaluation "*" --> "1" Policy : evaluates
```

## 2. Service Layer Architecture

```mermaid
classDiagram
    %% Application Services
    class TransactionValidationService {
        <<interface>>
        +validateAsync(Transaction) CompletableFuture~ValidationResult~
        +validate(Transaction) ValidationResult
        +preValidate(Transaction) PreValidationResult
    }

    class TransactionExecutionService {
        <<interface>>
        +execute(Transaction, ValidationResult) ExecutionResult
        +executeAsync(Transaction) CompletableFuture~ExecutionResult~
        +compensate(Transaction) void
    }

    class TransactionLifecycleService {
        <<interface>>
        +initiateTransaction(Transaction) void
        +approveTransaction(TransactionId, ApprovalContext) void
        +rejectTransaction(TransactionId, RejectionReason) void
        +flagForReview(TransactionId, ReviewReason) void
        +getStatus(TransactionId) TransactionStatus
    }

    %% Domain Services
    class PolicyEvaluationService {
        <<interface>>
        +evaluate(Transaction, Policy) PolicyEvaluation
        +evaluateBatch(Transaction, List~Policy~) List~PolicyEvaluation~
        +evaluateCondition(Policy, Transaction) boolean
    }

    class PolicySelectionService {
        <<interface>>
        +selectApplicablePolicies(Transaction) List~Policy~
        +selectByChannel(ChannelType) List~Policy~
        +selectByTransactionType(TransactionType) List~Policy~
        +buildPolicyChain(Transaction) PolicyChain
    }

    class ResultAggregationService {
        <<interface>>
        +aggregate(List~PolicyEvaluation~) ValidationResult
        +aggregateWithWeights(List~PolicyEvaluation~, Map) ValidationResult
        +hasFailedCriticalPolicy(List~PolicyEvaluation~) boolean
    }

    class DecisionExplainabilityService {
        <<interface>>
        +generateExplanation(ValidationResult) ExplanationReport
        +generateHumanReadableReason(ValidationResult) String
        +generateEvidencePackage(ValidationResult) Map
    }

    %% Relationships
    TransactionValidationService --> PolicySelectionService : uses
    TransactionValidationService --> PolicyEvaluationService : uses
    TransactionValidationService --> ResultAggregationService : uses
    TransactionValidationService --> DecisionExplainabilityService : uses
    TransactionExecutionService --> TransactionLifecycleService : updates
```

## 3. Repository Pattern

```mermaid
classDiagram
    %% Repository Interfaces
    class PolicyRepository {
        <<interface>>
        +findById(PolicyId) Optional~Policy~
        +findAll() List~Policy~
        +findByStatus(PolicyStatus) List~Policy~
        +findByScope(PolicyScope) List~Policy~
        +findActiveByChannelAndType(ChannelType, TransactionType) List~Policy~
        +save(Policy) Policy
        +delete(PolicyId) void
        +saveVersion(Policy) Policy
        +getVersionHistory(PolicyId) List~PolicyVersion~
    }

    class TransactionRepository {
        <<interface>>
        +findById(TransactionId) Optional~Transaction~
        +findByAccountId(AccountId) List~Transaction~
        +findByStatus(TransactionStatus) List~Transaction~
        +findByDateRange(OffsetDateTime, OffsetDateTime) List~Transaction~
        +save(Transaction) Transaction
        +updateStatus(TransactionId, TransactionStatus) void
        +sumAmountByAccountAndDateRange(AccountId, OffsetDateTime, OffsetDateTime) BigDecimal
    }

    class AuditRepository {
        <<interface>>
        +recordEvent(AuditEvent) void
        +findByTransactionId(TransactionId) List~AuditEvent~
        +findByUserId(String) List~AuditEvent~
        +findByDateRange(OffsetDateTime, OffsetDateTime) List~AuditEvent~
    }

    %% JPA Implementations
    class JpaPolicyRepository {
        -EntityManager em
        +findById(PolicyId) Optional~Policy~
        +save(Policy) Policy
    }

    class JpaTransactionRepository {
        -EntityManager em
        +findById(TransactionId) Optional~Transaction~
        +save(Transaction) Transaction
    }

    %% Relationships
    PolicyRepository <|.. JpaPolicyRepository : implements
    TransactionRepository <|.. JpaTransactionRepository : implements
```

## 4. Strategy Pattern - Policy Executors

```mermaid
classDiagram
    class PolicyExecutor {
        <<interface>>
        +supports(PolicyType) boolean
        +execute(Transaction, Policy) PolicyEvaluation
    }

    class DroolsRuleExecutor {
        -KieSession session
        +supports(PolicyType) boolean
        +execute(Transaction, Policy) PolicyEvaluation
        -compileRules(Policy) void
    }

    class MLModelExecutor {
        -ModelRegistry registry
        -FeatureExtractor featureExtractor
        +supports(PolicyType) boolean
        +execute(Transaction, Policy) PolicyEvaluation
        -loadModel(String) Model
    }

    class ScriptExecutor {
        -ScriptEngine engine
        +supports(PolicyType) boolean
        +execute(Transaction, Policy) PolicyEvaluation
        -compileScript(String) CompiledScript
    }

    class PolicyExecutorFactory {
        -List~PolicyExecutor~ executors
        +getExecutor(PolicyType) PolicyExecutor
        +registerExecutor(PolicyExecutor) void
    }

    PolicyExecutor <|.. DroolsRuleExecutor : implements
    PolicyExecutor <|.. MLModelExecutor : implements
    PolicyExecutor <|.. ScriptExecutor : implements
    PolicyExecutorFactory --> PolicyExecutor : creates
```

## 5. Chain of Responsibility - Validation Chain

```mermaid
classDiagram
    class ValidationHandler {
        <<abstract>>
        #ValidationHandler next
        +setNext(ValidationHandler) void
        +handle(Transaction) ValidationResult
        #doHandle(Transaction)* ValidationResult
    }

    class AccountExistenceValidator {
        -AccountService accountService
        #doHandle(Transaction) ValidationResult
    }

    class BalanceValidator {
        -AccountService accountService
        #doHandle(Transaction) ValidationResult
    }

    class LimitsValidator {
        -LimitsService limitsService
        #doHandle(Transaction) ValidationResult
    }

    class FraudValidator {
        -FraudDetectionService fraudService
        #doHandle(Transaction) ValidationResult
    }

    class SanctionsValidator {
        -SanctionsScreeningService screeningService
        #doHandle(Transaction) ValidationResult
    }

    class ValidationChainBuilder {
        +buildStandardChain() ValidationHandler
        +buildCustomChain(List~ValidationHandler~) ValidationHandler
    }

    ValidationHandler <|-- AccountExistenceValidator
    ValidationHandler <|-- BalanceValidator
    ValidationHandler <|-- LimitsValidator
    ValidationHandler <|-- FraudValidator
    ValidationHandler <|-- SanctionsValidator
    ValidationChainBuilder --> ValidationHandler : creates
```

## 6. Sequence Diagram - Complete Transaction Flow

```mermaid
sequenceDiagram
    participant Client
    participant Gateway as API Gateway
    participant Auth as Auth Service
    participant TxnAPI as Transaction API
    participant ValSvc as ValidationService
    participant PolSel as PolicySelection
    participant PolEval as PolicyEvaluation
    participant RuleEngine as Rule Engine
    participant Agg as Aggregator
    participant ExecSvc as ExecutionService
    participant BOS as Banking Ops
    participant EventBus as Event Bus
    participant Audit as Audit Service
    participant Cache as Redis Cache

    Client->>Gateway: POST /api/v1/transactions
    Gateway->>Auth: Validate JWT Token
    Auth-->>Gateway: Token Valid
    
    Gateway->>TxnAPI: Create Transaction
    TxnAPI->>ValSvc: validateAsync(transaction)
    
    par Parallel Policy Selection
        ValSvc->>Cache: Get Active Policies
        Cache-->>ValSvc: Cache Hit/Miss
        
        alt Cache Miss
            ValSvc->>PolSel: selectApplicablePolicies(txn)
            PolSel-->>ValSvc: List<Policy>
            ValSvc->>Cache: Cache Policies
        end
    end
    
    ValSvc->>PolEval: evaluateBatch(txn, policies)
    
    loop For Each Policy
        PolEval->>RuleEngine: execute(txn, policy)
        RuleEngine-->>PolEval: PolicyEvaluation
    end
    
    PolEval-->>ValSvc: List<PolicyEvaluation>
    ValSvc->>Agg: aggregate(evaluations)
    Agg-->>ValSvc: ValidationResult
    
    alt Approved
        ValSvc->>ExecSvc: executeAsync(transaction)
        ExecSvc->>BOS: debit/credit accounts
        BOS-->>ExecSvc: ExecutionResult
        ExecSvc->>EventBus: TransactionApprovedEvent
    else Rejected
        ValSvc->>EventBus: TransactionRejectedEvent
    else Flagged
        ValSvc->>EventBus: TransactionFlaggedEvent
    end
    
    EventBus->>Audit: Record Audit Trail
    EventBus->>Notification: Send Notification
    
    ValSvc-->>TxnAPI: ValidationResult
    TxnAPI-->>Gateway: HTTP Response
    Gateway-->>Client: Transaction Response
```

## 7. Component Diagram - Infrastructure Layer

```mermaid
graph TB
    subgraph Application Layer
        TxnSvc[Transaction Service]
        ValSvc[Validation Service]
        ExecSvc[Execution Service]
    end

    subgraph Infrastructure Layer
        subgraph Persistence
            JPA[JPA Repositories]
            Redis[Redis Cache]
            Flyway[DB Migrations]
        end
        
        subgraph Messaging
            KafkaProducer[Kafka Producer]
            KafkaConsumer[Kafka Consumer]
        end
        
        subgraph Rules
            Drools[Drools Engine]
            RuleRepo[Rule Repository]
        end
        
        subgraph External
            FraudAPI[Fraud Detection API]
            SanctionsAPI[Sanctions API]
            LimitsAPI[Limits API]
        end
        
        subgraph Security
            Vault[HashiCorp Vault]
            OAuth[OAuth2 Server]
        end
    end

    subgraph Data Stores
        PostgreSQL[(PostgreSQL)]
        RedisCluster[(Redis Cluster)]
        KafkaCluster[(Kafka Cluster)]
    end

    TxnSvc --> JPA
    ValSvc --> Redis
    ValSvc --> Drools
    ExecSvc --> KafkaProducer
    
    JPA --> PostgreSQL
    Redis --> RedisCluster
    KafkaProducer --> KafkaCluster
    KafkaConsumer --> KafkaCluster
    
    ValSvc --> FraudAPI
    ValSvc --> SanctionsAPI
    ValSvc --> LimitsAPI
    
    TxnSvc --> Vault
    TxnSvc --> OAuth
```

## 8. Deployment Diagram - Kubernetes

```mermaid
graph TB
    subgraph Ingress
        LB[Load Balancer]
        WAF[WAF]
    end

    subgraph K8s Cluster
        subgraph API Tier
            API1[API Pod 1]
            API2[API Pod 2]
            API3[API Pod 3]
        end
        
        subgraph Service Tier
            Val1[Validation Pod 1]
            Val2[Validation Pod 2]
            Exec1[Execution Pod 1]
            Exec2[Execution Pod 2]
        end
        
        subgraph Worker Tier
            Worker1[Event Worker 1]
            Worker2[Event Worker 2]
        end
        
        subgraph Config
            ConfigMap[ConfigMap]
            Secrets[Secrets]
        end
    end

    subgraph Data Tier
        PG[PostgreSQL HA]
        RedisHA[Redis Cluster]
        Kafka[Kafka Cluster]
    end

    subgraph Observability
        Prometheus[Prometheus]
        Grafana[Grafana]
        Jaeger[Jaeger]
        ELK[ELK Stack]
    end

    LB --> WAF
    WAF --> API1
    WAF --> API2
    WAF --> API3
    
    API1 --> Val1
    API2 --> Val2
    API1 --> Exec1
    API2 --> Exec2
    
    Val1 --> PG
    Val2 --> PG
    Val1 --> RedisHA
    Val2 --> RedisHA
    
    Exec1 --> Kafka
    Exec2 --> Kafka
    Worker1 --> Kafka
    Worker2 --> Kafka
    
    API1 -.-> ConfigMap
    API1 -.-> Secrets
    Val1 -.-> Prometheus
    Exec1 -.-> Jaeger
```

## 9. State Diagram - Transaction Lifecycle

```mermaid
stateDiagram-v2
    [*] --> Initiated: Create
    
    Initiated --> Validating: Submit
    
    Validating --> Approved: All policies pass
    Validating --> Rejected: Critical policy fails
    Validating --> Flagged: Non-critical failure
    Validating --> ValidationError: Technical error
    
    Flagged --> UnderReview: Auto-escalate
    UnderReview --> Approved: Manual approval
    UnderReview --> Rejected: Manual rejection
    
    Approved --> Executing: Process
    Executing --> Completed: Success
    Executing --> Failed: Execution error
    
    Failed --> Compensating: Rollback
    Compensating --> Cancelled: Rollback complete
    
    Rejected --> [*]
    Cancelled --> [*]
    Completed --> [*]
    ValidationError --> [*]
```

## 10. Entity Relationship Diagram

```mermaid
erDiagram
    TRANSACTION ||--o{ TRANSACTION_EVENT : generates
    TRANSACTION ||--o{ AUDIT_TRAIL : has
    TRANSACTION }o--|| ACCOUNT : sender
    TRANSACTION }o--|| ACCOUNT : receiver
    TRANSACTION ||--|| VALIDATION_RESULT : produces
    
    VALIDATION_RESULT ||--o{ POLICY_EVALUATION : contains
    POLICY_EVALUATION }o--|| POLICY : evaluates
    
    POLICY ||--o{ POLICY_VERSION : versioned
    POLICY }o--|| POLICY_TEMPLATE : based_on
    POLICY ||--o{ POLICY_SCOPE : has
    POLICY ||--o{ POLICY_SCHEDULE : has
    
    ACCOUNT ||--o{ TRANSACTION_LIMIT : has
    ACCOUNT ||--|| CUSTOMER : belongs_to
    
    CUSTOMER ||--o{ CUSTOMER_SEGMENT : classified
    
    TRANSACTION {
        uuid id PK
        uuid sender_id FK
        uuid receiver_id FK
        decimal amount
        string currency
        string type
        string status
        timestamp created_at
    }
    
    POLICY {
        uuid id PK
        string label
        string type
        string status
        int priority
        jsonb configuration
        timestamp effective_from
        timestamp effective_to
    }
    
    VALIDATION_RESULT {
        uuid id PK
        uuid transaction_id FK
        string status
        jsonb summary
        jsonb metrics
        timestamp validated_at
    }
    
    ACCOUNT {
        uuid id PK
        uuid customer_id FK
        string account_number
        string type
        string status
        decimal balance
    }
```

## 11. Use Case Diagram - Extended

```mermaid
graph TB
    subgraph Actors
        Banker[Banker]
        Ops[Operations Team]
        Auditor[Auditor]
        Compliance[Compliance Officer]
        Developer[Developer]
        Customer[Customer]
    end
    
    subgraph System Capabilities
        UC1((Manage Policies))
        UC2((Process Transaction))
        UC3((Review Flagged Txns))
        UC4((Generate Reports))
        UC5((Monitor System))
        UC6((Audit Trail))
        UC7((Configure Limits))
        UC8((Test Policies))
        UC9((Deploy Policies))
        UC10((Access APIs))
    end
    
    Banker --> UC1
    Banker --> UC8
    Banker --> UC9
    
    Ops --> UC3
    Ops --> UC5
    Ops --> UC7
    
    Auditor --> UC6
    Auditor --> UC4
    
    Compliance --> UC1
    Compliance --> UC4
    
    Developer --> UC10
    
    Customer --> UC2
    
    UC1 --> UC8
    UC8 --> UC9
    UC2 --> UC6
    UC5 --> UC6
```

---

## Summary

These UML diagrams provide:

✅ **Class Diagrams** - Core domain model with relationships
✅ **Service Architecture** - Layered service interactions
✅ **Repository Pattern** - Data access abstraction
✅ **Design Patterns** - Strategy, Chain of Responsibility, Factory
✅ **Sequence Diagrams** - Complete transaction flow
✅ **Component Diagrams** - Infrastructure organization
✅ **Deployment Diagrams** - Kubernetes architecture
✅ **State Diagrams** - Transaction lifecycle
✅ **ERD** - Database schema
✅ **Use Cases** - Actor interactions

All diagrams use **Mermaid** syntax for easy rendering in Markdown viewers and documentation platforms.
