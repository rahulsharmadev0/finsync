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
    hsm_pin VARCHAR(255),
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
('CUST-005', 'CN1005', 'Vikram', 'Singh', 'vikram.singh@example.com', '9876543214', 'ACTIVE', 'APPROVED', '1987-07-30', 'MALE', '654 Connaught Place', 'New Delhi', 'Delhi', '110001', 'India', NOW(), 'AADHAAR', 'AADHAAR-005'),
('CUST-006', 'CN1006', 'Ananya', 'Iyer', 'ananya.iyer@example.com', '9876543215', 'ACTIVE', 'PENDING', '1993-02-14', 'FEMALE', '987 Anna Salai', 'Chennai', 'Tamil Nadu', '600002', 'India', NULL, 'AADHAAR', 'AADHAAR-006'),
('CUST-007', 'CN1007', 'Rohan', 'Mehta', 'rohan.mehta@example.com', '9876543216', 'INACTIVE', 'APPROVED', '1991-09-05', 'MALE', '147 Ashram Road', 'Ahmedabad', 'Gujarat', '380009', 'India', NOW(), 'PAN', 'PAN-007'),
('CUST-008', 'CN1008', 'Kavya', 'Nair', 'kavya.nair@example.com', '9876543217', 'ACTIVE', 'APPROVED', '1994-12-18', 'FEMALE', '258 Marine Drive', 'Kochi', 'Kerala', '682011', 'India', NOW(), 'AADHAAR', 'AADHAAR-008'),
('CUST-009', 'CN1009', 'Arjun', 'Gupta', 'arjun.gupta@example.com', '9876543218', 'ACTIVE', 'APPROVED', '1989-04-22', 'MALE', '369 Civil Lines', 'Jaipur', 'Rajasthan', '302006', 'India', NOW(), 'AADHAAR', 'AADHAAR-009'),
('CUST-010', 'CN1010', 'Isha', 'Desai', 'isha.desai@example.com', '9876543219', 'ACTIVE', 'APPROVED', '1996-06-08', 'FEMALE', '741 Boat Club Road', 'Pune', 'Maharashtra', '411001', 'India', NOW(), 'PAN', 'PAN-010');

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
('ACCT-005', '1003456789013', 'CUST-003', 'FINS0000003', 'CURRENT', 'ACTIVE', 250000.00, 10000.00, 'INR', NOW()),
-- Customer 4 accounts (Hyderabad - Jubilee Hills)
('ACCT-006', '1004567890123', 'CUST-004', 'FINS0000004', 'SAVINGS', 'ACTIVE', 45000.00, 0.00, 'INR', NOW()),
-- Customer 5 accounts (Bangalore - MG Road)
('ACCT-007', '1005678901234', 'CUST-005', 'FINS0000001', 'CURRENT', 'ACTIVE', 180000.00, 0.00, 'INR', NOW()),
('ACCT-008', '1005678901235', 'CUST-005', 'FINS0000001', 'SAVINGS', 'ACTIVE', 95000.00, 0.00, 'INR', NOW()),
-- Customer 6 accounts (Chennai - T Nagar)
('ACCT-009', '1006789012345', 'CUST-006', 'FINS0000005', 'SAVINGS', 'FROZEN', 30000.00, 0.00, 'INR', NOW()),
-- Customer 7 accounts (Mumbai - Andheri)
('ACCT-010', '1007890123456', 'CUST-007', 'FINS0000002', 'SAVINGS', 'INACTIVE', 25000.00, 0.00, 'INR', NOW()),
-- Customer 8 accounts (Kochi - Marine Drive)
('ACCT-011', '1008901234567', 'CUST-008', 'FINS0000006', 'SAVINGS', 'ACTIVE', 85000.00, 0.00, 'INR', NOW()),
-- Customer 9 accounts (Bangalore - MG Road)
('ACCT-012', '1009012345678', 'CUST-009', 'FINS0000001', 'CURRENT', 'ACTIVE', 200000.00, 15000.00, 'INR', NOW()),
-- Customer 10 accounts (Kolkata - Park Street)
('ACCT-013', '1010123456789', 'CUST-010', 'FINS0000003', 'SAVINGS', 'ACTIVE', 65000.00, 0.00, 'INR', NOW()),
('ACCT-014', '1010123456790', 'CUST-010', 'FINS0000003', 'CURRENT', 'ACTIVE', 135000.00, 0.00, 'INR', NOW()),
-- Additional test account with high balance (Bangalore)
('ACCT-015', '1011234567890', 'CUST-001', 'FINS0000001', 'SAVINGS', 'ACTIVE', 500000.00, 0.00, 'INR', NOW());

