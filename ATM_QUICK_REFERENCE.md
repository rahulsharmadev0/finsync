# ATM Cash Management - Quick Reference Guide

**Purpose**: Single-page reference for key information  
**Audience**: All project team members  
**Updated**: January 3, 2026

---

## 📋 The Problem (Current State)

| Issue | Impact | Example |
|-------|--------|---------|
| **No denomination tracking** | Cannot determine if exact amount dispensable | ATM has ₹2000 notes only; user requests ₹1500 → should fail but won't |
| **Stub implementation** | Cash management is financial accounting only | Gateway deducts balance but doesn't track which notes dispensed |
| **No engineer dashboard** | Cannot see/manage cassette status | Engineer has no way to know when ₹200 cassette is empty |
| **No audit trail** | Cannot track which notes dispensed when | No visibility into note movements over time |
| **Wrong architecture** | Cash management in backend violates spec | Gateway shouldn't own denomination logic - ATM Server should |

---

## ✅ The Solution (Updated Strategy)

**Dual-Database Approach**:
- **ATM Server** (frontend) = Local MySQL with cassettes, denominations, audit log
- **Gateway** (backend) = Existing MySQL, unchanged
- **Communication** = gRPC for approval/financial decision only

**Key Components**:

| Component | Purpose | Location |
|-----------|---------|----------|
| `AtmCashInventory` | Root aggregate for ATM cash state | Domain Model |
| `AtmCassette` | Individual denomination slot (₹100, ₹200, ₹500, ₹2000) | Domain Model |
| `CassetteTransaction` | Audit log (immutable) | Database table |
| `LowCashAlert` | Operational alert when cassette runs low | Database table |
| `CashInventoryManager` | Service with denomination logic | Business Logic |
| `CashInventoryDao` | JDBC data access (no ORM) | Persistence |
| `WithdrawComposer` | Add denomination check BEFORE Gateway call | UI |
| `CashDashboardComposer` | Engineer dashboard for status & replenishment | UI |

---

## 🔄 Withdrawal Flow (New)

```
User enters ₹5000
    ↓
[1] Check LOCAL cassettes: Can we dispense ₹5000? (Greedy algorithm)
    ├─ NO  → Show error: "Cannot dispense exact amount"
    └─ YES → Continue (breakdown: 2×₹2000 + 2×₹500)
    ↓
[2] Call Gateway: Is account balance sufficient? (Request debit)
    ├─ DENY → Show error: Gateway reason
    └─ APPROVE → Continue (transaction_id: TX12345)
    ↓
[3] Execute LOCAL dispense: Update cassettes, log transaction
    ├─ SUCCESS → Check for low-cash alerts
    └─ FAILURE → CRITICAL: Account already debited, manual resolution needed
    ↓
Show receipt with note breakdown
```

**Key Difference**: Denomination check BEFORE Gateway, not after

---

## 📊 Database Schema (4 Tables)

```sql
atm_cash_inventory          -- Aggregate root
├─ atm_id (PK)
├─ total_cash_value         -- Sum of all cassettes
├─ version                  -- Optimistic locking
└─ last_updated

atm_cassette                -- Individual slots
├─ id (PK)
├─ atm_id (FK)
├─ denomination             -- 100, 200, 500, 2000
├─ note_count               -- Current count
├─ max_capacity             -- Max notes per slot
├─ min_threshold            -- Alert threshold
└─ last_dispensed_at        -- When dispensed

cassette_transaction        -- Immutable audit log
├─ id (PK)
├─ transaction_type         -- DISPENSE, ACCEPT, REPLENISH
├─ denomination
├─ previous_count
├─ new_count
├─ reference_id             -- Link to Gateway TX for idempotency
├─ engineer_id              -- For replenishments
└─ created_at

low_cash_alert              -- Operational alerts
├─ id (PK)
├─ denomination
├─ current_count
├─ min_threshold
├─ alert_status             -- ACTIVE, ACKNOWLEDGED, RESOLVED
└─ created_at
```

---

## 🎯 Implementation Phases (3 Weeks)

