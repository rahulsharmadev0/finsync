# Fund Transfer Flow Verification Report

## 1. Executive Summary

The investigation into the Fund Transfer flow reveals that the feature is **partially implemented and currently non-functional**. Significant gaps exist in both the Frontend (UI logic) and Backend (External transfer routing and Audit logging). The expected flow cannot be completed in the current state of the codebase.

## 2. Flow Analysis

### Step 1 & 2: User Interface (Frontend)

**Expected**: User enters details on Page 1 (Account, IFSC) -> Clicks Continue -> enters (Amount, Remarks) on Page 2 -> Clicks Send -> Pin Entry on Page 3 -> Transaction Completion.
**Current State**:

- **ZUL Files**: `fund-transfer.zul` exist and define the visual layout correctly.
- **Controller Logic**: `FundTransferComposer.java` handles the visibility & control of the Numpad and Keyboard for input fields, and responsible for collecting data from the user and navigate to next page.
- **Critical Gaps**:
  - **No Navigation Logic**: There is no event handler for the "Continue" button on Page 1. Clicking it does nothing. There is no Page 2 and Page 3.

### Step 3: API / Backend Entry

**Expected**: UI sends gRPC request to Gateway.
**Current State**:

- **gRPC Service**: `AtmGrpcServiceImpl.java` is correctly set up to handle `transfer` requests. It delegates to `transactionService.transfer`.
- **Gap**: Since the UI never sends the request (due to missing submit logic), this endpoint is not reachable from the app.

### Step 4: Backend Processing Logic (Gateway)

**Expected Backend-Level Flow**:

1. **Issuer Bank Identification**

   - Bank identifies **Issuer Bank** of the card (Sender side)

2. **Routing Decision Matrix**

### ✅ **Case A – Internal Transfer**

- Issuer Bank = **Our Bank**
- Receiver Bank = **Our Bank**
- ➜ Process internally
- ❌ No Card Network involved

### ✅ **Case B – Internal Issuer, External Receiver**

- Issuer Bank = **Our Bank**
- Receiver Bank ≠ **Our Bank**
- ➜ Send request to **Card Network**
- ➜ Card Network routes to Receiver Bank
- ➜ Map Card Network response back to ATM
- ➜ **Do NOT credit locally**
- ➜ Record audit event

### ✅ **Case C – External Issuer, Internal Receiver**

- Issuer Bank ≠ **Our Bank**
- Receiver Bank = **Our Bank**
- ➜ Send request to **Card Network**
- ➜ On success, **credit receiver account locally**
- ➜ Record audit event

### ✅ **Case D – External Issuer, External Receiver**

- Issuer Bank ≠ **Our Bank**
- Receiver Bank ≠ **Our Bank**
- ➜ Send request to **Card Network**
- ➜ Do **NOT** credit locally
- ➜ Map response back to ATM
- ➜ Record audit event

**Current State**:

- **Orchestration**: `AtmTransactionService.java` attempts to determine if the transfer is Internal or External.
- **Internal Transfer**: Logic exists in `InternalTransferStep` to move funds between local accounts.
- **External Transfer**:
  - `AtmTransactionService` has logic to detecting external cards (`isExternalCard`), but the logic for detecting external _recipients_ (`isExternalRecipient`) is hardcoded to return `false`.
  - `ExternalTransferStep` is a placeholder that returns `Service Unavailable`.
- **Card Network Integration**: `CardNetworkClient` exists and implements the gRPC calls to the Card Network logic, but it is **not wired** into the `AtmTransactionService` or `ExternalTransferStep`.

### Step 9: Audit Logging

**Expected**: `external_audit_events` table is populated for transactions involving the card network.

**Purpose of `external_audit_events`:**
Records all transaction events where **Card Network participation exists**, regardless of debit or credit responsibility.

It is a generic Card Network orchestration step that can be reused by any ATM transaction that requires interaction with an external payment network.
Transactions Supported by ExternalTransferStep

The same step can be reused for multiple ATM operations, including but not limited to:

- Fund Transfer
- Cash Withdrawal
- Cash Deposit
- PIN Change
- Balance Enquiry (if network-dependent)
- Mini Statement
- Card Validation / Authorization

`Any operation that requires Card Network involvement must pass through this step.`

**Current State**:

- **Entity**: `ExternalAuditEvent` class exists.
- **Logic**: There is **no code** in the Gateway service that creates or saves `ExternalAuditEvent` records. The repository is unused in the business logic.
