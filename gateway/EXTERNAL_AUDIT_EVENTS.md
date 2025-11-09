# External Audit Events - Design & Implementation

## Problem Statement
When our bank facilitates transactions where we're NOT the system of record (e.g., ATM service for external cards, UPI between external parties), we need an audit trail without creating duplicate financial transaction records.

## Solution: `external_audit_events` Table

### Design Principles
1. **Minimalistic** - Only essential fields for audit and compliance
2. **Generic** - Works for ATM, UPI, Card Network, POS, and future channels
3. **Non-financial** - Tracks service facilitation, not financial transactions
4. **Efficient** - Indexed for fast queries and reporting

## Table Schema

```sql
CREATE TABLE external_audit_events (
    event_id VARCHAR(100) PRIMARY KEY,           -- Unique event ID (e.g., ATM-xxx-xxx)
    channel_type VARCHAR(50) NOT NULL,           -- ATM, UPI, CARD_NETWORK, POS, etc.
    channel_id VARCHAR(100) NOT NULL,            -- ATM ID, UPI VPA, POS terminal, etc.
    operation_type VARCHAR(50) NOT NULL,         -- WITHDRAWAL, DEPOSIT, TRANSFER, PAYMENT
    external_reference_id VARCHAR(200) NOT NULL, -- Card Network/UPI transaction ID
    request_payload TEXT,                        -- JSON request sent to external system
    response_payload TEXT,                       -- JSON response from external system
    status VARCHAR(20) NOT NULL,                 -- SUCCESS, FAILED, PENDING, TIMEOUT, DECLINED
    related_account_id VARCHAR(50) NULL,         -- Optional: if one party is our customer
    remarks VARCHAR(500),                        -- Brief description
    processing_time_ms BIGINT,                   -- Processing duration
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    -- Indexes for performance
    INDEX idx_channel (channel_type, channel_id),
    INDEX idx_external_ref (external_reference_id),
    INDEX idx_related_account (related_account_id),
    INDEX idx_created_at (created_at),
    INDEX idx_status (status)
);
```

## Use Cases

### 1. Inter-Bank ATM Transfer
**Scenario**: Customer with external bank card uses our ATM to transfer funds

```
Sender Bank: External (e.g., HDFC)
Receiver Bank: External (e.g., ICICI)
Our Role: ATM service provider
```