| Week | Phase | Key Tasks | Output |
|------|-------|-----------|--------|
| **1** | Database & Domain | Schema, POJOs, DAOs | 4 tables, 4 models, 4 DAOs |
| **2** | Service & UI | CashInventoryManager, Withdraw/Deposit UI | Core logic, UI integration |
| **3** | Features & Testing | Dashboard, alerts, replenishment, tests | Engineer UI, full test suite |
| **4** | Polish & Deploy | Integration tests, documentation, UAT | Production-ready system |

---

## 💡 Key Concepts

### Denomination Calculation (Greedy Algorithm)
```
Amount: ₹5000
Cassettes: [₹2000: 3 available, ₹500: 5 available, ₹200: 10, ₹100: 20]

Step 1: Try largest denomination first
  ₹5000 ÷ ₹2000 = 2 needed, 3 available → Take 2
  Remaining: ₹1000

Step 2: Next denomination
  ₹1000 ÷ ₹500 = 2 needed, 5 available → Take 2
  Remaining: ₹0

Result: Dispense 2×₹2000 + 2×₹500 (4 notes total)
```

### When Denomination Check Fails
```
Cassettes: [₹2000: 3, ₹500: 0, ₹200: 5, ₹100: 8]
Amount: ₹1500

Step 1: ₹1500 ÷ ₹2000 = 0 (no exact multiple)
        ₹1500 ÷ ₹500 = 3 needed, 0 available → Skip
Step 2: ₹1500 ÷ ₹200 = 7 needed, 5 available → Take 5
        Remaining: ₹100
Step 3: ₹100 ÷ ₹100 = 1 needed, 8 available → Take 1
        Remaining: ₹0

Result: Dispense 5×₹200 + 1×₹100 = ₹1100 (NOT ₹1500!)
→ Exception: "Cannot dispense exact amount"
```

### Audit Trail Example
```
Transaction: DISPENSE (withdrawal)
├─ Reference: TX12345 (Gateway transaction_id)
├─ Denomination: ₹2000
├─ Count: 2 (notes)
├─ Before: 3 notes
├─ After: 1 note
└─ Timestamp: 2026-01-03 14:32:15

Later query: SELECT * FROM cassette_transaction 
             WHERE reference_id = 'TX12345'
→ Shows all denominations dispensed for this transaction
```

---

## 🚀 Before/After Comparison

### Before (Current Stub)
```
User: "I want to withdraw ₹1500"

System:
1. Check if account has ₹1500 ✓
2. Debit account ✓
3. Show "Withdrawal successful" ✓
4. (But physically, ATM has no ₹1 note, only ₹2000 notes!)
5. Customer stands at ATM confused - cannot withdraw exact amount
```

### After (Updated Strategy)
```
User: "I want to withdraw ₹1500"

System:
1. Check LOCAL cassettes: [₹2000: 1, ₹500: 2, ₹200: 3, ₹100: 5]
   → Calculate: 1×₹500 + 5×₹100 = ₹1000? NO
   → Try: 3×₹200 + 7×₹100? NO, only 5 ₹100 notes
   → Try: 1×₹500 + 10×₹100? NO, only 5 ₹100 notes
   → Result: IMPOSSIBLE
2. Show: "Cannot dispense ₹1500 with available notes. Try ₹1400 or ₹1600"
3. User selects ₹1400: 1×₹500 + 9×₹100 = ₹1400 ✓
4. Call Gateway → Approve ✓
5. Dispense: 1×₹500 + 9×₹100
6. Receipt shows exact breakdown ✓
```

---

## 📈 Metrics for Success

### Functional
- [ ] Withdrawal ₹1500 when only ₹2000 notes available → REJECTED
- [ ] Withdrawal ₹1000 with mixed notes → APPROVED with correct breakdown
- [ ] Receipt shows which notes dispensed
- [ ] Cassette counts updated after transaction

### Operational
- [ ] Engineer sees cassette status in dashboard
- [ ] Low-cash alert triggered when count < threshold
- [ ] Engineer can replenish cassettes
- [ ] Transaction history shows all movements

### Data Integrity
- [ ] Total cash = sum of all cassettes
- [ ] Every transaction has audit log entry
- [ ] Cannot exceed cassette capacity
- [ ] Cannot dispense more than available

### Performance
- [ ] Denomination calculation < 10ms
- [ ] Database queries < 100ms
- [ ] Withdrawal flow complete < 5 seconds

