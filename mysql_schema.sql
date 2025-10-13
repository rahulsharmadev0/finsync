
-- =====================================================
-- BANKING SYSTEM DATABASE SCHEMA
-- Comprehensive Core Banking + ATM Features
-- =====================================================

-- Drop existing tables if they exist (in reverse dependency order)
DROP TABLE IF EXISTS validation_result;
DROP TABLE IF EXISTS atm_transaction;
DROP TABLE IF EXISTS bank_transaction;
DROP TABLE IF EXISTS atm_card;
DROP TABLE IF EXISTS atm_maintenance_log;
DROP TABLE IF EXISTS atm;
DROP TABLE IF EXISTS account_limit;
DROP TABLE IF EXISTS account;
DROP TABLE IF EXISTS customer;
DROP TABLE IF EXISTS policy;
DROP TABLE IF EXISTS branch;

-- =====================================================
-- 1. BRANCH TABLE
-- =====================================================
CREATE TABLE branch (
    branch_id VARCHAR(50) PRIMARY KEY,
    branch_name VARCHAR(255) NOT NULL,
    branch_code VARCHAR(20) UNIQUE NOT NULL,
    address VARCHAR(500),
    city VARCHAR(100),
    state VARCHAR(100),
    postal_code VARCHAR(20),
    phone VARCHAR(20),
    email VARCHAR(100),
    ifsc_code VARCHAR(20) UNIQUE,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_branch_code (branch_code),
    INDEX idx_ifsc_code (ifsc_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =====================================================
-- 2. CUSTOMER TABLE
-- =====================================================
CREATE TABLE customer (
    customer_id VARCHAR(50) PRIMARY KEY,
    customer_number VARCHAR(50) UNIQUE NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    date_of_birth DATE NOT NULL,
    gender ENUM('MALE', 'FEMALE', 'OTHER') NOT NULL,
    email VARCHAR(100) UNIQUE NOT NULL,
    phone VARCHAR(20) NOT NULL,
    alternate_phone VARCHAR(20),
    
    -- Address Information
    address_line1 VARCHAR(255) NOT NULL,
    address_line2 VARCHAR(255),
    city VARCHAR(100) NOT NULL,
    state VARCHAR(100) NOT NULL,
    postal_code VARCHAR(20) NOT NULL,
    country VARCHAR(100) NOT NULL DEFAULT 'India',
    
    -- KYC Information
    kyc_status ENUM('PENDING', 'APPROVED', 'REJECTED', 'INCOMPLETE') DEFAULT 'PENDING',
    kyc_approved_date TIMESTAMP NULL,
    kyc_document_type VARCHAR(50), -- AADHAAR, PAN, PASSPORT, etc.
    kyc_document_number VARCHAR(100),
    
    -- Customer Status
    customer_status ENUM('ACTIVE', 'INACTIVE', 'SUSPENDED', 'CLOSED') DEFAULT 'ACTIVE',
    risk_profile ENUM('LOW', 'MEDIUM', 'HIGH') DEFAULT 'LOW',
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    INDEX idx_customer_number (customer_number),
    INDEX idx_email (email),
    INDEX idx_phone (phone),
    INDEX idx_kyc_status (kyc_status),
    INDEX idx_customer_status (customer_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =====================================================
-- 3. ACCOUNT TABLE
-- =====================================================
CREATE TABLE account (
    account_id VARCHAR(50) PRIMARY KEY,
    account_number VARCHAR(50) UNIQUE NOT NULL,
    customer_id VARCHAR(50) NOT NULL,
    branch_id VARCHAR(50) NOT NULL,
    
    -- Account Type and Status
    account_type ENUM('SAVINGS', 'CURRENT', 'FIXED_DEPOSIT', 'RECURRING_DEPOSIT') NOT NULL,
    account_status ENUM('ACTIVE', 'INACTIVE', 'FROZEN', 'CLOSED', 'DORMANT') DEFAULT 'ACTIVE',
    
    -- Balance Information
    balance DECIMAL(18, 2) NOT NULL DEFAULT 0.00,
    available_balance DECIMAL(18, 2) NOT NULL DEFAULT 0.00,
    hold_amount DECIMAL(18, 2) DEFAULT 0.00,
    minimum_balance DECIMAL(18, 2) DEFAULT 0.00,
    
    -- Interest Information (for savings/FD accounts)
    interest_rate DECIMAL(5, 2) DEFAULT 0.00,
    last_interest_calculated_date DATE,
    
    -- Account Metadata
    currency VARCHAR(3) DEFAULT 'INR',
    opening_date DATE NOT NULL,
    closing_date DATE,
    last_transaction_date TIMESTAMP,
    
    -- Flags
    is_joint_account BOOLEAN DEFAULT FALSE,
    is_nominee_registered BOOLEAN DEFAULT FALSE,
    overdraft_enabled BOOLEAN DEFAULT FALSE,
    overdraft_limit DECIMAL(18, 2) DEFAULT 0.00,
    
    CHECK (balance >= 0),
    CHECK (available_balance >= 0),
    CHECK (hold_amount >= 0),
    CHECK (minimum_balance >= 0),
    CHECK (interest_rate >= 0),
    CHECK (overdraft_limit >= 0),
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    FOREIGN KEY (customer_id) REFERENCES customer(customer_id) ON DELETE CASCADE,
    FOREIGN KEY (branch_id) REFERENCES branch(branch_id) ON DELETE RESTRICT,
    
    INDEX idx_account_number (account_number),
    INDEX idx_customer_id (customer_id),
    INDEX idx_account_type (account_type),
    INDEX idx_account_status (account_status),
    INDEX idx_balance (balance)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =====================================================
-- 4. ACCOUNT LIMIT TABLE
-- =====================================================
CREATE TABLE account_limit (
    limit_id VARCHAR(50) PRIMARY KEY,
    account_id VARCHAR(50) NOT NULL,
    
    -- Transaction Limits
    daily_withdrawal_limit DECIMAL(18, 2) DEFAULT 50000.00,
    daily_deposit_limit DECIMAL(18, 2) DEFAULT 200000.00,
    daily_transfer_limit DECIMAL(18, 2) DEFAULT 100000.00,
    
    monthly_withdrawal_limit DECIMAL(18, 2) DEFAULT 500000.00,
    monthly_transfer_limit DECIMAL(18, 2) DEFAULT 1000000.00,
    
    -- Transaction Counts
    daily_transaction_count_limit INT DEFAULT 10,
    monthly_transaction_count_limit INT DEFAULT 100,
    
    -- Current Usage (Reset daily/monthly)
    daily_withdrawal_used DECIMAL(18, 2) DEFAULT 0.00,
    daily_deposit_used DECIMAL(18, 2) DEFAULT 0.00,
    daily_transfer_used DECIMAL(18, 2) DEFAULT 0.00,
    daily_transaction_count INT DEFAULT 0,
    
    monthly_withdrawal_used DECIMAL(18, 2) DEFAULT 0.00,
    monthly_transfer_used DECIMAL(18, 2) DEFAULT 0.00,
    monthly_transaction_count INT DEFAULT 0,
    
    -- Reset Tracking
    last_daily_reset TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_monthly_reset TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    FOREIGN KEY (account_id) REFERENCES account(account_id) ON DELETE CASCADE,
    CHECK (daily_withdrawal_limit >= 0),
    CHECK (daily_deposit_limit >= 0),
    CHECK (daily_transfer_limit >= 0),
    CHECK (monthly_withdrawal_limit >= 0),
    CHECK (monthly_transfer_limit >= 0),
    CHECK (daily_transaction_count_limit >= 0),
    CHECK (monthly_transaction_count_limit >= 0),
    CHECK (daily_withdrawal_used >= 0),
    CHECK (daily_deposit_used >= 0),
    CHECK (daily_transfer_used >= 0),
    CHECK (monthly_withdrawal_used >= 0),
    CHECK (monthly_transfer_used >= 0),
    CHECK (daily_transaction_count >= 0),
    CHECK (monthly_transaction_count >= 0),
    UNIQUE KEY ux_account_limit_account (account_id),
    INDEX idx_account_id (account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =====================================================
-- 5. ATM TABLE
-- =====================================================
CREATE TABLE atm (
    atm_id VARCHAR(50) PRIMARY KEY,
    atm_number VARCHAR(50) UNIQUE NOT NULL,
    branch_id VARCHAR(50),
    
    -- Location Information
    location_name VARCHAR(255) NOT NULL,
    address VARCHAR(500),
    city VARCHAR(100),
    state VARCHAR(100),
    postal_code VARCHAR(20),
    latitude DECIMAL(10, 8),
    longitude DECIMAL(11, 8),
    
    -- ATM Configuration
    atm_type ENUM('ONSITE', 'OFFSITE', 'MOBILE') DEFAULT 'OFFSITE',
    atm_status ENUM('ONLINE', 'OFFLINE', 'MAINTENANCE', 'OUT_OF_SERVICE') DEFAULT 'ONLINE',
    
    -- Cash Management
    total_cash_capacity DECIMAL(18, 2) DEFAULT 2000000.00,
    current_cash_balance DECIMAL(18, 2) DEFAULT 0.00,
    minimum_cash_threshold DECIMAL(18, 2) DEFAULT 200000.00,
    
    -- Services Available
    cash_withdrawal_enabled BOOLEAN DEFAULT TRUE,
    cash_deposit_enabled BOOLEAN DEFAULT FALSE,
    balance_inquiry_enabled BOOLEAN DEFAULT TRUE,
    mini_statement_enabled BOOLEAN DEFAULT TRUE,
    pin_change_enabled BOOLEAN DEFAULT TRUE,
    
    -- Operating Hours
    operating_hours_start TIME,
    operating_hours_end TIME,
    
    -- Metadata
    last_maintenance_date TIMESTAMP,
    next_maintenance_date TIMESTAMP,
    last_cash_replenish_date TIMESTAMP,
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    FOREIGN KEY (branch_id) REFERENCES branch(branch_id) ON DELETE SET NULL,
    
    CHECK (total_cash_capacity >= 0),
    CHECK (current_cash_balance >= 0),
    CHECK (minimum_cash_threshold >= 0),
    INDEX idx_atm_number (atm_number),
    INDEX idx_atm_status (atm_status),
    INDEX idx_location (city, state)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


-- =====================================================
-- 7. ATM CARD TABLE
-- =====================================================
CREATE TABLE atm_card (
    card_id VARCHAR(50) PRIMARY KEY,
    card_number VARCHAR(19) UNIQUE NOT NULL, -- 16-19 digits
    account_id VARCHAR(50) NOT NULL,
    customer_id VARCHAR(50) NOT NULL,
    
    -- Card Details
    card_type ENUM('DEBIT', 'CREDIT', 'PREPAID') DEFAULT 'DEBIT',
    card_network ENUM('VISA', 'MASTERCARD', 'RUPAY', 'AMEX') NOT NULL,
    card_status ENUM('ACTIVE', 'INACTIVE', 'BLOCKED', 'EXPIRED', 'LOST', 'STOLEN') DEFAULT 'ACTIVE',
    
    -- Card Validity
    issue_date DATE NOT NULL,
    expiry_date DATE NOT NULL,
    cvv_hash VARCHAR(255), -- Encrypted CVV
    
    -- Card Limits (ATM specific)
    daily_atm_withdrawal_limit DECIMAL(18, 2) DEFAULT 25000.00,
    daily_pos_limit DECIMAL(18, 2) DEFAULT 100000.00,
    daily_online_limit DECIMAL(18, 2) DEFAULT 50000.00,
    
    -- Current Usage
    daily_atm_withdrawal_used DECIMAL(18, 2) DEFAULT 0.00,
    daily_pos_used DECIMAL(18, 2) DEFAULT 0.00,
    daily_online_used DECIMAL(18, 2) DEFAULT 0.00,
    last_daily_reset TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    -- Security
    pin_hash VARCHAR(255), -- Encrypted PIN
    pin_attempts INT DEFAULT 0,
    is_pin_locked BOOLEAN DEFAULT FALSE,
    pin_locked_until TIMESTAMP NULL,
    last_pin_change_date TIMESTAMP,
    
    -- Card Features
    contactless_enabled BOOLEAN DEFAULT TRUE,
    international_usage_enabled BOOLEAN DEFAULT FALSE,
    online_transaction_enabled BOOLEAN DEFAULT TRUE,
    
    -- Tracking
    last_used_at TIMESTAMP,
    last_used_location VARCHAR(255),
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    FOREIGN KEY (account_id) REFERENCES account(account_id) ON DELETE CASCADE,
    FOREIGN KEY (customer_id) REFERENCES customer(customer_id) ON DELETE CASCADE,
    
    CHECK (expiry_date > issue_date),
    CHECK (daily_atm_withdrawal_limit >= 0),
    CHECK (daily_pos_limit >= 0),
    CHECK (daily_online_limit >= 0),
    CHECK (daily_atm_withdrawal_used >= 0),
    CHECK (daily_pos_used >= 0),
    CHECK (daily_online_used >= 0),
    CHECK (pin_attempts >= 0),
    INDEX idx_card_number (card_number),
    INDEX idx_account_id (account_id),
    INDEX idx_card_status (card_status),
    INDEX idx_expiry_date (expiry_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =====================================================
-- 8. BANK TRANSACTION TABLE
-- =====================================================
CREATE TABLE bank_transaction (
    transaction_id VARCHAR(50) PRIMARY KEY,
    transaction_reference VARCHAR(100) UNIQUE NOT NULL,
    
    -- Transaction Parties
    sender_account_id VARCHAR(50), -- NULL for deposits
    receiver_account_id VARCHAR(50), -- NULL for withdrawals
    
    -- Transaction Details
    transaction_type ENUM('DEBIT', 'CREDIT', 'TRANSFER', 'WITHDRAWAL', 'DEPOSIT', 'PAYMENT', 'REFUND') NOT NULL,
    amount DECIMAL(18, 2) NOT NULL,
    currency VARCHAR(3) DEFAULT 'INR',
    
    -- Channel Information
    channel_type ENUM('ATM', 'ONLINE', 'MOBILE', 'BRANCH', 'POS', 'UPI', 'NEFT', 'RTGS', 'IMPS') NOT NULL,
    channel_id VARCHAR(100), -- ATM ID, Branch ID, Device ID, etc.
    
    -- Transaction Status
    transaction_status ENUM('PENDING', 'APPROVED', 'DECLINED', 'FAILED', 'REVERSED', 'FLAGGED') DEFAULT 'PENDING',
    
    -- Validation Information
    validation_status ENUM('NOT_VALIDATED', 'VALIDATED', 'VALIDATION_FAILED') DEFAULT 'NOT_VALIDATED',
    validation_message TEXT,
    
    -- Geographic Information
    geo_location VARCHAR(255), -- "latitude,longitude" or city
    ip_address VARCHAR(45),
    device_id VARCHAR(100),
    
    -- Balance Information
    sender_balance_before DECIMAL(18, 2),
    sender_balance_after DECIMAL(18, 2),
    receiver_balance_before DECIMAL(18, 2),
    receiver_balance_after DECIMAL(18, 2),
    
    -- Metadata
    description TEXT,
    remarks TEXT,
    initiated_by VARCHAR(50), -- Customer ID or User ID
    approved_by VARCHAR(50), -- For manual approvals
    
    -- Timestamps
    transaction_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    FOREIGN KEY (sender_account_id) REFERENCES account(account_id) ON DELETE SET NULL,
    FOREIGN KEY (receiver_account_id) REFERENCES account(account_id) ON DELETE SET NULL,
    
    CHECK (amount > 0),
    CHECK (sender_balance_before IS NULL OR sender_balance_before >= 0),
    CHECK (sender_balance_after IS NULL OR sender_balance_after >= 0),
    CHECK (receiver_balance_before IS NULL OR receiver_balance_before >= 0),
    CHECK (receiver_balance_after IS NULL OR receiver_balance_after >= 0),
    CHECK (transaction_reference <> ''),
    INDEX idx_transaction_ref (transaction_reference),
    INDEX idx_sender_account (sender_account_id),
    INDEX idx_receiver_account (receiver_account_id),
    INDEX idx_transaction_type (transaction_type),
    INDEX idx_transaction_status (transaction_status),
    INDEX idx_channel_type (channel_type),
    INDEX idx_transaction_date (transaction_date),
    INDEX idx_composite_search (sender_account_id, transaction_date, transaction_status),
    INDEX idx_channel_status_date (channel_type, transaction_status, transaction_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =====================================================
-- 9. ATM TRANSACTION TABLE
-- =====================================================
CREATE TABLE atm_transaction (
    atm_transaction_id VARCHAR(50) PRIMARY KEY,
    transaction_id VARCHAR(50) NOT NULL,
    atm_id VARCHAR(50) NOT NULL,
    card_id VARCHAR(50) NOT NULL,
    
    -- ATM Specific Details
    atm_transaction_type ENUM('CASH_WITHDRAWAL', 'BALANCE_INQUIRY', 'MINI_STATEMENT', 'PIN_CHANGE', 'CASH_DEPOSIT') NOT NULL,
    
    -- Cash Dispensing Details (for withdrawals)
    denomination_100 INT DEFAULT 0,
    denomination_200 INT DEFAULT 0,
    denomination_500 INT DEFAULT 0,
    denomination_2000 INT DEFAULT 0,
    total_notes_dispensed INT DEFAULT 0,
    
    -- Transaction Status
    atm_status ENUM('SUCCESS', 'FAILED', 'TIMEOUT', 'CARD_RETAINED', 'CASH_NOT_DISPENSED', 'PARTIAL_DISPENSE') NOT NULL,
    error_code VARCHAR(20),
    error_message TEXT,
    
    -- Security
    pin_verified BOOLEAN DEFAULT FALSE,
    pin_attempts INT DEFAULT 0,
    
    -- Receipt
    receipt_printed BOOLEAN DEFAULT FALSE,
    receipt_number VARCHAR(50),
    
    -- Timestamps
    transaction_timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    FOREIGN KEY (transaction_id) REFERENCES bank_transaction(transaction_id) ON DELETE CASCADE,
    FOREIGN KEY (atm_id) REFERENCES atm(atm_id) ON DELETE CASCADE,
    FOREIGN KEY (card_id) REFERENCES atm_card(card_id) ON DELETE CASCADE,
    
    UNIQUE KEY ux_atm_txn_transaction (transaction_id),
    CHECK (denomination_100 >= 0),
    CHECK (denomination_200 >= 0),
    CHECK (denomination_500 >= 0),
    CHECK (denomination_2000 >= 0),
    CHECK (total_notes_dispensed >= 0),
    CHECK (pin_attempts >= 0),
    INDEX idx_transaction_id (transaction_id),
    INDEX idx_atm_id (atm_id),
    INDEX idx_card_id (card_id),
    INDEX idx_timestamp (transaction_timestamp)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =====================================================
-- 10. ATM MAINTENANCE LOG TABLE
-- =====================================================
CREATE TABLE atm_maintenance_log (
    log_id VARCHAR(50) PRIMARY KEY,
    atm_id VARCHAR(50) NOT NULL,
    
    -- Maintenance Details
    maintenance_type ENUM('ROUTINE', 'REPAIR', 'CASH_REPLENISHMENT', 'SOFTWARE_UPDATE', 'EMERGENCY') NOT NULL,
    maintenance_status ENUM('SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED') NOT NULL,
    
    -- Description
    issue_description TEXT,
    resolution_description TEXT,
    
    -- Personnel
    performed_by VARCHAR(100),
    vendor_name VARCHAR(100),
    
    -- Timing
    scheduled_date TIMESTAMP,
    start_time TIMESTAMP,
    end_time TIMESTAMP,
    downtime_minutes INT GENERATED ALWAYS AS (TIMESTAMPDIFF(MINUTE, start_time, end_time)) STORED,
    
    -- Cost
    maintenance_cost DECIMAL(10, 2),
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    FOREIGN KEY (atm_id) REFERENCES atm(atm_id) ON DELETE CASCADE,
    
    INDEX idx_atm_id (atm_id),
    INDEX idx_maintenance_status (maintenance_status),
    INDEX idx_scheduled_date (scheduled_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =====================================================
-- 11. POLICY TABLE (Banking Validation Engine)
-- =====================================================
CREATE TABLE policy (
    policy_id VARCHAR(50) PRIMARY KEY,
    policy_name VARCHAR(255) NOT NULL,
    
    -- Policy Classification
    policy_type ENUM('FRAUD_DETECTION', 'LIMIT_CHECK', 'AML_CHECK', 'RISK_ASSESSMENT', 'COMPLIANCE', 'CUSTOM') NOT NULL,
    policy_label VARCHAR(100) NOT NULL,
    
    -- Policy Rules (Machine-readable logic)
    rules TEXT NOT NULL,
    rules_format ENUM('JSON', 'DRL', 'DSL', 'SQL') DEFAULT 'JSON',
    
    -- Policy Configuration
    is_critical BOOLEAN DEFAULT FALSE, -- If true, failure blocks transaction
    priority INT DEFAULT 100, -- Execution order
    is_active BOOLEAN DEFAULT TRUE,
    
    -- Scope
    applies_to_transaction_types JSON,
    applies_to_channel_types JSON,
    applies_to_account_types JSON,
    
    -- Thresholds (Optional)
    threshold_amount DECIMAL(18, 2),
    threshold_count INT,
    time_window_minutes INT,
    
    -- Actions on Failure
    action_on_failure ENUM('REJECT', 'FLAG', 'REVIEW', 'ALERT') DEFAULT 'REJECT',
    alert_recipients JSON,
    
    -- Metadata
    description TEXT,
    created_by VARCHAR(100),
    last_modified_by VARCHAR(100),
    version INT DEFAULT 1,
    
    -- Timestamps
    effective_from TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    effective_until TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    CHECK (rules_format <> 'JSON' OR JSON_VALID(rules)),
    CHECK (applies_to_transaction_types IS NULL OR JSON_VALID(applies_to_transaction_types)),
    CHECK (applies_to_channel_types IS NULL OR JSON_VALID(applies_to_channel_types)),
    CHECK (applies_to_account_types IS NULL OR JSON_VALID(applies_to_account_types)),
    CHECK (alert_recipients IS NULL OR JSON_VALID(alert_recipients)),
    CHECK (threshold_amount IS NULL OR threshold_amount >= 0),
    CHECK (threshold_count IS NULL OR threshold_count >= 0),
    CHECK (time_window_minutes IS NULL OR time_window_minutes >= 0),
    CHECK (priority >= 0),
    INDEX idx_policy_type (policy_type),
    INDEX idx_is_active (is_active),
    INDEX idx_priority (priority),
    INDEX idx_effective_dates (effective_from, effective_until)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =====================================================
-- 12. VALIDATION RESULT TABLE
-- =====================================================
CREATE TABLE validation_result (
    validation_id VARCHAR(50) PRIMARY KEY,
    transaction_id VARCHAR(50) NOT NULL,
    
    -- Overall Result
    validation_passed BOOLEAN NOT NULL,
    final_status ENUM('APPROVED', 'REJECTED', 'FLAGGED', 'REVIEW_REQUIRED') NOT NULL,
    
    -- Failed Policies (if any)
    failed_policies JSON,
    failed_policy_count INT DEFAULT 0,
    
    -- Policy Execution Details
    total_policies_executed INT DEFAULT 0,
    critical_policy_failed BOOLEAN DEFAULT FALSE,
    
    -- Risk Scoring
    risk_score DECIMAL(5, 2), -- 0.00 to 100.00
    fraud_probability DECIMAL(5, 4), -- 0.0000 to 1.0000
    
    -- Validation Metadata
    validation_duration_ms INT, -- Time taken for validation
    validation_engine VARCHAR(50) DEFAULT 'BVE', -- Banking Validation Engine
    
    -- Reasons and Recommendations
    rejection_reason TEXT,
    recommendation TEXT,
    
    -- Timestamps
    validated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    FOREIGN KEY (transaction_id) REFERENCES bank_transaction(transaction_id) ON DELETE CASCADE,
    
    CHECK (failed_policies IS NULL OR JSON_VALID(failed_policies)),
    CHECK (failed_policy_count >= 0),
    CHECK (total_policies_executed >= 0),
    CHECK (risk_score IS NULL OR (risk_score >= 0 AND risk_score <= 100)),
    CHECK (fraud_probability IS NULL OR (fraud_probability >= 0 AND fraud_probability <= 1)),
    INDEX idx_transaction_id (transaction_id),
    INDEX idx_final_status (final_status),
    INDEX idx_validation_passed (validation_passed),
    INDEX idx_validated_at (validated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =====================================================
-- SAMPLE DATA INSERTION
-- =====================================================

-- Insert Sample Branch
INSERT INTO branch (branch_id, branch_name, branch_code, address, city, state, postal_code, phone, email, ifsc_code) VALUES
('BR001', 'Main Branch', 'MB001', '123 Main Street', 'Mumbai', 'Maharashtra', '400001', '+91-22-12345678', 'mainbranch@bank.com', 'BANK0000001');

-- Insert Sample Customer
INSERT INTO customer (customer_id, customer_number, first_name, last_name, date_of_birth, gender, email, phone, address_line1, city, state, postal_code, country, kyc_status, kyc_document_type, kyc_document_number) VALUES
('CUST001', 'C1000001', 'Rahul', 'Sharma', '1990-05-15', 'MALE', 'rahul.sharma@example.com', '+91-9876543210', '456 Customer Street', 'Mumbai', 'Maharashtra', '400002', 'India', 'APPROVED', 'AADHAAR', '1234-5678-9012');

-- Insert Sample Account
INSERT INTO account (account_id, account_number, customer_id, branch_id, account_type, account_status, balance, available_balance, minimum_balance, interest_rate, opening_date) VALUES
('ACC001', 'SB1000000001', 'CUST001', 'BR001', 'SAVINGS', 'ACTIVE', 50000.00, 50000.00, 5000.00, 3.50, '2024-01-01');

-- Insert Account Limit
INSERT INTO account_limit (limit_id, account_id) VALUES
('LIM001', 'ACC001');

-- Insert Sample ATM
INSERT INTO atm (atm_id, atm_number, branch_id, location_name, address, city, state, atm_status, current_cash_balance) VALUES
('ATM001', 'ATM1001', 'BR001', 'Main Branch ATM', '123 Main Street', 'Mumbai', 'Maharashtra', 'ONLINE', 500000.00);

-- Insert ATM Cash Inventory
INSERT INTO atm_cash_inventory (inventory_id, atm_id, denomination, cassette_number, quantity, cassette_capacity) VALUES
('INV001', 'ATM001', 100, 1, 1000, 2000),
('INV002', 'ATM001', 200, 2, 800, 2000),
('INV003', 'ATM001', 500, 3, 600, 2000),
('INV004', 'ATM001', 2000, 4, 100, 500);

-- Insert Sample ATM Card
INSERT INTO atm_card (card_id, card_number, account_id, customer_id, card_type, card_network, card_status, issue_date, expiry_date, daily_atm_withdrawal_limit) VALUES
('CARD001', '4532123456789012', 'ACC001', 'CUST001', 'DEBIT', 'VISA', 'ACTIVE', '2024-01-01', '2029-01-01', 25000.00);

-- Insert Sample Policies
INSERT INTO policy (policy_id, policy_name, policy_type, policy_label, rules, rules_format, is_critical, priority, applies_to_transaction_types, applies_to_channel_types) VALUES
('POL001', 'Daily Withdrawal Limit Check', 'LIMIT_CHECK', 'DAILY_LIMIT', '{"max_daily_withdrawal": 50000}', 'JSON', TRUE, 1, '["WITHDRAWAL", "DEBIT"]', '["ATM", "POS"]'),
('POL002', 'Fraud Detection - High Amount', 'FRAUD_DETECTION', 'HIGH_AMOUNT_FRAUD', '{"threshold_amount": 100000, "action": "FLAG"}', 'JSON', FALSE, 2, '["WITHDRAWAL", "TRANSFER"]', '["ATM", "ONLINE"]'),
('POL003', 'AML Check - Large Transaction', 'AML_CHECK', 'AML_LARGE_TXN', '{"threshold_amount": 200000, "requires_review": true}', 'JSON', TRUE, 1, '["TRANSFER", "DEPOSIT"]', '["BRANCH", "ONLINE"]');

-- =====================================================
-- USEFUL VIEWS
-- =====================================================

-- View: Account Summary
CREATE OR REPLACE VIEW vw_account_summary AS
SELECT 
    a.account_id,
    a.account_number,
    a.account_type,
    a.account_status,
    a.balance,
    a.available_balance,
    c.customer_id,
    CONCAT(c.first_name, ' ', c.last_name) AS customer_name,
    c.email,
    c.phone,
    b.branch_name,
    b.branch_code
FROM account a
INNER JOIN customer c ON a.customer_id = c.customer_id
INNER JOIN branch b ON a.branch_id = b.branch_id;

-- View: ATM Transaction Summary
CREATE OR REPLACE VIEW vw_atm_transaction_summary AS
SELECT 
    at.atm_transaction_id,
    at.atm_transaction_type,
    at.atm_status,
    t.transaction_reference,
    t.amount,
    t.transaction_status,
    atm.atm_number,
    atm.location_name,
    ac.card_number,
    a.account_number,
    CONCAT(c.first_name, ' ', c.last_name) AS customer_name,
    at.transaction_timestamp
FROM atm_transaction at
INNER JOIN bank_transaction t ON at.transaction_id = t.transaction_id
INNER JOIN atm ON at.atm_id = atm.atm_id
INNER JOIN atm_card ac ON at.card_id = ac.card_id
INNER JOIN account a ON ac.account_id = a.account_id
INNER JOIN customer c ON a.customer_id = c.customer_id;

-- =====================================================
-- END OF SCHEMA
-- =====================================================