- Amount Transfer Microservice,
  - Money Transfer Synchronously (ACID)
  - Logs, Alerts, Fraud Audit
    - Mail to the Debitor Account Holder

(Logs Audit + Mail Service) Microservice (SMTP)

## Data Flow Between Microservices

```
      ┌───────────────────────────────┐
      │   Amount Transfer Service     │
      │  (Synchronous + ACID)         │
      └──────────────┬────────────────┘
                     │
             Kafka Event (txn)
                     │
      ┌──────────────┴────────────────┐
      │  Logs + Audit + Mail Service  │
      │ (Kafka Consumer + SMTP Mail)  │
      └──────────────┬────────────────┘
                     │
             📧 Send Mail to Debitor
                     │
             🧾 Insert Audit Log (MySQL)
```

---

✅ Where Redis Use

- Frequently Accessed Data e.g., cached customer profile, ATM status, currency rates.
- Rate Limits / OTP Counters
- Pre-Transaction State eg. You can store quick lookup data to reduce DB load.
- Distributed Locks

❌ Where Redis should not be used

- Account Balances － Data in Redis can be lost on restart, eviction, or network split → broken consistency.
- Ledger / Transaction History － Must be immutable, durable, and auditable — only SQL or blockchain-grade storage fits.
- Cross-Service Coordination － Redis replication ≠ ACID consistency; can lead to race conditions.

```
            ┌──────────────────────────┐
            │       ATM Machine UI     │
            │   (ZK Framework - Web)   │
            └───────────┬──────────────┘
                        │
               HTTP / REST APIs
                        │
            ┌───────────┴────────────┐
            │  Java Business Logic   │
            │ (Core Banking Engine)  │
            └───────────┬────────────┘
                        │
                        │   Async Events
                        ▼
                 ┌───────────────┐
                 │   Kafka Bus   │
                 │ (Logs, Alerts,│
                 │  Fraud, Audit)│
                 └───────────────┘
                        │
        ┌────────────────────────────────┐
        │       Consumers (Java Apps)    │
        │  - Transaction Logger          │
        │  - Fraud Detection Engine      │
        │  - Notification Service        │
        └────────────────────────────────┘
                        │
                        ▼
             ┌───────────────────┐
             │      MySQL DB     │
             │ Accounts, Cards,  │
             │ Transactions, etc │
             └───────────────────┘
                        │
                        ▼
             ┌───────────────────┐
             │      Redis Cache  │
             │   Session, Tokens │
             │   ATM States      │
             └───────────────────┘
```

## What to encrypt

- Customer PINs → Never store plaintext.
- Passwords → For online banking.
- Account numbers / Card numbers → Especially if stored outside the main ledger.
- Transaction logs → Sensitive info in Kafka or audit logs.
- Sensitive configuration files (API keys, certificates).

| Layer           | What to Encrypt        | Algorithm / Method             |
| --------------- | ---------------------- | ------------------------------ |
| Data at Rest    | PINs                   | Hash + Salt (bcrypt/Argon2)    |
| Data at Rest    | Account/Card numbers   | AES-256                        |
| Data in Transit | API calls              | TLS 1.3                        |
| Data in Transit | Kafka messages         | SSL + optional AES per message |
| Integrity       | Transactions           | RSA/ECDSA Signatures           |
| Cache           | Sensitive session data | AES-256 (optional)             |
| Database        | Full DB                | TDE                            |

---
## TODO Work
- Database schema
- ATM Software:
  - Cash Deposit
  - Cash Withdrawal
  - Balance Inquiry
  - Transaction/Bank Statement 
  - PIN Change
  - Fund Transfer

----

# ATM Software Design (Frontend ATM Client)

This document describes a complete frontend design for an ATM client application. The ATM client is a thin, secure UI-layer that interacts with a Banking API Gateway. The gateway handles authentication, business logic, ACID transactions, and persistence. The frontend focuses on user interaction, device I/O (card reader, PIN pad, cash dispenser, cash acceptor, receipt printer), session lifecycle, and resilient API usage.

## Goals
- Provide secure, user-friendly ATM UX for common banking operations:
        - Card Insert / Read
        - PIN Entry and Verification
        - Cash Withdrawal
        - Cash Deposit (envelope or cash-acceptor)
        - Balance Inquiry
        - Fund Transfer (to another account or external)
        - PIN Change
        - Print/Email Receipt
- Keep the frontend stateless where possible; rely on Gateway for durability.
- Ensure security (PIN never stored, secure channels, HSM/PIN pad integration).
- Provide robust recovery for network failures and hardware errors.

## High-level Architecture

ATM Client (ZK Java UI)  <-->  Banking API Gateway  <-->  Core Banking Services

Key pieces on the ATM device:
- Device Manager: abstracts card reader, PIN pad, dispenser, acceptor, printer, touchscreen
- UI Module: ZK pages for screens and flows
- Session Manager: session tokens, TTL, inactivity timeout
- Network Layer: HTTP client with TLS, retries, exponential backoff, idempotency keys
- Local Audit Store: short-lived encrypted log for device errors and last N transactions (sent to gateway when available)

