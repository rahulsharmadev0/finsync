# Banking System Database Schema Documentation

## Overview

This document describes the complete database schema for the Banking System ATM Gateway application, including all tables, relationships, indexes, and sample data.

---

## Database Information

- **Database Name**: `banking_system`
- **Engine**: MySQL 8.0 (InnoDB)
- **Character Set**: utf8mb4
- **Collation**: utf8mb4_general_ci

---

## Table Structure

### 1. Customer Table

Stores customer master data including personal information and KYC details.

**Table Name**: `customer`

| Column              | Type         | Constraints                             | Description                        |
| ------------------- | ------------ | --------------------------------------- | ---------------------------------- |
| customer_id         | VARCHAR(50)  | PRIMARY KEY                             | Unique customer identifier         |
| customer_number     | VARCHAR(20)  | UNIQUE NOT NULL                         | Customer reference number          |
| first_name          | VARCHAR(100) | NOT NULL                                | Customer's first name              |
| last_name           | VARCHAR(100) |                                         | Customer's last name               |
| date_of_birth       | DATE         |                                         | Date of birth                      |
| gender              | ENUM         | MALE, FEMALE, OTHER                     | Gender                             |
| email               | VARCHAR(255) | UNIQUE                                  | Email address                      |
| phone               | VARCHAR(20)  |                                         | Phone number                       |
| address             | TEXT         |                                         | Full address                       |
| city                | VARCHAR(100) |                                         | City                               |
| state               | VARCHAR(100) |                                         | State                              |
| postal_code         | VARCHAR(20)  |                                         | Postal code                        |
| country             | VARCHAR(100) | DEFAULT 'India'                         | Country                            |
| kyc_status          | ENUM         | PENDING, APPROVED, REJECTED, INCOMPLETE | KYC verification status            |
| kyc_approved_date   | DATETIME     |                                         | KYC approval date                  |
| kyc_document_type   | VARCHAR(50)  |                                         | Document type (AADHAAR, PAN, etc.) |
| kyc_document_number | VARCHAR(100) |                                         | Document number                    |
| customer_status     | ENUM         | ACTIVE, INACTIVE, SUSPENDED, CLOSED     | Customer status                    |
| created_at          | DATETIME     | AUTO                                    | Record creation timestamp          |
| updated_at          | DATETIME     | AUTO                                    | Last update timestamp              |

**Indexes**:

- idx_customer_number (customer_number)
- idx_email (email)
- idx_phone (phone)
- idx_customer_status (customer_status)
- idx_kyc_status (kyc_status)

---

### 2. Account Table

Stores bank account information for customers.

**Table Name**: `account`

| Column         | Type          | Constraints                      | Description                      |
| -------------- | ------------- | -------------------------------- | -------------------------------- |
| account_id     | VARCHAR(50)   | PRIMARY KEY                      | Unique account identifier        |
| account_number | VARCHAR(20)   | UNIQUE NOT NULL                  | Account number                   |
| customer_id    | VARCHAR(50)   | FOREIGN KEY                      | References customer(customer_id) |
| branch_id      | VARCHAR(50)   |                                  | Branch identifier                |
| account_type   | ENUM          | SAVINGS, CURRENT, FIXED_DEPOSIT  | Account type                     |
| account_status | ENUM          | ACTIVE, INACTIVE, FROZEN, CLOSED | Account status                   |
| balance        | DECIMAL(15,2) | DEFAULT 0.00                     | Current balance                  |
| hold_amount    | DECIMAL(15,2) | DEFAULT 0.00                     | Amount on hold                   |
| currency       | VARCHAR(3)    | DEFAULT 'INR'                    | Currency code                    |
| opened_at      | DATETIME      |                                  | Account opening date             |
| closed_at      | DATETIME      |                                  | Account closure date             |
| created_at     | DATETIME      | AUTO                             | Record creation timestamp        |
| updated_at     | DATETIME      | AUTO                             | Last update timestamp            |

