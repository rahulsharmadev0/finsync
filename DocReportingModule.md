# DocReportingModule

---

## 1. Purpose

`DocReportingModule` is a **pure Java, synchronous reporting module** responsible for **PDF generation** using **JasperReports**.

It is intentionally:

- **NOT a standalone microservice**
- **NOT responsible for data fetching**
- **NOT responsible for authorization**
- **NOT responsible for delivery (email / HTTP)**

Its only job is to:

> **Convert approved data into a PDF byte array using precompiled Jasper templates.**

---

## 2. Where to Use

### Customer Flows

- User requests **transaction statement** for a specific time period
  → System generates PDF
  → System emails PDF to user

- User requests **account summary PDF**
  → System generates PDF
  → System emails PDF to user

### Employee Flows

- Employee portal requests **transaction statement PDF**
  → System returns response **with PDF bytes**

- Employee portal requests **account summary PDF**
  → System returns response **with PDF bytes**

📌 **Important:**
All authorization, masking, and data eligibility decisions are completed **before** invoking this module.

---

## 3. Responsibilities (Strict Scope)

`DocReportingModule` **MUST**:

1. Resolve the correct **`.jasper` template** from a **versioned template folder**
2. Enforce **template naming & versioning strategy**
3. Fill the template with the provided **data source**
4. Generate a **PDF**
5. Return the PDF as a **byte[]**

`DocReportingModule` **MUST NOT**:

- Query databases
- Call external services
- Send emails
- Log audit events
- Decide masking rules

---

## 7. Internal Structure (Logical)

```
DocReportingModule
├── TemplateResolver
├── TemplateRegistry
├── JasperEngine
├── DataBinder
├── PdfGenerator
└── ThreadPoolExecutor
```

---

## 4. Template Strategy (FINALIZED)

### 4.1 Template Type

- **Only `.jasper` files are used at runtime**
- `.jrxml` exists only in:

  - source control
  - template build pipeline

---

### 4.2 Template Folder Structure

```
templates/
└── <document_type>/
    └── <version>/
       ├── <document_type>.jasper
       ├── assets/ (optional)

```

📌 Rules:

- Folder name = `document_type`
- Version folders are immutable
- New change = new version folder
- No overwriting existing templates

Template Naming Convention Examples:

- `account_opening_form.jasper`
- `transaction_statement.jasper`

---

## 5. Data Model / DTO Strategy

### Ownership

- `DocReportingModule` has **its own DTOs**
- DTOs are **document-specific**
- DTOs are **flattened & Jasper-friendly**

## 6. JasperReports Usage Rules

- Templates are **precompiled**
- Jasper compilation NEVER happens at runtime
- Compiled reports are:

  - cached in memory
  - reused across requests

- Fonts are preloaded
- Locale & timezone are explicit inputs

---

## 6. Performance & Concurrency Strategy

### Threading

- Module uses an **internal thread pool**
- Caller remains synchronous
- Thread pool size is configurable

### Batch Processing

- Supports:

  - bulk statement generation
  - employee batch exports

- Caller controls batching strategy
- Module only focuses on rendering efficiency

📌 This keeps concurrency predictable and safe.

---

## 7. Error Handling Strategy

### Fail-Fast Conditions

- Template not found
- Template version invalid
- Required fields missing
- Jasper rendering error

### Error Philosophy

> **Rendering errors are technical failures, not business failures.**

The caller decides:

- retry
- fallback
- user message

---

## 8. Logging Guidelines

Inside the module:

- Technical logs only
- No customer identifiers
- No sensitive data
- Correlation ID passed from caller

Audit logging is **explicitly outside scope**.

## 9. Future-Proofing (Intentional)

This module is designed so that:

- It can later be wrapped by a microservice
- Template registry can move to object storage
- Execution can become async without API change

But **today**, it remains:

> **Simple, synchronous, reliable**

---

Eg. of Transaction Statement Data:

```json
{
  "accountNumber": "1234567890",
  "accountHolderName": "John Doe",
  "accountType": "Savings",
  "address": "123 Main St, Anytown, USA",
  "periodFrom": "2023-01-01",
  "periodTo": "2023-12-31",
  "branchName": "Main Branch",
  "branchAddress": "123 Main St, Anytown, USA",
  "branchPhone": "123-456-7890",
  "branchEmail": "mainbranch@example.com",
  "IFSCCode": "HDFC0000001",
  "NomineeRegistered": true,
  "currency": "INR",
  "transactions": [
    {
      "date": "2023-01-01",
      "narration": "UPI/MANISH KUMAR/1234567890",
      "referenceNumber": "1234567890",
      "transactionType": "CREDIT",
      "amount": 1000.0,
      "balance": 1000.0
    },
    {
      "date": "2023-01-02",
      "narration": "UPI/MANISH KUMAR/1234567890",
      "referenceNumber": "1234567890",
      "transactionType": "DEBIT",
      "amount": 1000.0,
      "balance": 0.0
    }
  ]
}
```