---

## 🔗 Document Map

```
ATM_ANALYSIS_EXECUTIVE_SUMMARY.md (YOU ARE HERE)
    ↓
    ├─→ Need strategic overview?
    │   └─ Read: ATM_IMPLEMENTATION_STRATEGY_UPDATED.md
    │
    ├─→ Ready to code?
    │   └─ Read: ATM_CODE_IMPLEMENTATION_CHECKLIST.md
    │
    ├─→ Want full technical details?
    │   └─ Read: ATM_CASH_MANAGEMENT_ANALYSIS.md
    │
    └─→ Looking for execution plan?
        └─ Read: ATM_FEATURE_EXECUTION_PLAN.md
```

---

## 🆘 Common Questions

**Q: Will existing Gateway withdraw/deposit API change?**  
A: No. gRPC contracts unchanged. Gateway adds optional read-only endpoints (ListAvailableAtms, GetAtmInfo).

**Q: Do we need to migrate existing transaction data?**  
A: No. This is new functionality. Gateway existing data stays unchanged.

**Q: How does local ATM database affect production?**  
A: ATM Server has its own MySQL (or H2 embedded). Completely separate from Gateway DB. No interference.

**Q: What if ATM crashes mid-transaction?**  
A: Database ensures consistency. On restart, reload from DB. Transaction audit log shows what happened.

**Q: How does engineer replenishment work?**  
A: Engineer logs into dashboard → selects denomination → enters count → system updates cassette & logs engineer_id.

**Q: What about concurrent withdrawals?**  
A: Database transaction isolation prevents race conditions. PreparedStatements prevent SQL injection.

**Q: How is this backward compatible?**  
A: No changes to existing Gateway APIs. New ATM Server functionality is additive only.

---

## ⚡ Quick Start for Developers

1. **Week 1 Task**: Implement 4 domain models + 4 DAOs
   - Copy templates from [ATM_CODE_IMPLEMENTATION_CHECKLIST.md](ATM_CODE_IMPLEMENTATION_CHECKLIST.md) Section 1.2
   - Create migration file: `V1__atm_cash_inventory_schema.sql`
   - Write unit tests for each component

2. **Week 2 Task**: Implement CashInventoryManager + UI changes
   - Service logic in [ATM_IMPLEMENTATION_STRATEGY_UPDATED.md](ATM_IMPLEMENTATION_STRATEGY_UPDATED.md) Phase 3
   - Update WithdrawComposer to check denominations first
   - Update ReceiptComposer to show note breakdown

3. **Week 3 Task**: Engineer dashboard + integration tests
   - Create CashDashboardComposer with note replenishment
   - Create low-cash alert checks
   - Write end-to-end withdrawal tests

4. **Week 4 Task**: Polish, test, documentation
   - Integration test suite
   - Performance optimization
   - Deployment documentation

---

## 📞 Contact & Support

For questions on specific areas:
- **Architecture**: Review [ATM_IMPLEMENTATION_STRATEGY_UPDATED.md](ATM_IMPLEMENTATION_STRATEGY_UPDATED.md) Sections 1-3
- **Database**: Review [ATM_CASH_MANAGEMENT_ANALYSIS.md](ATM_CASH_MANAGEMENT_ANALYSIS.md) Database schema section
- **Implementation**: Review [ATM_CODE_IMPLEMENTATION_CHECKLIST.md](ATM_CODE_IMPLEMENTATION_CHECKLIST.md) relevant phase
- **Concepts**: This document or [ATM_FEATURE_EXECUTION_PLAN.md](ATM_FEATURE_EXECUTION_PLAN.md)

---

## ✨ Final Notes

This strategy represents a **complete transformation** from stub implementation to production-ready system while:
- ✅ Maintaining backward compatibility
- ✅ Adding zero breaking changes
- ✅ Implementing in 3-4 weeks
- ✅ Providing full auditability
- ✅ Enabling operational visibility

The system is now positioned to be a **fully-featured ATM cash management solution** that handles both financial accounting AND physical cash management correctly.

---

**Last Updated**: January 3, 2026  
**Version**: 1.0  
**Status**: ✅ Ready for Implementation