**Indexes**:

- idx_account_number (account_number)
- idx_customer_id (customer_id)
- idx_account_status (account_status)
- idx_account_type (account_type)
- idx_balance (balance)

---

### 3. Cards Table

Stores debit and credit card information.

**Table Name**: `cards`

| Column                   | Type          | Constraints                                                     | Description                           |
| ------------------------ | ------------- | --------------------------------------------------------------- | ------------------------------------- |
| card_id                  | VARCHAR(50)   | PRIMARY KEY                                                     | Unique card identifier                |
| account_id               | VARCHAR(50)   | FOREIGN KEY                                                     | References account(account_id)        |
| card_number              | VARCHAR(20)   | UNIQUE NOT NULL                                                 | Card number (PAN)                     |
| card_type                | ENUM          | CREDIT, DEBIT                                                   | Card type                             |
| card_status              | ENUM          | ACTIVE, SUSPENDED, CLOSED, EXPIRED, BLOCKED, PENDING_ACTIVATION | Card status                           |
| credit_limit             | DECIMAL(15,2) | DEFAULT 0.00                                                    | Credit limit (for credit cards)       |
| available_credit         | DECIMAL(15,2) | DEFAULT 0.00                                                    | Available credit                      |
| two_factor_enabled       | BOOLEAN       | DEFAULT FALSE                                                   | 2FA enabled                           |
| is_virtual               | BOOLEAN       | DEFAULT FALSE                                                   | Virtual card flag                     |
| is_kyc_verified          | BOOLEAN       | DEFAULT FALSE                                                   | KYC verification status               |
| is_international_allowed | BOOLEAN       | DEFAULT FALSE                                                   | International transactions allowed    |
| fraud_flag               | BOOLEAN       | DEFAULT FALSE                                                   | Fraud flag                            |
| failed_pin_attempts      | INT           | DEFAULT 0                                                       | Failed PIN attempts counter           |
| vault_pin_ref            | VARCHAR(255)  |                                                                 | HSM PIN reference                     |
| risk_score               | INT           |                                                                 | Risk score (0-100)                    |
| network                  | VARCHAR(20)   |                                                                 | Card network (VISA, MASTERCARD, etc.) |
| activated_at             | DATETIME      |                                                                 | Activation timestamp                  |
| blocked_at               | DATETIME      |                                                                 | Block timestamp                       |
| last_used_at             | DATETIME      |                                                                 | Last usage timestamp                  |
| issued_at                | DATE          |                                                                 | Issue date                            |
| expiry_at                | DATE          |                                                                 | Expiry date                           |
| created_at               | DATETIME      | AUTO                                                            | Record creation timestamp             |
| updated_at               | DATETIME      | AUTO                                                            | Last update timestamp                 |

**Indexes**:

- idx_card_number (card_number)
- idx_account_id (account_id)
- idx_card_status (card_status)
- idx_card_type (card_type)
- idx_expiry_at (expiry_at)
- idx_network (network)

---

### 4. ATM Table

Stores ATM machine metadata and configuration.

**Table Name**: `atm`

