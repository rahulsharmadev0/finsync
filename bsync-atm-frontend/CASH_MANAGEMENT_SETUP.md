# ATM Cash Management System - Complete Setup Guide

## Prerequisites

- MySQL 8.0+ running on `localhost:3306`
- Maven 3.6+
- Java 17

## Step 1: Database Setup

```bash
# Create database
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS atm_local_db;"

# Run schema
mysql -u root -p atm_local_db < src/main/resources/schema.sql

# Initialize test data
mysql -u root -p atm_local_db < src/main/resources/init-cash-data.sql
```

**Verify Database:**

```sql
USE atm_local_db;

-- Check inventory
SELECT * FROM atm_cash_inventory WHERE atm_id = 'ATM-001';

-- Check cassettes
SELECT atm_id, slot_number, denomination, note_count,
       (note_count * denomination) as total_value,
       is_active
FROM atm_cassette
WHERE atm_id = 'ATM-001';
```

## Step 2: Update Configuration

Edit `src/main/resources/atm.properties`:

```properties
# ATM ID (must match database)
atm.id=ATM-001

# Database connection
atm.db.url=jdbc:mysql://localhost:3306/atm_local_db?serverTimezone=UTC
atm.db.username=root
atm.db.password=YOUR_MYSQL_PASSWORD

# Gateway connection
gateway.host=localhost
gateway.port=9090
```

## Step 3: Build & Run

```bash
# Clean build
mvn clean compile

# Run Jetty
mvn jetty:run
```

Server will start on: **http://localhost:8089**

## Step 4: Verify Cash Management

### Check Logs

Watch for these startup messages:

```
CashInventoryManager Instance created (session-scoped)
Initializing CashInventoryManager for ATM: ATM-001
Loaded 4 active cassettes for ATM: ATM-001
Cash inventory loaded: 4 cassettes, total cash: 2150000
```

### Test Cash Operations (via Java)

```java
// Inject in your composer
@Autowired
private CashInventoryManager cashInventory;

// Check total cash
BigDecimal total = cashInventory.getTotalCash();
// Should be: ₹21,50,000

// Check if can dispense
boolean can = cashInventory.canDispense(new BigDecimal(5000));
// Should be: true

// Get note breakdown
Map<Integer, Integer> breakdown = cashInventory.calculateNoteBreakdown(new BigDecimal(5000));
// Should be: {2000=2, 500=2} or similar
```

## Architecture Highlights

### Session Scope (ATM-wide)

- `CashInventoryManager` - **One per ATM machine**
- `AtmSessionManager` - **One per ATM machine**
- Cash persists across **all customers**

### Singleton Scope (App-wide)

- All DAOs
- `AtmConfig`, `HsmService`, `GatewayGrpcClient`

### Cash Inventory Data

**Initial Setup:**

- Slot 1: 500 x ₹2000 = ₹10,00,000
- Slot 2: 800 x ₹500 = ₹4,00,000
- Slot 3: 1000 x ₹200 = ₹2,00,000
- Slot 4: 1500 x ₹100 = ₹1,50,000
- **Total: ₹21,50,000**

## Troubleshooting

### Database Connection Error

```
Error: Could not create connection to database server
```

**Fix:** Check MySQL is running and credentials in `atm.properties`

### Bean Creation Error

```
Error: No bean named 'cashInventoryManager' available
```

**Fix:** Ensure `zkspring-core` dependency is in `pom.xml`

### Session Scope Not Working

```
Error: Scope 'session' is not active
```

**Fix:** Ensure `zkspring-core-3.0.jar` is on classpath (auto-registers scopes)

## Next Steps

1. **Integrate with Withdrawal Flow**

   - Update `WithdrawComposer` to use `CashInventoryManager`
   - Check `canDispense()` before calling Gateway
   - Call `dispenseNotes()` after successful withdrawal

2. **Create Engineer UI**

   - Cash status dashboard
   - Cassette replenishment form
   - Low cash alert monitoring

3. **Testing**
   - Test dispense/accept operations
   - Verify session scope persistence
   - Test low cash alert generation

## Files Created

**Domain Models (6 files):**

- `TransactionType.java`, `AlertStatus.java`
- `AtmCashInventory.java`, `AtmCassette.java`
- `CassetteTransaction.java`, `LowCashAlert.java`

**DAOs (4 files):**

- `CashInventoryDao.java`
- `CassetteDao.java`
- `CassetteTransactionDao.java`
- `LowCashAlertDao.java`

**Service (1 file):**

- `CashInventoryManager.java` (session-scoped)

**Total:** 15 new files + dependencies + config