ASCII overview:

```
         [ATM Device]
         ┌────────────────────────────┐
         │ UI (ZK)                    │
         │ Device Manager (card/PIN)  │
         │ Session Manager            │
         │ Local Audit (encrypted)    │
         │ Network Layer (TLS, retry) │
         └───────────┬────────────────┘
                                                         │ HTTPS (mTLS/TLS)
                                                         ▼
         ┌────────────────────────────┐
         │ Banking API Gateway        │
         │ - Auth, Routing, Rate-Limit│
         │ - Idempotency, Logging     │
         │ - WAF / edge security      │
         └───────────┬────────────────┘
                                                         │ Internal APIs / MQ
                                                         ▼
         [Core Banking Services]
```

## Primary design contracts (tiny contract)
- Inputs: card track data, PIN entry, amount, destination account (for transfer), device events
- Outputs: HTTP JSON responses from Banking API; device commands (dispense cash, print)
- Success modes: API returns success + final settlement message; frontend updates UI and triggers hardware action
- Failure modes: network errors, insufficient funds, hardware faults, PIN failures (retry limits)

## ATM Session lifecycle
1. Card inserted / tapped -> Device Manager reads card PAN (or token) and sends masked PAN to Gateway
2. Gateway returns a short session token and required KDF / challenge (if used)
3. User enters PIN on secure PIN pad (PIN does NOT go through UI, it is encrypted in PIN pad and sent to Gateway/HSM as a PIN block)
4. Gateway verifies PIN and returns customer profile and list of accounts
5. User selects operation and completes flow
6. On card removal or timeout, session is closed and a session-close event posted to Gateway

## UI Screens & Flows (high level)
- Welcome / Insert Card
        - Visual + tactile cues
        - Show language selection
- PIN Entry
        - On-screen text instructing use of PIN pad
        - Retry counter visible but not revealing sensitive info
        - On PIN block verification failure: show 'Invalid PIN' and remaining attempts
- Main Menu
        - Withdraw | Deposit | Balance | Transfer | PIN Change | Mini Statement | Help
- Withdraw flow
        - Choose account
        - Choose amount or custom amount
        - Confirm -> call Gateway /withdraw endpoint
        - Show 'Please wait' while transaction pending
        - On success: dispense cash, print/offer receipt
        - On device dispense error: attempt recovery, roll-back via gateway if possible
- Deposit flow
        - If cash-acceptor: prompt user to insert cash -> acceptor counts -> Gateway /deposit call -> confirm
        - If envelope: show instructions then call /deposit/envelope
- Transfer flow
        - Select source account, enter destination (IBAN/Account No.), amount, confirm, call /transfer
- PIN Change flow
        - Old PIN verification via PIN pad, enter new PIN twice, call /pin-change (HSM)

## API Contract (Banking API Gateway)

Notes:
- All calls are HTTPS/TLS 1.3. Client authenticates using mTLS or device signing cert.
- PINs are handled by secure PIN pad and submitted as PIN blocks to gateway; frontend never sees PIN plaintext.
- All state-changing requests include idempotency-key header (UUIDv4) to protect against retries.

Common headers
- Authorization: Bearer <session-token>
- X-Device-Id: <device-uuid>
- X-Idempotency-Key: <uuid>
- Content-Type: application/json

Endpoints (examples):

1) POST /api/v1/sessions/start
Request:
{
        "cardToken": "<maskedPanOrToken>",
        "entryMode": "chip|magstripe|contactless",
        "deviceId": "atm-001",
        "locale": "en_US"
}

Response (200):
{
        "sessionToken": "ey...",
        "expiresIn": 120,
        "customerId": "C12345",
        "accounts": [ {"accountId":"A1","type":"checking","mask":"****1234"} ]
}

2) POST /api/v1/sessions/pin-verify
Request: (PIN block from PIN pad)
{
        "sessionToken": "...",
        "pinBlock": "<hex-iso-9564-pinblock>",
        "pinKeyId": "hsm-key-1"
}

Response (200): { "status":"OK","accounts":[...] }
On failure: 401 with {"error":"INVALID_PIN","remainingAttempts":2}

3) POST /api/v1/withdraw
Request:
{
        "sessionToken":"...",
        "accountId":"A1",
        "amount": 20000, // in minor units (cents / paise)
        "currency":"INR",
        "dispenseOptions": {"notes":"mixed|single"}
}

Response (200):
{
        "transactionId":"T-uuid",
        "status":"PENDING|COMPLETED|FAILED",
        "message":"Dispensing cash",
        "balance": 1234500
}

4) POST /api/v1/deposit
Request depends on acceptor
{
        "sessionToken":"...",
        "accountId":"A1",
        "amount": 50000,
        "depositType":"cash|envelope",
}

Response: {"transactionId":"T-uuid","status":"COMPLETED","balance":...}

5) POST /api/v1/transfer
Request:
{
        "sessionToken":"...",
        "fromAccountId":"A1",
        "toAccountNumber":"1234567890",
        "toBankCode":"BANKXXX",
        "amount":100000,
        "narration":"payment"
}

