# ZK ATM App (Client App)

Frontend UI for ZK-based ATM that talks to the Banking API Gateway (auth, account lookup, withdrawal/deposit, transfers, ...etc) via REST (OAuth2/JWT) using Spring WebClient.

Why Spring WebClient

- Non-blocking, reactive, well-suited for modern Java UIs.
- Simple integration in ZK apps (pure Java).

## Banking API Gateway:

API Gateway → BVE validation flow (improved)

```text
API Gateway
    ↓ (validate request + propagate correlationId)
→ BVE.validate(txn)  [sync-by-default; optional async with callback]
    ↓
├─ if VALID:
│    → BOS.execute(txn)  (idempotent, retries, circuit-breaker)
│    → return 200 / success to caller
│
├─ if INVALID:
│    → return appropriate error (4xx/403/422) to caller
│    → include failure reasons (policy ids, messages) in response
│
└─ always (finally):
      → LamService.enqueueAudit(txn, result)  (async, durable: Kafka)
      → emit metrics/traces (latency, policy-fail counts)
```

## Banking System Flow

```
Client App → API Gateway
  ↓
Banking Validation Engine (BVE)
  • Verify account exists
  • Check balance
  • Check daily/monthly limits
  • Fraud & AML rules
  • Device/IP/Geo validation
  → If all OK: forward to Banking Operations System (BOS)
  → Else: deny + push alert to Audit/Logs/Mail Service
  ↓
Banking Operations System (BOS)
  • Perform actual debit/credit (ACID)
  • Return success or failure
  ↓
Logs + Audit + Mail Service
  • Kafka consumer
  • Insert audit trail + send alert mail
```

# Banking Validation Engine (BVE)

Bankers should be able to define, modify, and test policies without coding. These policies are then automatically applied by the Validation Engine for transactions.

How Drools fits in:

- Drools is a Business Rule Management System (BRMS).
- Bankers can define rules in decision tables, DSLs, or a web UI (Drools Workbench).
- Rules are executed automatically against incoming transactions.

---

# Application Level Implementation

## **1️⃣ High-Level Architecture of BVE**

```
             +--------------------------+
             |  Banking Channels        |
             | (ATM / NetBanking / API)|
             +-----------+--------------+
                         |
                         v
             +-----------+---------------+
             | Transaction API Layer     |
             |  (Spring Boot REST API)   |
             +-----------+---------------+
                         |
                         v
             +-----------+---------------+
             | Validation Orchestrator   |
             |  (Core BVE Service)       |
             +-----------+---------------+
                         |
      +------------------+------------------+
      |                                     |
+-----v-----+                       +-------v-------+
| PolicyLoader|                     |RuleExecutor   |
|(SQL + Redis)|                     |(Drools Engine)|
+-----+-----+                       +-------+-------+
      |                                     |
      +------------------+------------------+
                         |
                         v
             +-----------+---------------+
             | Aggregator & Response      |
             | (Final decision: APPROVED /|
             | REJECTED / FLAGGED)        |
             +-----------+---------------+
                         |
                         v

```

---

## **2️⃣ Component Responsibilities**

| Component                   | Responsibility                                                          |
| --------------------------- | ----------------------------------------------------------------------- |
| **Validation Orchestrator** | Coordinates execution of all relevant policies                          |
| **PolicyLoader**            | Loads policies from SQL, caches them in Redis, updates cache on changes |
| **RuleExecutor**            | Executes rules using **Drools engine**                                  |
| **Aggregator & Response**   | Collects results from all validators, determines final decision         |

---

## **3️⃣ Main Interfaces**

### **a) PolicyValidator.java**

```java
public interface PolicyValidator {
    ValidationResult validate(Transaction transaction, Policy policy);
    String getName();
}
```

---

### **b) PolicyLoader.java**

```java
public interface PolicyLoader {
    Policy getPolicy(String policyId);
    List<Policy> getAllPolicies();
    void reloadPolicy(String policyId); // reload specific policy
}
```

---

### **c) RuleExecutor.java**

```java
public interface RuleExecutor {
    void execute(Transaction transaction, List<Policy> policies);
}
```

- **Implementation:** Will use **Drools KieSession** to execute all rules.

---

### **d) ValidationOrchestrator.java**

```java
public interface ValidationOrchestrator {
    ValidationResult validate(Transaction transaction);
}
```

- Combines **PolicyLoader** + **RuleExecutor** + **Aggregator**.

---

### **e) Aggregator.java**

```java
public interface Aggregator {
    ValidationResult aggregateResults(List<ValidationResult> results);
}
```

- Decides the **final transaction status** (APPROVED / REJECTED / FLAGGED).

---

### **f) ValidationResult.java**

```java
public class ValidationResult {
    private boolean passed;
    private List<String> failedPolicies; // list of failed policy names
    private String finalStatus; // APPROVED / REJECTED / FLAGGED
    // getters & setters
}
```

---

### **g) Transaction.java**

```java
public class Transaction {
    private String transactionId;
    private String accountId;
    private String accountType;
    private double amount;
    private String accountStatus; // e.g., APPROVED, REJECTED, REVIEW
    // getters & setters
}
```

---

### **h) Policy.java**

```java
public class Policy {
    private String policyId;
    private String type;
    private String rules; // Could be DRL / JSON / DSL
    private boolean critical; // fail-fast flag
    // getters & setters
}
```

---

## **4️⃣ Flow**

1. **Transaction received** via API → sent to **ValidationOrchestrator**.
2. **PolicyLoader** loads relevant policies from **Redis / SQL**.
3. **RuleExecutor** executes rules using **Drools**.
4. **Aggregator** collects results and determines final **transaction status**.

---

## Transaction

Represents a single financial transaction associated with an account.

- `transactionId`: Globally unique identifier.
- `amount`: Monetary amount (fixed-point for precision).
- `senderId`: sender account id
- `receiverId`: receiver account id
- `type`: Transaction type (e.g., PAYMENT, REFUND, TRANSFER).
- `channelType`: Origin (e.g., ATM, ONLINE).
- `channelId`: Channel-specific identifier.
- `geoLocation`: Optional geospatial data.
- `timestamp`: Creation/processing time with timezone.
- `status`: Outcome state (e.g., APPROVED, DECLINED).

## Policy

Encapsulates rules governing transaction decisions.

- `policyId`: Unique identifier.
- `label`: (e.g., FRAUD_DETECTION, LIMIT_CHECK).
- `rules`: Machine-readable logic (DSL, JSON, etc.).
- `critical`: True if failure blocks transaction.

## ValidationResult

Outcome after evaluating a transaction against policies.

- `passed`: True if validation passed.
- `failedPolicies`: Failed policy details (ID, rules, reasons).
- `status`: Disposition (e.g., APPROVED, REJECTED).

---

## Banking Mail Service

One univeral mail service capable to do these feature.

1. otp send on mail and phone no.
2. Froad detection mail.
3. Transaction mail.

---

## Core Banking API Gateway

1. Debit, credit & transfer (ACID)
2. Managing balance
3. Issusing showing card like ATM (debit), cradit card
4. ATM pin change service
5. account detail fetch. ..etc.

---

## ATM Ui interface

user-friendly ATM UX for common banking operations:
ATM Software:

- Cash Deposit
- Cash Withdrawal
- Balance Inquiry
- Transaction/Bank Statement
- PIN Change
- Fund Transfer