**What Gets Created**:
- ❌ **NO** transaction record (we don't own either account)
- ✅ **YES** external audit event:
  ```json
  {
    "event_id": "ATM-a1b2c3d4-e5f6",
    "channel_type": "ATM",
    "channel_id": "ATM-BLR-001",
    "operation_type": "TRANSFER",
    "external_reference_id": "CN-TXN-123456",
    "status": "SUCCESS",
    "related_account_id": null,
    "remarks": "ATM facilitation service - Inter-bank transfer"
  }
  ```

### 2. Inter-Bank Transfer - We Are Sender
**Scenario**: Our customer transfers to external bank account

```
Sender Bank: Us (e.g., our customer ACCT-001)
Receiver Bank: External (e.g., ICICI)
Our Role: Sender bank
```

**What Gets Created**:
- ❌ **NO** transaction record NOW (wait for Card Network callback/settlement)
- ✅ **YES** external audit event:
  ```json
  {
    "event_id": "ATM-x7y8z9-abc123",
    "channel_type": "ATM",
    "channel_id": "ATM-BLR-001",
    "operation_type": "TRANSFER",
    "external_reference_id": "CN-TXN-789012",
    "status": "SUCCESS",
    "related_account_id": "ACCT-001",  // Our customer
    "remarks": "Inter-bank debit via Card Network - Awaiting settlement"
  }
  ```

### 3. Inter-Bank Transfer - We Are Receiver
**Scenario**: External bank customer transfers to our customer

```
Sender Bank: External (e.g., HDFC)
Receiver Bank: Us (e.g., our customer ACCT-002)
Our Role: Receiver bank
```

**What Gets Created**:
- ❌ **NO** transaction record NOW (wait for Card Network callback/settlement)
- ✅ **YES** external audit event:
  ```json
  {
    "event_id": "ATM-def456-ghi789",
    "channel_type": "ATM",
    "channel_id": "ATM-BLR-001",
    "operation_type": "TRANSFER",
    "external_reference_id": "CN-TXN-345678",
    "status": "SUCCESS",
    "related_account_id": "ACCT-002",  // Our customer
    "remarks": "Inter-bank credit via Card Network - Awaiting settlement"
  }
  ```

## Benefits

### 1. No Duplicate Transactions ✅
- **Before**: Created transaction record immediately → Card Network callback created another → **DUPLICATES**
- **After**: Only external audit event → Card Network callback creates the authoritative transaction → **NO DUPLICATES**

### 2. Complete Audit Trail ✅
- Every transaction facilitation is tracked
- Request/response payloads preserved for debugging
- Processing time captured for performance monitoring
- External reference ID for reconciliation

### 3. Clear Separation of Concerns ✅
- `transaction` table = Financial transactions we own
- `external_audit_events` table = Services we facilitate

### 4. Flexible & Generic ✅
- Works for ATM, UPI, POS, Card Network, Mobile App, Web, API
- Supports all operation types
- Can track related account if one party is ours

### 5. Efficient Queries ✅
```sql
-- Find all ATM events for a specific ATM
SELECT * FROM external_audit_events 
WHERE channel_type = 'ATM' AND channel_id = 'ATM-BLR-001';

-- Find events related to a customer
SELECT * FROM external_audit_events 
WHERE related_account_id = 'ACCT-001';

-- Find pending settlements
SELECT * FROM external_audit_events 
WHERE status = 'PENDING' AND remarks LIKE '%Awaiting settlement%';

-- Performance monitoring
SELECT AVG(processing_time_ms), MAX(processing_time_ms), MIN(processing_time_ms)
FROM external_audit_events 
WHERE channel_type = 'ATM' AND created_at > DATE_SUB(NOW(), INTERVAL 1 DAY);
```

## Event Status Values

- `SUCCESS` - Operation completed successfully
- `FAILED` - Operation failed (insufficient funds, invalid account, etc.)
- `PENDING` - Awaiting external system response
- `TIMEOUT` - External system timeout
- `DECLINED` - Declined by external system (risk, fraud, etc.)

## Future Extensions

### Ready for:
1. **UPI Transactions**
   ```java
   ExternalAuditEvent.builder()
       .channelType(ChannelType.UPI)
       .channelId("user@upi")
       .operationType(OperationType.PAYMENT)
       ...
   ```

2. **POS Transactions**
   ```java
   ExternalAuditEvent.builder()
       .channelType(ChannelType.POS)
       .channelId("POS-TERMINAL-123")
       .operationType(OperationType.PAYMENT)
       ...
   ```

3. **Mobile App/Web Transactions**
   ```java
   ExternalAuditEvent.builder()
       .channelType(ChannelType.MOBILE_APP)
       .channelId("APP-SESSION-xyz")
       .operationType(OperationType.TRANSFER)
       ...
   ```

## Implementation Details

### Domain Model
- `ExternalAuditEvent.java` - Entity with builder pattern
- Enums: `ChannelType`, `OperationType`, `EventStatus`

### Repository
- `ExternalAuditEventRepository` - Spring Data JPA repository
- Methods: `findByExternalReferenceId`, `findByRelatedAccountId`, etc.

### Service Integration
- `AtmTransactionService` uses it for inter-bank transfers
- Request/response payloads serialized as JSON
- Processing time calculated automatically
- Non-blocking: audit event failure doesn't fail transaction

## Summary

The `external_audit_events` table is a **minimalistic, generic, and efficient** solution for tracking transactions we facilitate but don't own. It:

✅ Prevents duplicate transaction records  
✅ Provides complete audit trail  
✅ Supports multiple channels (ATM, UPI, POS, etc.)  
✅ Enables reconciliation with external systems  
✅ Tracks performance metrics  
✅ Maintains data integrity  

Perfect for compliance, debugging, and operational monitoring! 🎉