| Column                  | Type          | Constraints                                  | Description                |
| ----------------------- | ------------- | -------------------------------------------- | -------------------------- |
| atm_id                  | VARCHAR(50)   | PRIMARY KEY                                  | Unique ATM identifier      |
| address                 | TEXT          |                                              | ATM location address       |
| geo_coordinates         | VARCHAR(100)  |                                              | GPS coordinates            |
| branch_id               | VARCHAR(50)   |                                              | Associated branch          |
| atm_type                | ENUM          | ONSITE, OFFSITE                              | ATM type                   |
| atm_status              | ENUM          | ONLINE, OFFLINE, MAINTENANCE, OUT_OF_SERVICE | ATM status                 |
| total_cash_capacity     | DECIMAL(15,2) | DEFAULT 2000000.00                           | Maximum cash capacity      |
| current_cash_balance    | DECIMAL(15,2) | DEFAULT 0.00                                 | Current cash available     |
| cash_withdrawal_enabled | BOOLEAN       | DEFAULT TRUE                                 | Withdrawal enabled         |
| cash_deposit_enabled    | BOOLEAN       | DEFAULT FALSE                                | Deposit enabled            |
| balance_inquiry_enabled | BOOLEAN       | DEFAULT TRUE                                 | Balance inquiry enabled    |
| mini_statement_enabled  | BOOLEAN       | DEFAULT TRUE                                 | Mini statement enabled     |
| pin_change_enabled      | BOOLEAN       | DEFAULT TRUE                                 | PIN change enabled         |
| last_maintenance_at     | DATETIME      |                                              | Last maintenance date      |
| next_maintenance_at     | DATETIME      |                                              | Next scheduled maintenance |
| last_cash_refilled_at   | DATETIME      |                                              | Last cash refill date      |
| created_at              | DATETIME      | AUTO                                         | Record creation timestamp  |
| updated_at              | DATETIME      | AUTO                                         | Last update timestamp      |

**Indexes**:

- idx_atm_status (atm_status)
- idx_atm_type (atm_type)
- idx_branch_id (branch_id)
- idx_cash_balance (current_cash_balance)

---

### 5. Transaction Table

Stores all financial transactions and audit trail.

**Table Name**: `transaction`

| Column                  | Type          | Constraints                                                   | Description                                 |
| ----------------------- | ------------- | ------------------------------------------------------------- | ------------------------------------------- |
| transaction_id          | VARCHAR(50)   | PRIMARY KEY                                                   | Unique transaction identifier               |
| sender_account_id       | VARCHAR(50)   | FOREIGN KEY                                                   | Sender account (nullable for deposits)      |
| receiver_account_id     | VARCHAR(50)   | FOREIGN KEY                                                   | Receiver account (nullable for withdrawals) |
| transaction_type        | ENUM          | DEBIT, CREDIT, TRANSFER, WITHDRAWAL, DEPOSIT, PAYMENT, REFUND | Transaction type                            |
| amount                  | DECIMAL(15,2) | NOT NULL                                                      | Transaction amount                          |
| currency                | VARCHAR(3)    | DEFAULT 'INR'                                                 | Currency code                               |
| channel_type            | ENUM          | ATM, UPI, NEFT, RTGS, IMPS                                    | Channel type                                |
| channel_id              | VARCHAR(50)   |                                                               | Channel identifier                          |
| transaction_status      | ENUM          | PENDING, APPROVED, DECLINED, FAILED, REVERSED, FLAGGED        | Status                                      |
| geo_location            | VARCHAR(100)  |                                                               | Transaction location                        |
| ip_address              | VARCHAR(50)   |                                                               | IP address                                  |
| device_id               | VARCHAR(100)  |                                                               | Device identifier                           |
| sender_balance_before   | DECIMAL(15,2) |                                                               | Sender balance before                       |
| sender_balance_after    | DECIMAL(15,2) |                                                               | Sender balance after                        |
| receiver_balance_before | DECIMAL(15,2) |                                                               | Receiver balance before                     |
| receiver_balance_after  | DECIMAL(15,2) |                                                               | Receiver balance after                      |
| remarks                 | TEXT          |                                                               | Transaction remarks                         |
| created_at              | DATETIME      | AUTO                                                          | Transaction timestamp                       |
| updated_at              | DATETIME      | AUTO                                                          | Last update timestamp                       |

**Indexes**:

- idx_sender_account (sender_account_id)
- idx_receiver_account (receiver_account_id)
- idx_transaction_status (transaction_status)
- idx_transaction_type (transaction_type)
- idx_channel_type (channel_type)
- idx_channel_id (channel_id)
- idx_created_at (created_at)
- idx_amount (amount)