-- Insert sample cards (20 cards - mix of debit and credit)
-- Note: CVV hashes are SHA-256 hashes of sample CVVs (123, 456, 789, etc.)
-- CVV 123 hash: a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3
-- CVV 456 hash: b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0
-- CVV 789 hash: 13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0
VALUES 
('CARD-001', 'ACCT-001', '4532123456789001', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_001', 'HSM_PIN_001', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-01-01', '2029-01-01', TRUE, FALSE, TRUE),
('CARD-002', 'ACCT-002', '5234567890123002', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_002', 'HSM_PIN_002', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-01-15', '2029-01-15', TRUE, TRUE, TRUE),
('CARD-003', 'ACCT-003', '6011123456789003', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_003', 'HSM_PIN_003', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'RUPAY', '2024-02-01', '2029-02-01', TRUE, FALSE, FALSE),
('CARD-004', 'ACCT-004', '4532234567890004', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_004', 'HSM_PIN_004', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-02-15', '2029-02-15', TRUE, FALSE, TRUE),
('CARD-005', 'ACCT-005', '5234678901234005', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_005', 'HSM_PIN_005', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-03-01', '2029-03-01', TRUE, TRUE, TRUE),
('CARD-006', 'ACCT-006', '6011234567890006', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_006', 'HSM_PIN_006', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'RUPAY', '2024-03-15', '2029-03-15', TRUE, FALSE, FALSE),
('CARD-007', 'ACCT-007', '4532345678901007', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_007', 'HSM_PIN_007', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-04-01', '2029-04-01', TRUE, TRUE, TRUE),
('CARD-008', 'ACCT-008', '5234789012340008', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_008', 'HSM_PIN_008', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-04-15', '2029-04-15', TRUE, FALSE, TRUE),
('CARD-009', 'ACCT-009', '6011345678900009', 'DEBIT', 'BLOCKED', 0.00, 0.00, 'HSM_PIN_009', 'HSM_PIN_009', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'RUPAY', '2024-05-01', '2029-05-01', TRUE, FALSE, FALSE),
('CARD-010', 'ACCT-010', '4532456789010010', 'DEBIT', 'SUSPENDED', 0.00, 0.00, 'HSM_PIN_010', 'HSM_PIN_010', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-05-15', '2029-05-15', TRUE, FALSE, FALSE),
('CARD-011', 'ACCT-011', '5234890123400011', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_011', 'HSM_PIN_011', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-06-01', '2029-06-01', TRUE, FALSE, TRUE),
('CARD-012', 'ACCT-012', '6011456789000012', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_012', 'HSM_PIN_012', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'RUPAY', '2024-06-15', '2029-06-15', TRUE, FALSE, TRUE),
('CARD-013', 'ACCT-013', '4532567890100013', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_013', 'HSM_PIN_013', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-07-01', '2029-07-01', TRUE, TRUE, TRUE),
('CARD-014', 'ACCT-014', '5234901234000014', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_014', 'HSM_PIN_014', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-07-15', '2029-07-15', TRUE, TRUE, TRUE),
('CARD-015', 'ACCT-015', '6011567890000015', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_015', 'HSM_PIN_015', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'RUPAY', '2024-08-01', '2029-08-01', TRUE, FALSE, FALSE),
('CARD-016', 'ACCT-002', '3782345678901016', 'CREDIT', 'ACTIVE', 100000.00, 100000.00, 'HSM_PIN_016', 'HSM_PIN_016', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'AMEX', '2024-01-01', '2029-01-01', TRUE, TRUE, TRUE),
('CARD-017', 'ACCT-005', '3782456789012017', 'CREDIT', 'ACTIVE', 150000.00, 145000.00, 'HSM_PIN_017', 'HSM_PIN_017', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'AMEX', '2024-02-01', '2029-02-01', TRUE, TRUE, TRUE),
('CARD-018', 'ACCT-007', '5234567890123018', 'CREDIT', 'ACTIVE', 200000.00, 180000.00, 'HSM_PIN_018', 'HSM_PIN_018', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'MASTERCARD', '2024-03-01', '2029-03-01', TRUE, TRUE, TRUE),
('CARD-019', 'ACCT-012', '4532678901234019', 'CREDIT', 'ACTIVE', 250000.00, 250000.00, 'HSM_PIN_019', 'HSM_PIN_019', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-04-01', '2029-04-01', TRUE, TRUE, TRUE),
('CARD-020', 'ACCT-014', '5234012345678020', 'CREDIT', 'ACTIVE', 120000.00, 115000.00, 'HSM_PIN_020', 'HSM_PIN_020', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-05-01', '2029-05-01', TRUE, TRUE, TRUE);
INSERT INTO cards (card_id, account_id, card_number, card_type, card_status, credit_limit, available_credit, hsm_pin, cvv_hash, network, issued_at, expiry_at, is_kyc_verified, is_international_allowed, two_factor_enabled)
VALUES 
-- Debit cards
('CARD-001', 'ACCT-001', '4532123456789001', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_001', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-01-01', '2029-01-01', TRUE, FALSE, TRUE),
('CARD-002', 'ACCT-002', '5234567890123002', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_002', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-01-15', '2029-01-15', TRUE, TRUE, TRUE),
('CARD-003', 'ACCT-003', '6011123456789003', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_003', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'RUPAY', '2024-02-01', '2029-02-01', TRUE, FALSE, FALSE),
('CARD-004', 'ACCT-004', '4532234567890004', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_004', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-02-15', '2029-02-15', TRUE, FALSE, TRUE),
('CARD-005', 'ACCT-005', '5234678901234005', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_005', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-03-01', '2029-03-01', TRUE, TRUE, TRUE),
('CARD-006', 'ACCT-006', '6011234567890006', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_006', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'RUPAY', '2024-03-15', '2029-03-15', TRUE, FALSE, FALSE),
('CARD-007', 'ACCT-007', '4532345678901007', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_007', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-04-01', '2029-04-01', TRUE, TRUE, TRUE),
('CARD-008', 'ACCT-008', '5234789012340008', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_008', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-04-15', '2029-04-15', TRUE, FALSE, TRUE),
('CARD-009', 'ACCT-009', '6011345678900009', 'DEBIT', 'BLOCKED', 0.00, 0.00, 'HSM_PIN_009', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'RUPAY', '2024-05-01', '2029-05-01', TRUE, FALSE, FALSE),
('CARD-010', 'ACCT-010', '4532456789010010', 'DEBIT', 'SUSPENDED', 0.00, 0.00, 'HSM_PIN_010', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-05-15', '2029-05-15', TRUE, FALSE, FALSE),
('CARD-011', 'ACCT-011', '5234890123400011', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_011', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-06-01', '2029-06-01', TRUE, FALSE, TRUE),
('CARD-012', 'ACCT-012', '6011456789000012', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_012', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'RUPAY', '2024-06-15', '2029-06-15', TRUE, FALSE, TRUE),
('CARD-013', 'ACCT-013', '4532567890100013', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_013', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-07-01', '2029-07-01', TRUE, TRUE, TRUE),
('CARD-014', 'ACCT-014', '5234901234000014', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_014', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-07-15', '2029-07-15', TRUE, TRUE, TRUE),
('CARD-015', 'ACCT-015', '6011567890000015', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HSM_PIN_015', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'RUPAY', '2024-08-01', '2029-08-01', TRUE, FALSE, FALSE),
-- Credit cards
('CARD-016', 'ACCT-002', '3782345678901016', 'CREDIT', 'ACTIVE', 100000.00, 100000.00, 'HSM_PIN_016', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'AMEX', '2024-01-01', '2029-01-01', TRUE, TRUE, TRUE),
('CARD-017', 'ACCT-005', '3782456789012017', 'CREDIT', 'ACTIVE', 150000.00, 145000.00, 'HSM_PIN_017', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'AMEX', '2024-02-01', '2029-02-01', TRUE, TRUE, TRUE),
('CARD-018', 'ACCT-007', '5234567890123018', 'CREDIT', 'ACTIVE', 200000.00, 180000.00, 'HSM_PIN_018', '13b4e5ac59f27962c0b7d794abc1b4614da9a1d4f15f7d8f10d7d0e5c8f5e2c0', 'MASTERCARD', '2024-03-01', '2029-03-01', TRUE, TRUE, TRUE),
('CARD-019', 'ACCT-012', '4532678901234019', 'CREDIT', 'ACTIVE', 250000.00, 250000.00, 'HSM_PIN_019', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-04-01', '2029-04-01', TRUE, TRUE, TRUE),
('CARD-020', 'ACCT-014', '5234012345678020', 'CREDIT', 'ACTIVE', 120000.00, 115000.00, 'HSM_PIN_020', 'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0', 'MASTERCARD', '2024-05-01', '2029-05-01', TRUE, TRUE, TRUE);

-- Insert sample ATMs (12 ATMs across different locations)
INSERT INTO atm (atm_id, address, latitude, longitude, ifsc_code, atm_type, atm_status, total_cash_capacity, current_cash_balance, cash_withdrawal_enabled, cash_deposit_enabled, balance_inquiry_enabled, mini_statement_enabled, pin_change_enabled, last_cash_refilled_at)
VALUES 
('ATM-BLR-001', 'MG Road, Bangalore', 12.9716000, 77.5946000, 'FINS0000001', 'ONSITE', 'ONLINE', 2000000.00, 1500000.00, TRUE, TRUE, TRUE, TRUE, TRUE, NOW()),
('ATM-BLR-002', 'Koramangala, Bangalore', 12.9279000, 77.6271000, 'FINS0000001', 'OFFSITE', 'ONLINE', 2000000.00, 1200000.00, TRUE, FALSE, TRUE, TRUE, TRUE, NOW()),
('ATM-MUM-001', 'Andheri West, Mumbai', 19.1136000, 72.8697000, 'FINS0000002', 'ONSITE', 'ONLINE', 3000000.00, 2500000.00, TRUE, TRUE, TRUE, TRUE, TRUE, NOW()),
('ATM-MUM-002', 'Bandra, Mumbai', 19.0596000, 72.8295000, 'FINS0000002', 'OFFSITE', 'ONLINE', 2000000.00, 900000.00, TRUE, FALSE, TRUE, TRUE, FALSE, NOW()),
('ATM-DEL-001', 'Connaught Place, Delhi', 28.6315000, 77.2167000, 'FINS0000007', 'ONSITE', 'ONLINE', 2500000.00, 1800000.00, TRUE, TRUE, TRUE, TRUE, TRUE, NOW()),
('ATM-DEL-002', 'Karol Bagh, Delhi', 28.6519000, 77.1909000, NULL, 'OFFSITE', 'ONLINE', 2000000.00, 500000.00, TRUE, FALSE, TRUE, TRUE, TRUE, NOW()),
('ATM-HYD-001', 'Jubilee Hills, Hyderabad', 17.4239000, 78.4738000, 'FINS0000004', 'ONSITE', 'ONLINE', 2000000.00, 1600000.00, TRUE, TRUE, TRUE, TRUE, TRUE, NOW()),
('ATM-CHN-001', 'T Nagar, Chennai', 13.0418000, 80.2341000, 'FINS0000005', 'OFFSITE', 'ONLINE', 2000000.00, 1100000.00, TRUE, FALSE, TRUE, TRUE, TRUE, NOW()),
('ATM-KOL-001', 'Park Street, Kolkata', 22.5549000, 88.3514000, 'FINS0000003', 'ONSITE', 'ONLINE', 2000000.00, 1300000.00, TRUE, TRUE, TRUE, TRUE, TRUE, NOW()),
('ATM-PUN-001', 'FC Road, Pune', 18.5204000, 73.8567000, 'FINS0000008', 'OFFSITE', 'MAINTENANCE', 2000000.00, 800000.00, FALSE, FALSE, FALSE, FALSE, FALSE, NOW()),
('ATM-AHM-001', 'Ashram Road, Ahmedabad', 23.0225000, 72.5714000, NULL, 'OFFSITE', 'ONLINE', 2000000.00, 1400000.00, TRUE, FALSE, TRUE, TRUE, TRUE, NOW()),
('ATM-BLR-003', 'Whitefield, Bangalore', 12.9698000, 77.7499000, 'FINS0000001', 'OFFSITE', 'OUT_OF_SERVICE', 2000000.00, 0.00, FALSE, FALSE, FALSE, FALSE, FALSE, NULL);

-- Insert sample transactions (30 transactions for testing)
INSERT INTO transaction (transaction_id, sender_account_id, receiver_account_id, transaction_type, amount, currency, channel_type, channel_id, transaction_status, sender_balance_before, sender_balance_after, receiver_balance_before, receiver_balance_after, remarks, created_at)
VALUES 
-- Withdrawals
('TXN-001', 'ACCT-001', NULL, 'WITHDRAWAL', 5000.00, 'INR', 'ATM', 'ATM-BLR-001', 'APPROVED', 55000.00, 50000.00, NULL, NULL, 'ATM Withdrawal at ATM-BLR-001', DATE_SUB(NOW(), INTERVAL 5 DAY)),
('TXN-002', 'ACCT-003', NULL, 'WITHDRAWAL', 10000.00, 'INR', 'ATM', 'ATM-MUM-001', 'APPROVED', 85000.00, 75000.00, NULL, NULL, 'ATM Withdrawal at ATM-MUM-001', DATE_SUB(NOW(), INTERVAL 4 DAY)),
('TXN-003', 'ACCT-004', NULL, 'WITHDRAWAL', 8000.00, 'INR', 'ATM', 'ATM-KOL-001', 'APPROVED', 128000.00, 120000.00, NULL, NULL, 'ATM Withdrawal at ATM-KOL-001', DATE_SUB(NOW(), INTERVAL 3 DAY)),
('TXN-004', 'ACCT-007', NULL, 'WITHDRAWAL', 15000.00, 'INR', 'ATM', 'ATM-DEL-001', 'APPROVED', 195000.00, 180000.00, NULL, NULL, 'ATM Withdrawal at ATM-DEL-001', DATE_SUB(NOW(), INTERVAL 2 DAY)),
('TXN-005', 'ACCT-011', NULL, 'WITHDRAWAL', 7000.00, 'INR', 'ATM', 'ATM-CHN-001', 'APPROVED', 92000.00, 85000.00, NULL, NULL, 'ATM Withdrawal at ATM-CHN-001', DATE_SUB(NOW(), INTERVAL 1 DAY)),
-- Deposits
('TXN-006', NULL, 'ACCT-001', 'DEPOSIT', 20000.00, 'INR', 'ATM', 'ATM-BLR-001', 'APPROVED', NULL, NULL, 30000.00, 50000.00, 'ATM Deposit at ATM-BLR-001', DATE_SUB(NOW(), INTERVAL 4 DAY)),
('TXN-007', NULL, 'ACCT-006', 'DEPOSIT', 15000.00, 'INR', 'ATM', 'ATM-HYD-001', 'APPROVED', NULL, NULL, 30000.00, 45000.00, 'ATM Deposit at ATM-HYD-001', DATE_SUB(NOW(), INTERVAL 3 DAY)),
('TXN-008', NULL, 'ACCT-008', 'DEPOSIT', 25000.00, 'INR', 'ATM', 'ATM-BLR-002', 'APPROVED', NULL, NULL, 70000.00, 95000.00, 'ATM Deposit at ATM-BLR-002', DATE_SUB(NOW(), INTERVAL 2 DAY)),
-- Transfers
('TXN-009', 'ACCT-002', 'ACCT-003', 'TRANSFER', 10000.00, 'INR', 'ATM', 'ATM-BLR-001', 'APPROVED', 160000.00, 150000.00, 65000.00, 75000.00, 'ATM Transfer', DATE_SUB(NOW(), INTERVAL 5 DAY)),
('TXN-010', 'ACCT-005', 'ACCT-004', 'TRANSFER', 20000.00, 'INR', 'ATM', 'ATM-KOL-001', 'APPROVED', 270000.00, 250000.00, 100000.00, 120000.00, 'ATM Transfer', DATE_SUB(NOW(), INTERVAL 4 DAY)),
('TXN-011', 'ACCT-012', 'ACCT-013', 'TRANSFER', 15000.00, 'INR', 'ATM', 'ATM-DEL-001', 'APPROVED', 215000.00, 200000.00, 50000.00, 65000.00, 'ATM Transfer', DATE_SUB(NOW(), INTERVAL 3 DAY)),
('TXN-012', 'ACCT-014', 'ACCT-008', 'TRANSFER', 5000.00, 'INR', 'ATM', 'ATM-BLR-001', 'APPROVED', 140000.00, 135000.00, 90000.00, 95000.00, 'ATM Transfer', DATE_SUB(NOW(), INTERVAL 2 DAY)),
-- UPI Transactions
('TXN-013', 'ACCT-001', 'ACCT-006', 'TRANSFER', 3000.00, 'INR', 'UPI', 'UPI-001', 'APPROVED', 53000.00, 50000.00, 42000.00, 45000.00, 'UPI Payment', DATE_SUB(NOW(), INTERVAL 1 DAY)),
('TXN-014', 'ACCT-003', 'ACCT-011', 'TRANSFER', 5000.00, 'INR', 'UPI', 'UPI-002', 'APPROVED', 80000.00, 75000.00, 80000.00, 85000.00, 'UPI Payment', DATE_SUB(NOW(), INTERVAL 1 DAY)),
-- NEFT Transactions
('TXN-015', 'ACCT-007', 'ACCT-012', 'TRANSFER', 25000.00, 'INR', 'NEFT', 'NEFT-001', 'APPROVED', 205000.00, 180000.00, 175000.00, 200000.00, 'NEFT Transfer', DATE_SUB(NOW(), INTERVAL 2 DAY)),
('TXN-016', 'ACCT-014', 'ACCT-001', 'TRANSFER', 10000.00, 'INR', 'NEFT', 'NEFT-002', 'APPROVED', 145000.00, 135000.00, 40000.00, 50000.00, 'NEFT Transfer', DATE_SUB(NOW(), INTERVAL 1 DAY)),
-- Failed Transactions
('TXN-017', 'ACCT-006', NULL, 'WITHDRAWAL', 50000.00, 'INR', 'ATM', 'ATM-HYD-001', 'DECLINED', 45000.00, 45000.00, NULL, NULL, 'Insufficient funds', DATE_SUB(NOW(), INTERVAL 1 DAY)),
('TXN-018', 'ACCT-010', NULL, 'WITHDRAWAL', 5000.00, 'INR', 'ATM', 'ATM-MUM-002', 'FAILED', 25000.00, 25000.00, NULL, NULL, 'Account inactive', DATE_SUB(NOW(), INTERVAL 2 DAY)),
-- Recent transactions (last 24 hours)
('TXN-019', 'ACCT-001', NULL, 'WITHDRAWAL', 2000.00, 'INR', 'ATM', 'ATM-BLR-001', 'APPROVED', 52000.00, 50000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 12 HOUR)),
('TXN-020', 'ACCT-003', NULL, 'WITHDRAWAL', 3000.00, 'INR', 'ATM', 'ATM-MUM-001', 'APPROVED', 78000.00, 75000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 8 HOUR)),
('TXN-021', 'ACCT-004', 'ACCT-013', 'TRANSFER', 5000.00, 'INR', 'UPI', 'UPI-003', 'APPROVED', 125000.00, 120000.00, 60000.00, 65000.00, 'UPI Payment', DATE_SUB(NOW(), INTERVAL 6 HOUR)),
('TXN-022', 'ACCT-007', NULL, 'WITHDRAWAL', 10000.00, 'INR', 'ATM', 'ATM-DEL-001', 'APPROVED', 190000.00, 180000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 4 HOUR)),
('TXN-023', NULL, 'ACCT-011', 'DEPOSIT', 15000.00, 'INR', 'ATM', 'ATM-CHN-001', 'APPROVED', NULL, NULL, 70000.00, 85000.00, 'ATM Deposit', DATE_SUB(NOW(), INTERVAL 3 HOUR)),
('TXN-024', 'ACCT-012', 'ACCT-001', 'TRANSFER', 8000.00, 'INR', 'NEFT', 'NEFT-003', 'APPROVED', 208000.00, 200000.00, 42000.00, 50000.00, 'NEFT Transfer', DATE_SUB(NOW(), INTERVAL 2 HOUR)),
('TXN-025', 'ACCT-014', NULL, 'WITHDRAWAL', 5000.00, 'INR', 'ATM', 'ATM-BLR-002', 'APPROVED', 140000.00, 135000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 1 HOUR)),
-- Additional test transactions
('TXN-026', 'ACCT-015', NULL, 'WITHDRAWAL', 50000.00, 'INR', 'ATM', 'ATM-BLR-001', 'APPROVED', 550000.00, 500000.00, NULL, NULL, 'Large ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 6 HOUR)),
('TXN-027', 'ACCT-005', 'ACCT-015', 'TRANSFER', 100000.00, 'INR', 'RTGS', 'RTGS-001', 'APPROVED', 350000.00, 250000.00, 400000.00, 500000.00, 'RTGS Transfer', DATE_SUB(NOW(), INTERVAL 3 DAY)),
('TXN-028', 'ACCT-002', NULL, 'WITHDRAWAL', 20000.00, 'INR', 'ATM', 'ATM-BLR-001', 'APPROVED', 170000.00, 150000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 5 HOUR)),
('TXN-029', 'ACCT-008', 'ACCT-003', 'TRANSFER', 10000.00, 'INR', 'UPI', 'UPI-004', 'APPROVED', 105000.00, 95000.00, 65000.00, 75000.00, 'UPI Payment', DATE_SUB(NOW(), INTERVAL 2 HOUR)),
('TXN-030', 'ACCT-013', NULL, 'WITHDRAWAL', 4000.00, 'INR', 'ATM', 'ATM-BLR-002', 'APPROVED', 69000.00, 65000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 30 MINUTE));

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
