-- ============================================================================
-- Banking System ATM Gateway - Complete Database Schema
-- ============================================================================
-- Version: 2.0
-- Created: October 27, 2025
-- Description: Complete schema with tables, indexes, constraints, and test data
-- ============================================================================

-- Drop existing tables in correct order to handle foreign keys
DROP TABLE IF EXISTS external_audit_events;
DROP TABLE IF EXISTS idempotency_record;
DROP TABLE IF EXISTS transaction;
DROP TABLE IF EXISTS cards;
DROP TABLE IF EXISTS account;
DROP TABLE IF EXISTS atm;
DROP TABLE IF EXISTS customer;
DROP TABLE IF EXISTS users;

-- ============================================================================
-- AUTHENTICATION TABLES
-- ============================================================================

-- Users Table for Authentication
CREATE TABLE users (
    id CHAR(36) PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    email VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER',
    first_name VARCHAR(50),
    last_name VARCHAR(50),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    locked BOOLEAN NOT NULL DEFAULT FALSE,
    failed_login_attempts INT NOT NULL DEFAULT 0,
    last_login_at TIMESTAMP NULL,
    password_changed_at TIMESTAMP NULL,
    reset_token VARCHAR(100) NULL,
    reset_token_expiry TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_username (username),
    INDEX idx_email (email),
    INDEX idx_reset_token (reset_token)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- CORE TABLES
-- ============================================================================

-- Customer Table
CREATE TABLE IF NOT EXISTS customer (
    customer_id VARCHAR(50) PRIMARY KEY,
    customer_number VARCHAR(20) UNIQUE NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100),
    date_of_birth DATE,
    gender ENUM('MALE', 'FEMALE', 'OTHER'),
    email VARCHAR(255) UNIQUE,
    phone VARCHAR(20),
    address TEXT,
    city VARCHAR(100),
    state VARCHAR(100),
    postal_code VARCHAR(20),
    country VARCHAR(100) DEFAULT 'India',
    kyc_status ENUM('PENDING', 'APPROVED', 'REJECTED', 'INCOMPLETE') DEFAULT 'PENDING',
    kyc_approved_date DATETIME,
    kyc_document_type VARCHAR(50),
    kyc_document_number VARCHAR(100),
    customer_status ENUM('ACTIVE', 'INACTIVE', 'SUSPENDED', 'CLOSED') DEFAULT 'ACTIVE',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    -- Indexes for performance
    INDEX idx_customer_number (customer_number),
    INDEX idx_email (email),
    INDEX idx_phone (phone),
    INDEX idx_customer_status (customer_status),
    INDEX idx_kyc_status (kyc_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Customer master data';

-- Account Table
CREATE TABLE IF NOT EXISTS account (
    account_id VARCHAR(50) PRIMARY KEY,
    account_number VARCHAR(20) UNIQUE NOT NULL,
    customer_id VARCHAR(50) NOT NULL,
    ifsc_code VARCHAR(11) COMMENT 'IFSC code of the branch (format: AAAA0BBBBBB)',
    account_type ENUM('SAVINGS', 'CURRENT', 'FIXED_DEPOSIT') NOT NULL,
    account_status ENUM('ACTIVE', 'INACTIVE', 'FROZEN', 'CLOSED') DEFAULT 'ACTIVE',
    balance DECIMAL(15, 2) DEFAULT 0.00,
    hold_amount DECIMAL(15, 2) DEFAULT 0.00,
    currency VARCHAR(3) DEFAULT 'INR',
    opened_at DATETIME,
    closed_at DATETIME,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    -- Foreign Keys
    FOREIGN KEY (customer_id) REFERENCES customer(customer_id) ON DELETE RESTRICT,
    
    -- Indexes for performance
    INDEX idx_account_number (account_number),
    INDEX idx_customer_id (customer_id),
    INDEX idx_account_status (account_status),
    INDEX idx_account_type (account_type),
    INDEX idx_balance (balance),
    INDEX idx_ifsc_code (ifsc_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Account master data';

-- Cards Table
CREATE TABLE IF NOT EXISTS cards (
    card_id VARCHAR(50) PRIMARY KEY,
    account_id VARCHAR(50) NOT NULL,
    card_number VARCHAR(20) UNIQUE NOT NULL,
    card_type ENUM('CREDIT', 'DEBIT') NOT NULL,
    card_status ENUM('ACTIVE', 'SUSPENDED', 'CLOSED', 'EXPIRED', 'BLOCKED', 'PENDING_ACTIVATION') DEFAULT 'PENDING_ACTIVATION',
    credit_limit DECIMAL(15, 2) DEFAULT 0.00,
    available_credit DECIMAL(15, 2) DEFAULT 0.00,
    two_factor_enabled BOOLEAN DEFAULT FALSE,
    is_virtual BOOLEAN DEFAULT FALSE,
    is_kyc_verified BOOLEAN DEFAULT FALSE,
    is_international_allowed BOOLEAN DEFAULT FALSE,
    fraud_flag BOOLEAN DEFAULT FALSE,
    failed_pin_attempts INT DEFAULT 0,
    hsm_pin VARCHAR(512) COMMENT 'HSM-encrypted PIN block (Base64 IV||ciphertext from HsmModule)',
    key_version INT DEFAULT 1 COMMENT 'Key version for PIN encryption key rotation support',
    master_key_id VARCHAR(50) DEFAULT 'MASTER_KEY_V1' COMMENT 'Master key identifier used for PIN encryption',
    cvv_hash VARCHAR(64) NOT NULL COMMENT 'SHA-256 hash for validation',
    risk_score INT,
    network VARCHAR(20),
    activated_at DATETIME,
    blocked_at DATETIME,
    last_used_at DATETIME,
    issued_at DATE,
    expiry_at DATE,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    -- Foreign Keys
    FOREIGN KEY (account_id) REFERENCES account(account_id) ON DELETE RESTRICT,
    
    -- Indexes for performance
    INDEX idx_card_number (card_number),
    INDEX idx_account_id (account_id),
    INDEX idx_card_status (card_status),
    INDEX idx_card_type (card_type),
    INDEX idx_expiry_at (expiry_at),
    INDEX idx_network (network)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Debit and Credit cards';

-- ATM Table
CREATE TABLE IF NOT EXISTS atm (
    atm_id VARCHAR(50) PRIMARY KEY,
    address TEXT,
    latitude DECIMAL(10,7),
    longitude DECIMAL(10,7),
    ifsc_code VARCHAR(11) COMMENT 'IFSC code of the branch (NULL for offsite ATMs serving multiple banks)',
    atm_type ENUM('ONSITE', 'OFFSITE') DEFAULT 'OFFSITE',
    atm_status ENUM('ONLINE', 'OFFLINE', 'MAINTENANCE', 'OUT_OF_SERVICE') DEFAULT 'ONLINE',
    total_cash_capacity DECIMAL(15, 2) DEFAULT 2000000.00,
    current_cash_balance DECIMAL(15, 2) DEFAULT 0.00,
    cash_withdrawal_enabled BOOLEAN DEFAULT TRUE,
    cash_deposit_enabled BOOLEAN DEFAULT FALSE,
    balance_inquiry_enabled BOOLEAN DEFAULT TRUE,
    mini_statement_enabled BOOLEAN DEFAULT TRUE,
    pin_change_enabled BOOLEAN DEFAULT TRUE,
    last_maintenance_at DATETIME,
    next_maintenance_at DATETIME,
    last_cash_refilled_at DATETIME,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    -- Indexes for performance
    INDEX idx_atm_status (atm_status),
    INDEX idx_atm_type (atm_type),
    INDEX idx_ifsc_code (ifsc_code),
    INDEX idx_cash_balance (current_cash_balance)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='ATM machines metadata';

-- Transaction Table
CREATE TABLE IF NOT EXISTS transaction (
    transaction_id VARCHAR(50) PRIMARY KEY,
    sender_account_id VARCHAR(50),
    receiver_account_id VARCHAR(50),
    transaction_type ENUM('DEBIT', 'CREDIT', 'TRANSFER', 'WITHDRAWAL', 'DEPOSIT', 'PAYMENT', 'REFUND') NOT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    currency VARCHAR(3) DEFAULT 'INR',
    channel_type ENUM('ATM', 'UPI', 'NEFT', 'RTGS', 'IMPS') NOT NULL,
    channel_id VARCHAR(50),
    transaction_status ENUM('PENDING', 'APPROVED', 'DECLINED', 'FAILED', 'REVERSED', 'FLAGGED') DEFAULT 'PENDING',
    geo_location VARCHAR(100),
    ip_address VARCHAR(50),
    device_id VARCHAR(100),
    sender_balance_before DECIMAL(15, 2),
    sender_balance_after DECIMAL(15, 2),
    receiver_balance_before DECIMAL(15, 2),
    receiver_balance_after DECIMAL(15, 2),
    remarks TEXT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    -- Foreign Keys
    FOREIGN KEY (sender_account_id) REFERENCES account(account_id) ON DELETE RESTRICT,
    FOREIGN KEY (receiver_account_id) REFERENCES account(account_id) ON DELETE RESTRICT,
    
    -- Indexes for performance
    INDEX idx_sender_account (sender_account_id),
    INDEX idx_receiver_account (receiver_account_id),
    INDEX idx_transaction_status (transaction_status),
    INDEX idx_transaction_type (transaction_type),
    INDEX idx_channel_type (channel_type),
    INDEX idx_channel_id (channel_id),
    INDEX idx_created_at (created_at),
    INDEX idx_amount (amount)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Transaction history and audit trail';

-- Idempotency Record Table (to persist idempotency state atomically with DB transactions)
CREATE TABLE IF NOT EXISTS idempotency_record (
    atm_id VARCHAR(50) NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    session_id VARCHAR(50),
    transaction_id VARCHAR(50),
    status VARCHAR(50) NOT NULL,
    response TEXT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    expires_at DATETIME,
    
    -- Composite Primary Key for idempotency
    PRIMARY KEY (atm_id, idempotency_key),
    
    -- Indexes for performance
    INDEX idx_transaction_id (transaction_id),
    INDEX idx_status (status),
    INDEX idx_expires_at (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Idempotency tracking for duplicate prevention';

-- ============================================================================
-- EXTERNAL AUDIT EVENTS TABLE
-- ============================================================================

-- External Audit Events - Tracks transactions facilitated but not owned by us
CREATE TABLE IF NOT EXISTS external_audit_events (
    event_id VARCHAR(100) PRIMARY KEY COMMENT 'Unique event identifier (e.g., ATM-xxx, UPI-xxx)',
    channel_type VARCHAR(50) NOT NULL COMMENT 'Service channel: ATM, UPI, CARD_NETWORK, POS, etc.',
    channel_id VARCHAR(100) NOT NULL COMMENT 'Specific channel identifier (ATM ID, UPI VPA, POS terminal, etc.)',
    operation_type VARCHAR(50) NOT NULL COMMENT 'Operation: WITHDRAWAL, DEPOSIT, TRANSFER, PAYMENT, etc.',
    external_reference_id VARCHAR(200) NOT NULL COMMENT 'External system transaction reference (Card Network ID, UPI txn ID, etc.)',
    request_payload TEXT COMMENT 'JSON request payload sent to external system',
    response_payload TEXT COMMENT 'JSON response received from external system',
    status VARCHAR(20) NOT NULL COMMENT 'Event status: SUCCESS, FAILED, PENDING, TIMEOUT, DECLINED',
    related_account_id VARCHAR(50) NULL COMMENT 'Optional: Account ID if one party is our customer',
    remarks VARCHAR(500) COMMENT 'Brief description or additional context',
    processing_time_ms BIGINT NULL COMMENT 'Processing duration in milliseconds',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Event creation timestamp',
    
    INDEX idx_channel (channel_type, channel_id),
    INDEX idx_external_ref (external_reference_id),
    INDEX idx_related_account (related_account_id),
    INDEX idx_created_at (created_at),
    INDEX idx_status (status),
    
    FOREIGN KEY (related_account_id) REFERENCES account(account_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Audit trail for transactions facilitated but not owned by us';

-- ============================================================================
-- SAMPLE DATA FOR TESTING
-- ============================================================================

-- Insert sample customers (10 customers)
INSERT INTO customer (customer_id, customer_number, first_name, last_name, email, phone, customer_status, kyc_status, date_of_birth, gender, address, city, state, postal_code, country, kyc_approved_date, kyc_document_type, kyc_document_number)
VALUES 
('CUST-001', 'CN1001', 'Rahul', 'Sharma', 'rahul.sharma@example.com', '9876543210', 'ACTIVE', 'APPROVED', '1990-05-15', 'MALE', '123 MG Road', 'Bangalore', 'Karnataka', '560001', 'India', NOW(), 'AADHAAR', 'AADHAAR-001'),
('CUST-002', 'CN1002', 'Priya', 'Patel', 'priya.patel@example.com', '9876543211', 'ACTIVE', 'APPROVED', '1992-08-20', 'FEMALE', '456 Linking Road', 'Mumbai', 'Maharashtra', '400050', 'India', NOW(), 'AADHAAR', 'AADHAAR-002'),
('CUST-003', 'CN1003', 'Amit', 'Kumar', 'amit.kumar@example.com', '9876543212', 'ACTIVE', 'APPROVED', '1988-03-10', 'MALE', '789 Park Street', 'Kolkata', 'West Bengal', '700016', 'India', NOW(), 'PAN', 'PAN-003'),
('CUST-004', 'CN1004', 'Sneha', 'Reddy', 'sneha.reddy@example.com', '9876543213', 'ACTIVE', 'APPROVED', '1995-11-25', 'FEMALE', '321 Jubilee Hills', 'Hyderabad', 'Telangana', '500033', 'India', NOW(), 'AADHAAR', 'AADHAAR-004'),
('CUST-005', 'CN1005', 'Vikram', 'Singh', 'vikram.singh@example.com', '9876543214', 'ACTIVE', 'APPROVED', '1987-07-30', 'MALE', '654 Connaught Place', 'New Delhi', 'Delhi', '110001', 'India', NOW(), 'AADHAAR', 'AADHAAR-005');

-- Insert sample accounts (15 accounts - some customers have multiple accounts)
INSERT INTO account (account_id, account_number, customer_id, ifsc_code, account_type, account_status, balance, hold_amount, currency, opened_at)
VALUES 
-- Customer 1 accounts (Bangalore - MG Road)
('ACCT-001', '1001234567890', 'CUST-001', 'FINS0000001', 'SAVINGS', 'ACTIVE', 50000.00, 0.00, 'INR', NOW()),
('ACCT-002', '1001234567891', 'CUST-001', 'FINS0000001', 'CURRENT', 'ACTIVE', 150000.00, 5000.00, 'INR', NOW()),
-- Customer 2 accounts (Mumbai - Andheri)
('ACCT-003', '1002345678901', 'CUST-002', 'FINS0000002', 'SAVINGS', 'ACTIVE', 75000.00, 0.00, 'INR', NOW()),
-- Customer 3 accounts (Kolkata - Park Street)
('ACCT-004', '1003456789012', 'CUST-003', 'FINS0000003', 'SAVINGS', 'ACTIVE', 120000.00, 0.00, 'INR', NOW()),
('ACCT-005', '1003456789013', 'CUST-003', 'FINS0000003', 'CURRENT', 'ACTIVE', 250000.00, 10000.00, 'INR', NOW());


-- hsm_pin 1234: efVlvXnG3IXbcaM4joUT9CLcDo7xaYRU4dAEUPR9Ttg='
-- CVV 123: a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3
-- (primary bulk `cards` data follows below in a single, column-aware INSERT. The earlier implicit-column form
-- was removed to avoid duplicate-key/format issues during automated initialization.)
INSERT INTO cards (card_id, account_id, card_number, card_type, card_status, credit_limit, available_credit, hsm_pin, key_version, master_key_id, cvv_hash, network, issued_at, expiry_at, is_kyc_verified, is_international_allowed, two_factor_enabled)
VALUES 
-- Debit cards (hsm_pin will be properly encrypted on first card issuance or migration script)
('CARD-001', 'ACCT-001', '4532123456789001', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'xHdAnXAy1ZS+4Lfsi4daXZ4EHJ2JnrkrifujQtUlqo0=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-01-01', '2029-01-01', TRUE, FALSE, TRUE),
('CARD-002', 'ACCT-002', '5234567890123002', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'efVlvXnG3IXbcaM4joUT9CLcDo7xaYRU4dAEUPR9Ttg=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'MASTERCARD', '2024-01-15', '2029-01-15', TRUE, TRUE, TRUE),
-- Credit cards
('CARD-003', 'ACCT-002', '3782345678901016', 'CREDIT', 'ACTIVE', 100000.00, 100000.00, 'efVlvXnG3IXbcaM4joUT9CLcDo7xaYRU4dAEUPR9Ttg=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'AMEX', '2024-01-01', '2029-01-01', TRUE, TRUE, TRUE),
('CARD-004', 'ACCT-003', '3782456789012017', 'CREDIT', 'ACTIVE', 150000.00, 145000.00, 'efVlvXnG3IXbcaM4joUT9CLcDo7xaYRU4dAEUPR9Ttg=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'AMEX', '2024-02-01', '2029-02-01', TRUE, TRUE, TRUE);

-- Insert sample ATMs (12 ATMs across different locations)
INSERT INTO atm (atm_id, address, latitude, longitude, ifsc_code, atm_type, atm_status, total_cash_capacity, current_cash_balance, cash_withdrawal_enabled, cash_deposit_enabled, balance_inquiry_enabled, mini_statement_enabled, pin_change_enabled, last_cash_refilled_at)
VALUES 
('ATM0000001', 'MG Road, Bangalore', 12.9716000, 77.5946000, 'FINS0000001', 'ONSITE', 'ONLINE', 2000000.00, 1500000.00, TRUE, TRUE, TRUE, TRUE, TRUE, NOW()),
('ATM0000002', 'Koramangala, Bangalore', 12.9279000, 77.6271000, 'FINS0000001', 'OFFSITE', 'ONLINE', 2000000.00, 1200000.00, TRUE, FALSE, TRUE, TRUE, TRUE, NOW());

-- Insert sample transactions (30 transactions for testing)
INSERT INTO transaction (transaction_id, sender_account_id, receiver_account_id, transaction_type, amount, currency, channel_type, channel_id, transaction_status, sender_balance_before, sender_balance_after, receiver_balance_before, receiver_balance_after, remarks, created_at)
VALUES 
-- Withdrawals
('TXN-001', 'ACCT-001', NULL, 'WITHDRAWAL', 5000.00, 'INR', 'ATM', 'ATM0000001', 'APPROVED', 55000.00, 50000.00, NULL, NULL, 'ATM Withdrawal at ATM0000001', DATE_SUB(NOW(), INTERVAL 5 DAY)),
-- Deposits
('TXN-002', NULL, 'ACCT-001', 'DEPOSIT', 20000.00, 'INR', 'ATM', 'ATM0000001', 'APPROVED', NULL, NULL, 50000.00, 70000.00, 'ATM Deposit at ATM0000001', DATE_SUB(NOW(), INTERVAL 4 DAY)),

-- Transfers
('TXN-003', 'ACCT-002', 'ACCT-003', 'TRANSFER', 10000.00, 'INR', 'ATM', 'ATM0000001', 'APPROVED', 150000.00, 140000.00, 75000.00, 85000.00, 'ATM Transfer', DATE_SUB(NOW(), INTERVAL 5 DAY)),
-- UPI Transactions
('TXN-004', 'ACCT-003', 'ACCT-001', 'TRANSFER', 5000.00, 'INR', 'UPI', 'UPI-002', 'APPROVED', 85000.00, 80000.00, 70000.00, 75000.00, 'UPI Payment', DATE_SUB(NOW(), INTERVAL 1 DAY)),
-- NEFT Transactions
('TXN-005', 'ACCT-004', 'ACCT-002', 'TRANSFER', 25000.00, 'INR', 'NEFT', 'NEFT-001', 'APPROVED', 120000.00, 95000.00, 140000.00, 165000.00, 'NEFT Transfer', DATE_SUB(NOW(), INTERVAL 2 DAY)),
-- Failed Transactions
('TXN-006', 'ACCT-005', NULL, 'WITHDRAWAL', 50000.00, 'INR', 'ATM', 'ATM0000001', 'DECLINED', 250000.00, 250000.00, NULL, NULL, 'Insufficient funds', DATE_SUB(NOW(), INTERVAL 1 DAY)),
-- Recent transactions (last 24 hours)
('TXN-007', 'ACCT-001', NULL, 'WITHDRAWAL', 2000.00, 'INR', 'ATM', 'ATM0000001', 'APPROVED', 75000.00, 73000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 12 HOUR)),
-- Additional test transactions
('TXN-008', 'ACCT-001', NULL, 'WITHDRAWAL', 4000.00, 'INR', 'ATM', 'ATM0000002', 'APPROVED', 73000.00, 69000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 30 MINUTE));

-- ============================================================================
-- DATA VERIFICATION AND STATISTICS
-- ============================================================================

-- Display summary statistics
SELECT 'Database Setup Complete!' AS Status;
SELECT COUNT(*) AS Total_Customers FROM customer;
SELECT COUNT(*) AS Total_Accounts FROM account;
SELECT COUNT(*) AS Total_Cards FROM cards;
SELECT COUNT(*) AS Total_ATMs FROM atm;
SELECT COUNT(*) AS Total_Transactions FROM transaction;
SELECT SUM(balance) AS Total_Balance_In_System FROM account WHERE account_status = 'ACTIVE';
SELECT COUNT(*) AS Active_Cards FROM cards WHERE card_status = 'ACTIVE';
SELECT COUNT(*) AS Online_ATMs FROM atm WHERE atm_status = 'ONLINE';

-- ============================================================================
-- END OF SCHEMA
-- ============================================================================
