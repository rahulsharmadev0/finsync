# Banking Platform UML Views

## 1. Context Diagram (C4 Level 1)
```mermaid
graph TB
  subgraph Clients
    A[Retail App]
    B[ATM]
    C[Partner API]
  end
  A --> G[API Gateway]
  B --> G
  C --> G
  G -->|Authenticate| D[Identity & Access]
  G -->|Validate| E[Banking Validation Engine]
  G -->|Execute| F[Banking Operations System]
  E -->|Policies| H[(Policy Catalog SQL/Redis)]
  E -->|Events| I[(Kafka Event Mesh)]
  F -->|Ledger| J[(Core Ledger DB)]
  I --> K[Audit & Logging]
  I --> L[Analytics Platform]
  I --> M[Notification Service]
  C <-->|Sandbox APIs| N[Partner Portal]
```

## 2. Component Diagram (BVE Focus)
```mermaid
graph LR
  subgraph Channel Layer
    API[Transaction REST API]
  end
  subgraph Orchestration Layer
    VO[Validation Orchestrator]
    AG[Decision Aggregator]
  end
  subgraph Policy Layer
    PL[Policy Loader]
    RE[Rule Executor (Drools)]
    PC[(Policy Cache Redis)]
    PS[(Policy Store SQL)]
  end
  subgraph Execution Layer
    BOS[Banking Operations Service]
  end
  subgraph Observability
    AU[Audit Writer]
    LO[Log Streamer]
  end

  API --> VO
  VO --> PL
  PL --> PC
  PL --> PS
  VO --> RE
  RE --> AG
  AG --> BOS
  AG --> AU
  AU --> LO
```

## 3. Sequence Diagram (Validation & Booking)
```mermaid
sequenceDiagram
  participant Client
  participant APIGW as API Gateway
  participant BVE as Validation Orchestrator
  participant PL as Policy Loader
  participant RE as Rule Executor
  participant AG as Aggregator
  participant BOS as Banking Operations
  participant AUD as Audit Stream

  Client->>APIGW: POST /transactions
  APIGW->>BVE: validate(transaction)
  BVE->>PL: fetchPolicies(channel, product)
  PL-->>BVE: policySet
  BVE->>RE: execute(policySet, transaction)
  RE-->>BVE: ruleResults
  BVE->>AG: aggregate(ruleResults)
  AG-->>BVE: decision(APPROVED/REJECTED)
  alt decision == APPROVED
    BVE->>BOS: execute(transaction)
    BOS-->>BVE: bookingResult
  end
  BVE->>AUD: publish(decision, policyVersion)
  BVE-->>APIGW: response(decision)
  APIGW-->>Client: HTTP 200/422
```

## 4. Class Diagram (Core Model)
```mermaid
classDiagram
  class Transaction {
    +String transactionId
    +String senderId
    +String receiverId
    +Decimal amount
    +ChannelType channelType
    +TxnStatus status
    +OffsetDateTime timestamp
  }
  class Policy {
    +String policyId
    +String label
    +PolicyType type
    +boolean critical
    +String ruleArtifact
  }
  class ValidationResult {
    +boolean passed
    +DecisionStatus status
    +List~PolicyFailure~ failures
  }
  class PolicyFailure {
    +String policyId
    +String reason
    +Map~String,String~ evidence
  }
  class PolicyCatalog {
    +Policy getPolicy(String)
    +List~Policy~ findPolicies(Transaction)
  }
  class ValidationOrchestrator {
    +ValidationResult validate(Transaction)
  }
  class RuleExecutor {
    +List~PolicyFailure~ execute(Transaction, List~Policy~)
  }

  Transaction --> ValidationResult
  PolicyCatalog --> Policy
  ValidationOrchestrator --> Transaction
  ValidationOrchestrator --> PolicyCatalog
  ValidationOrchestrator --> RuleExecutor
  ValidationResult --> PolicyFailure
```

## 5. Deployment Diagram
```mermaid
graph TB
  subgraph Region A
    subgraph K8s Cluster
      API1[API Gateway Pod]
      BVE1[BVE Pod]
      BOS1[BOS Pod]
      AUX1[Auxiliary Services]
    end
    subgraph Data Plane
      SQL[(PostgreSQL HA)]
      REDIS[(Redis Cluster)]
      KAFKA[(Managed Kafka)]
      VAULT[(Secrets Vault)]
    end
  end
  subgraph Region B (DR)
    K8sDR[K8s Warm Cluster]
    SQLDR[(PostgreSQL Replica)]
    REDISDR[(Redis Replica)]
    KAFKADR[(Kafka Mirror)]
  end

  API1 --> BVE1
  BVE1 --> BOS1
  BVE1 --> SQL
  BVE1 --> REDIS
  BVE1 --> KAFKA
  BOS1 --> SQL
  AUX1 --> KAFKA
  VAULT --> BVE1
  SQL -. async replicate .-> SQLDR
  REDIS -. replica .-> REDISDR
  KAFKA -. mirror .-> KAFKADR
  K8s Cluster -. failover .-> K8sDR
```

## 6. Use Case Diagram
```mermaid
graph TB
  subgraph Actors
    Banker
    Auditor
    Partner
  end
  subgraph System
    UC1((Manage Policies))
    UC2((Process Transaction))
    UC3((Review Audit Trails))
    UC4((Access Sandbox APIs))
    UC5((Monitor SLOs))
  end
  Banker --> UC1
  Banker --> UC5
  Auditor --> UC3
  Partner --> UC4
  UC2 --> UC3
  UC1 --> UC2
  UC5 --> UC2
```
