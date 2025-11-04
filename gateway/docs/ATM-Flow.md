# ⚙️ ATM ↔ CBS Session Lifecycle (Production Design)

### 0. Mutually Authenticated TLS Channel

- ATM and CBS negotiate a TLS session with **mutual certificate validation** before any API call.
- ATM presents a device certificate issued by the bank PKI; CBS presents its server certificate.
- ATM enforces:
  - Certificate chain validation against the bank’s CA bundle.
  - OCSP/CRL status check to block revoked CBS certificates.
- CBS enforces:
  - Certificate pinning on the ATM CN/SAN (per-terminal or per-region).
  - AML rules: rejects ATMs whose certs are expired, revoked, or mismatched.
- All API calls below run inside this mTLS tunnel; any TLS failure forces ATM to abort and go out-of-service.

---

### 1. Card Insertion → Auth Init

- ATM reads **cardNumber, expiryDate, cvv** from the card.
- Sends a request to CBS over the established TLS channel:

  ```http
  POST /atm/auth/init
  X-ATM-Cert-Serial: 50444FD2A1
  {
    "atmId": "ATM1234",
    "cardNumber": "5234567890123456",
    "expiry": "12/28",
    "cvv": "123"
  }
  ```

- CBS validates:
  - ATM certificate matches onboarding record (terminal registry lookup by serial/SAN).
  - Mutual TLS session fingerprint equals onboarding fingerprint to mitigate MITM.

---

### 2. Card Details Fetch

- CBS verifies card status, expiry, and ATM entitlements.
- On success, it returns masked card/account data for on-screen confirmation:

  ```json
  {
    "cardHolderName": "R. Sharma",
    "accountType": "SAVINGS",
    "accountNumber": "78012421422",
    "cardNumber": "523456******3456",
    "expiryDate": "12/12/2028",
    "cardStatus": "ACTIVE",
    "cardType": "DEBIT",
    "status": "PENDING_PIN"
  }
  ```

- CBS logs the request binding `{atmId, tlsSessionId, deviceCertThumbprint}` so downstream fraud engines can correlate.

---

### 3. PIN Capture → Session Creation

- ATM prompts the user, encrypts PIN block via HSM, and calls:

  ```http
  POST /atm/auth/pin
  X-ATM-Cert-Serial: 50444FD2A1
  {
    "atmId": "ATM1234",
    "cardNumber": "5234567890123456",
    "pin": "4321"
  }
  ```

- CBS actions:
  - Decrypt and validate PIN via HSM.
  - Cross-check account status, fraud signals, and daily limits.
  - Bind ATM ID to the TLS session context.
- On approval, CBS issues an **ATM session** persisted server-side:

  ```json
  {
    "sessionId": "cb5b1d90-f81d-11ef-8eb1-0242ac110003",
    "expiresIn": 180,
    "accountId": "ACCT-100392"
  }
  ```

---

### 4. ATM Session Token Handling

- ATM stores only the opaque `sessionToken` in volatile memory.
- Every request includes `sessionToken`, `atmId`, and is replay-protected by the existing TLS channel.
- The token is cleared as soon as the card session ends or the ATM resets.

---

### 5. Transaction Submission with Idempotency

- For monetary operations (withdraw, deposit, transfers), ATM generates a **UUID idempotency key (atmId::sessionId::idempotencyKey)** per user action and sends it as a header. 
- Example withdraw call:

  ```http
  POST /atm/withdraw
  Idempotency-Key: 6f5d0c88-4a4c-43ec-94f0-af6e4a51d7c5
  {
    "sessionToken": "cb5b1d90-f81d-11ef-8eb1-0242ac110003",
    "atmId": "ATM1234",
    "amount": 2000
  }
  ```

- CBS processing:
  - Validates session (`sessionId ↔ atmId ↔ tlsSessionId`).
  - Checks an idempotency store (Redis/PostgreSQL) keyed by `atmId + Idempotency-Key`.
  - If key is new, processes transaction, commits to core banking, then stores `{status, coreTxnId, response}` with a TTL (e.g., 24h).
  - If key already exists, **skips reprocessing** and returns the cached response to the ATM to avoid duplicate debits.
- ATM keeps the key only for the active interaction and regenerates it for the next transaction.

---

### 6. Continuous Session Validation

- Each CBS endpoint enforces:
  - Session still active (`lastAccess + timeout > now`).
  - Token is bound to same TLS client cert fingerprint.
  - Optional geofencing / velocity checks per ATM.
- On success, it executes the request and refreshes `lastAccessTime`.
- On failure, CBS responds with:

  ```json
  { "error": "SESSION_EXPIRED" }
  ```

- ATM must then eject the card and display the appropriate message.

---

### 7. Session Tear-Down

- When the user finishes or times out, ATM submits:

  ```http
  POST /atm/session/end
  Idempotency-Key: 8acd608e-5f13-4d76-8dd5-f72b5d8a3d2a
  {
    "sessionToken": "cb5b1d90-f81d-11ef-8eb1-0242ac110003",
    "atmId": "ATM1234"
  }
  ```

- CBS:
  - Purges session state and idempotency keys with no further use.
  - Logs the final TLS session fingerprint for audit.
  - Returns `{"status": "SESSION_CLOSED"}`; ATM then ejects the card.
- If the ATM crashes mid-session, CBS auto-expires the session after TTL and idempotency keys stay valid until their retention window lapses (prevents accidental retries on reboot).

