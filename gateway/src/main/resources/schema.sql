-- Database Schema for Banking System ATM Gateway
-- This schema supports the ATM-Flow.md design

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
    INDEX idx_customer_number (customer_number),
    INDEX idx_email (email),
    INDEX idx_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Account Table
CREATE TABLE IF NOT EXISTS account (
    account_id VARCHAR(50) PRIMARY KEY,
    account_number VARCHAR(20) UNIQUE NOT NULL,
    customer_id VARCHAR(50) NOT NULL,
    branch_id VARCHAR(50),
    account_type ENUM('SAVINGS', 'CURRENT', 'FIXED_DEPOSIT') NOT NULL,
    account_status ENUM('ACTIVE', 'INACTIVE', 'FROZEN', 'CLOSED') DEFAULT 'ACTIVE',
    balance DECIMAL(15, 2) DEFAULT 0.00,
    hold_amount DECIMAL(15, 2) DEFAULT 0.00,
    currency VARCHAR(3) DEFAULT 'INR',
    opened_at DATETIME,
    closed_at DATETIME,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id) REFERENCES customer(customer_id),
    INDEX idx_account_number (account_number),
    INDEX idx_customer_id (customer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    vault_pin_ref VARCHAR(255),
    risk_score INT,
    network VARCHAR(20),
    activated_at DATETIME,
    blocked_at DATETIME,
    last_used_at DATETIME,
    issued_at DATE,
    expiry_at DATE,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (account_id) REFERENCES account(account_id),
    INDEX idx_card_number (card_number),
    INDEX idx_account_id (account_id),
    INDEX idx_card_status (card_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ATM Table
CREATE TABLE IF NOT EXISTS atm (
    atm_id VARCHAR(50) PRIMARY KEY,
    address TEXT,
    geo_coordinates VARCHAR(100),
    branch_id VARCHAR(50),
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
    INDEX idx_atm_status (atm_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    FOREIGN KEY (sender_account_id) REFERENCES account(account_id),
    FOREIGN KEY (receiver_account_id) REFERENCES account(account_id),
    INDEX idx_sender_account (sender_account_id),
    INDEX idx_receiver_account (receiver_account_id),
    INDEX idx_transaction_status (transaction_status),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Sample Data Insertion (for testing)

-- Insert sample customer
INSERT INTO customer (customer_id, customer_number, first_name, last_name, email, phone, customer_status, kyc_status, date_of_birth, gender)
VALUES 
('CUST-001', 'CN1001', 'Rahul', 'Sharma', 'rahul.sharma@example.com', '9876543210', 'ACTIVE', 'APPROVED', '1990-05-15', 'MALE');

-- Insert sample account
INSERT INTO account (account_id, account_number, customer_id, account_type, account_status, balance, hold_amount, opened_at)
VALUES 
('ACCT-100392', '78012421422', 'CUST-001', 'SAVINGS', 'ACTIVE', 50000.00, 0.00, NOW());

-- Insert sample card
INSERT INTO cards (card_id, account_id, card_number, card_type, card_status, vault_pin_ref, network, issued_at, expiry_at, is_kyc_verified)
VALUES 
('CARD-001', 'ACCT-100392', '5234567890123456', 'DEBIT', 'ACTIVE', 'HSM_REF_001', 'MASTERCARD', '2024-01-01', '2028-12-12', TRUE);

-- Insert sample ATM
INSERT INTO atm (atm_id, address, atm_type, atm_status, total_cash_capacity, current_cash_balance, cash_withdrawal_enabled, cash_deposit_enabled)
VALUES 
('ATM1234', 'MG Road, Bangalore', 'OFFSITE', 'ONLINE', 2000000.00, 1500000.00, TRUE, TRUE);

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
    PRIMARY KEY (atm_id, idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