---

### 6. Idempotency Record Table

Prevents duplicate transaction processing.

**Table Name**: `idempotency_record`

| Column          | Type         | Constraints             | Description                           |
| --------------- | ------------ | ----------------------- | ------------------------------------- |
| atm_id          | VARCHAR(50)  | PRIMARY KEY (composite) | ATM identifier                        |
| idempotency_key | VARCHAR(255) | PRIMARY KEY (composite) | Unique idempotency key                |
| session_id      | VARCHAR(50)  |                         | Session identifier                    |
| transaction_id  | VARCHAR(50)  |                         | Associated transaction                |
| status          | VARCHAR(50)  | NOT NULL                | Status (IN_PROGRESS, SUCCESS, FAILED) |
| response        | TEXT         |                         | Cached response JSON                  |
| created_at      | DATETIME     | AUTO                    | Creation timestamp                    |
| expires_at      | DATETIME     |                         | Expiration timestamp                  |

**Indexes**:

- idx_transaction_id (transaction_id)
- idx_status (status)
- idx_expires_at (expires_at)

---

## Sample Data Summary

The schema includes comprehensive test data:

### Customers (10 records)

- Mix of ACTIVE, INACTIVE, SUSPENDED customers
- Various KYC statuses (APPROVED, PENDING)
- Distributed across major Indian cities

### Accounts (15 records)

- Multiple accounts per customer
- Account types: SAVINGS, CURRENT, FIXED_DEPOSIT
- Various statuses: ACTIVE, INACTIVE, FROZEN
- Total balance in system: ~₹1,600,000

### Cards (20 records)

- Mix of DEBIT (15) and CREDIT (5) cards
- Networks: VISA, MASTERCARD, RUPAY, AMEX
- Various statuses: ACTIVE, BLOCKED, SUSPENDED
- Some with international capabilities

### ATMs (12 records)

- Located across major Indian cities
- Mix of ONSITE and OFFSITE
- Various statuses: ONLINE, MAINTENANCE, OUT_OF_SERVICE
- Different capabilities (deposit/withdrawal enabled)

### Transactions (30 records)

- Transaction types: WITHDRAWAL, DEPOSIT, TRANSFER
- Channels: ATM, UPI, NEFT, RTGS, IMPS
- Various statuses: APPROVED, DECLINED, FAILED
- Distributed over the last 5 days
- Recent transactions in last 24 hours for testing

---

## Relationships

```
customer (1) ----< (M) account
account (1) ----< (M) cards
account (1) ----< (M) transaction (as sender)
account (1) ----< (M) transaction (as receiver)
atm (1) ----< (M) transaction (via channel_id)
```

---

## Docker Compose Setup

### Starting the Database

```bash
# Start containers
docker-compose up -d

# Check logs
docker-compose logs -f mysql

# Verify data
docker-compose exec mysql mysql -uroot -proot banking_system -e "SELECT COUNT(*) FROM customer;"
```

### Connection Details