Response: {"transactionId":"T-uuid","status":"COMPLETED","message":"Transfer queued"}

6) POST /api/v1/pin-change
Request:
{
        "sessionToken":"...",
        "oldPinBlock":"...",
        "newPinBlock":"...",
        "pinKeyId":"hsm-key-1"
}

Response: {"status":"OK"}

7) GET /api/v1/accounts/{accountId}/balance
Response: {"available": 500000, "ledger": 505000, "currency":"INR"}

8) POST /api/v1/sessions/end
Request: { "sessionToken":"...", "cardRemoved": true }

Response: 200 OK

Error model (common JSON):
{
        "errorCode": "INSUFFICIENT_FUNDS|INVALID_PIN|DEVICE_ERROR|NETWORK|AUTH",
        "message": "Human readable",
        "retryable": true|false,
        "details": { ... }
}

Idempotency & retries
- For withdraw/deposit/transfer, frontend must send X-Idempotency-Key. If a network timeout occurs, the client can query /api/v1/transactions/{idempotencyKey} to find the result instead of resubmitting.

## Security & PIN handling
- PIN entry is performed on an approved, tamper-evident PIN pad. The PIN pad produces an ISO 9564 PIN block encrypted under a Master Key in HSM.
- The ATM device should use mTLS with a device certificate to authenticate to the Banking API Gateway.
- All network traffic over TLS 1.3. Use strong cipher suites only.
- Encrypt local logs and audit store with device-level key. Keys rotated using KMS.
- PCI DSS and local regulations must be followed (never display full PAN, use PAN truncation, log masking).

## Hardware Integration points
- Card Reader: detect insert/remove, read track data, chip EMV flow
- PIN Pad: secure entry, PIN block
- Dispenser: dispense command / status / jam handling
- Acceptor: count notes and report denominations
- Printer: print receipt
- Camera (optional): for kiosk monitoring

## Error handling & Recovery
- Network failure mid-transaction:
        - Use idempotency key and query transaction status when network restored.
        - If the gateway returns a success AFTER network drop, show "Transaction completed" and reconcile local audit.
- Dispense jam after gateway returned success:
        - Mark transaction as completed on gateway, display "Contact branch" and trigger remote support event.
        - Gateway / Operations dashboard should provide a reversal or manual remediation workflow.
- Cash acceptance mismatch (acceptor counted different amount): call gateway /deposit/confirm with counted amount.

## Edge cases and concurrency
- Race: two simultaneous withdraw attempts -> Gateway serializes by account lock and idempotency
- Counterfeit / counterfeit detection: acceptor should signal potential counterfeit and abort
- Partial hardware failures: keep session open to allow cancellation or reattempt; if impossible, close session securely

## Data persisted on the ATM device
- Minimal and encrypted only:
        - Device certificate
        - Last N encrypted audit events (to be uploaded periodically)
        - Terminal configuration
- No PINs, no full PANs, no unencrypted sensitive PII

## Observability
- Emit events to Gateway/Monitoring:
        - Session start/end, card removed, device health heartbeats
        - Transaction events (with masked PAN)
        - Hardware faults with codes
- Local metrics (exposed to Ops): CPU, memory, dispenser cycles, jam rate

## Testing & QA
- Unit tests: UI flows, state machine transitions, network layer idempotency handling
- Integration tests: simulate gateway responses; test successful, partial, and failing flows
- Hardware in the loop: test with emulator and real devices for PIN pad, dispenser, acceptor
- Security testing: verify PIN never leaves HSM, mTLS validation, cert rotation tests

## UX Accessibility & Localization
- Multi-language support; translations driven by gateway locale
- High-contrast UI and voice prompts for accessibility
- Timeout warnings and clear instructions for errors

## Example client-side retry logic (pseudo)
1. Send request with X-Idempotency-Key
2. On timeout -> call GET /api/v1/transactions/by-idempotency/{key}
3. If not found and safe to retry -> resend once with same idempotency-key

## Operational concerns
- Software update strategy: signed binary packages, automatic/controlled rollouts
- Remote telemetry and remote command for disabling a terminal
- Support/maintenance mode triggerable by Ops with strong auth

## Sample HTTP flow for Withdraw (end-to-end)
1) POST /api/v1/sessions/start -> get sessionToken
2) PIN pad -> send pin-block to /sessions/pin-verify
3) POST /api/v1/withdraw (with idempotency key)
4) Wait for success; if success then call device.dispense(notes) and print
5) POST /api/v1/sessions/end

## Minimal API spec (OpenAPI hint)
- Produce an OpenAPI 3.0 spec for the Gateway that includes securitySchemes: mTLS, bearerAuth, and example responses. This allows automatic SDK and contract tests.

## Next steps / Roadmap
1. Finalize API Gateway contract and produce OpenAPI spec
2. Implement a lightweight ATM Device Manager SDK (Java) that wraps hardware calls and exposes async events to UI
3. Implement integration test harness that can emulate gateway and hardware
4. PCI and security audit plan