- **Host**: localhost
- **Port**: 3307 (mapped from container's 3306)
- **Database**: banking_system
- **Username**: root
- **Password**: root

### Automatic Schema Initialization

The `schema.sql` file is automatically executed when the container starts for the first time via:

```yaml
volumes:
  - ./src/main/resources/schema.sql:/docker-entrypoint-initdb.d/schema.sql:ro
```

---

## Testing Queries

### Verify Data Load

```sql
-- Check all tables
SELECT 'Customers' as Entity, COUNT(*) as Count FROM customer
UNION ALL
SELECT 'Accounts', COUNT(*) FROM account
UNION ALL
SELECT 'Cards', COUNT(*) FROM cards
UNION ALL
SELECT 'ATMs', COUNT(*) FROM atm
UNION ALL
SELECT 'Transactions', COUNT(*) FROM transaction;

-- Check active entities
SELECT
  SUM(CASE WHEN customer_status = 'ACTIVE' THEN 1 ELSE 0 END) as Active_Customers,
  SUM(CASE WHEN account_status = 'ACTIVE' THEN 1 ELSE 0 END) as Active_Accounts,
  SUM(CASE WHEN card_status = 'ACTIVE' THEN 1 ELSE 0 END) as Active_Cards,
  SUM(CASE WHEN atm_status = 'ONLINE' THEN 1 ELSE 0 END) as Online_ATMs
FROM customer, account, cards, atm;

-- Total balance in system
SELECT
  SUM(balance) as Total_Balance,
  COUNT(*) as Total_Accounts
FROM account
WHERE account_status = 'ACTIVE';
```

### Test Repository Methods

```sql
-- Test findByCustomerId
SELECT * FROM account WHERE customer_id = 'CUST-001';

-- Test findByCardNumber
SELECT * FROM cards WHERE card_number = '4532123456789001';

-- Test findByAtmStatus
SELECT * FROM atm WHERE atm_status = 'ONLINE';

-- Test transaction queries
SELECT * FROM transaction
WHERE sender_account_id = 'ACCT-001'
ORDER BY created_at DESC;

-- Test recent transactions
SELECT * FROM transaction
WHERE created_at >= DATE_SUB(NOW(), INTERVAL 24 HOUR)
ORDER BY created_at DESC;
```

---

## Performance Considerations

### Index Usage

All tables have appropriate indexes on:

- Foreign keys (for JOIN performance)
- Status columns (for filtering)
- Date columns (for range queries)
- Frequently queried columns

### Query Optimization

Example optimized queries:

```sql
-- Efficient account balance check
SELECT balance, hold_amount
FROM account
WHERE account_number = '1001234567890'
AND account_status = 'ACTIVE';

-- Efficient card validation
SELECT c.*, a.account_status, a.balance
FROM cards c
JOIN account a ON c.account_id = a.account_id
WHERE c.card_number = '4532123456789001'
AND c.card_status = 'ACTIVE'
AND a.account_status = 'ACTIVE';

-- Efficient transaction history
SELECT * FROM transaction
WHERE sender_account_id = 'ACCT-001'
AND created_at BETWEEN DATE_SUB(NOW(), INTERVAL 30 DAY) AND NOW()
ORDER BY created_at DESC
LIMIT 10;
```

---

## Maintenance

### Regular Tasks

1. **Cleanup old idempotency records**:

```sql
DELETE FROM idempotency_record
WHERE expires_at < NOW();
```

2. **Archive old transactions** (older than 1 year):

```sql
-- Create archive table
CREATE TABLE transaction_archive LIKE transaction;

-- Move old data
INSERT INTO transaction_archive
SELECT * FROM transaction
WHERE created_at < DATE_SUB(NOW(), INTERVAL 1 YEAR);

DELETE FROM transaction
WHERE created_at < DATE_SUB(NOW(), INTERVAL 1 YEAR);
```

3. **Update ATM cash balance** after refill:

```sql
UPDATE atm
SET current_cash_balance = total_cash_capacity,
    last_cash_refilled_at = NOW()
WHERE atm_id = 'ATM-BLR-001';
```

---

## Security Notes

### Sensitive Data

- **Card Numbers**: Should be encrypted at application level
- **PIN References**: Stored as vault references, not actual PINs
- **PII**: Customer email, phone, address should be encrypted
- **Transaction Data**: Contains financial audit trail

### Access Control

- Use separate DB users for read-only and write operations
- Implement row-level security where needed
- Audit all data access via application logs

---

## Version History

| Version | Date         | Changes                                      |
| ------- | ------------ | -------------------------------------------- |
| 2.0     | Oct 27, 2025 | Complete schema with comprehensive test data |
| 1.0     | Initial      | Basic schema with minimal data               |

---

## Contact

For questions or issues with the database schema, contact the development team.
