-- Drop tables in correct order to handle foreign keys
DROP TABLE IF EXISTS idempotency_record;
DROP TABLE IF EXISTS transaction;
DROP TABLE IF EXISTS cards;
DROP TABLE IF EXISTS account;
DROP TABLE IF EXISTS atm;
DROP TABLE IF EXISTS branch;
DROP TABLE IF EXISTS customer;
DROP TABLE IF EXISTS address;

-- Address Table
CREATE TABLE address (
    address_id VARCHAR(50) PRIMARY KEY,
    address_line1 VARCHAR(255),
    address_line2 VARCHAR(255),
    city VARCHAR(100),
    state VARCHAR(100),
    postal_code VARCHAR(20),
    country VARCHAR(100) DEFAULT 'India',
    latitude DECIMAL(10,7),
    longitude DECIMAL(10,7),
    is_verified BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Branch Table
CREATE TABLE branch (
    branch_id VARCHAR(50) PRIMARY KEY,
    ifsc_code VARCHAR(20) UNIQUE,
    branch_name VARCHAR(100),
    branch_type VARCHAR(20),
    address_id VARCHAR(50),
    manager_name VARCHAR(100),
    contact_phone VARCHAR(20),
    contact_email VARCHAR(100),
    services_offered TEXT,
    working_hours VARCHAR(100),
    established_date DATE,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (address_id) REFERENCES address(address_id)
);

-- Customer Table
CREATE TABLE customer (
    customer_id VARCHAR(50) PRIMARY KEY,
    customer_number VARCHAR(20) UNIQUE NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100),
    date_of_birth DATE,
    gender VARCHAR(10),
    email VARCHAR(255),
    phone VARCHAR(20),
    address_id VARCHAR(50),
    kyc_approved_date TIMESTAMP,
    kyc_document_type VARCHAR(50),
    kyc_document_number VARCHAR(100),
    customer_status VARCHAR(20) DEFAULT 'ACTIVE',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (address_id) REFERENCES address(address_id)
);

-- Account Table
CREATE TABLE account (
    account_id VARCHAR(50) PRIMARY KEY,
    account_number VARCHAR(20) UNIQUE,
    customer_id VARCHAR(50),
    ifsc_code VARCHAR(20),
    account_type VARCHAR(20),
    account_status VARCHAR(20) DEFAULT 'ACTIVE',
    balance DECIMAL(15,2) DEFAULT 0.00,
    hold_amount DECIMAL(15,2) DEFAULT 0.00,
    currency VARCHAR(3) DEFAULT 'INR',
    opened_at TIMESTAMP,
    closed_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id) REFERENCES customer(customer_id)
);

-- Cards Table
CREATE TABLE cards (
    card_id VARCHAR(50) PRIMARY KEY,
    card_number VARCHAR(16) UNIQUE NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    card_type VARCHAR(20) NOT NULL,
    card_status VARCHAR(20) DEFAULT 'ACTIVE',
    credit_limit DECIMAL(15,2) DEFAULT 0.00,
    available_credit DECIMAL(15,2) DEFAULT 0.00,
    two_factor_enabled BOOLEAN DEFAULT FALSE,
    is_virtual BOOLEAN DEFAULT FALSE,
    is_kyc_verified BOOLEAN DEFAULT FALSE,
    is_international_allowed BOOLEAN DEFAULT FALSE,
    fraud_flag BOOLEAN DEFAULT FALSE,
    failed_pin_attempts INT,
    hsm_pin VARCHAR(255),
    cvv_hash VARCHAR(64) NOT NULL,
    risk_score INT,
    network VARCHAR(20),
    master_key_id VARCHAR(50),
    key_version VARCHAR(20),
    activated_at TIMESTAMP,
    blocked_at TIMESTAMP,
    last_used_at TIMESTAMP,
    issued_at DATE,
    expiry_at DATE NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (account_id) REFERENCES account(account_id)
);

-- ATM Table
CREATE TABLE atm (
    atm_id VARCHAR(50) PRIMARY KEY,
    address_id VARCHAR(50),
    branch_id VARCHAR(50),
    atm_type VARCHAR(20) DEFAULT 'OFFSITE',
    atm_status VARCHAR(20) DEFAULT 'ONLINE',
    total_cash_capacity DECIMAL(15,2) DEFAULT 2000000.00,
    current_cash_balance DECIMAL(15,2) DEFAULT 0.00,
    cash_withdrawal_enabled BOOLEAN DEFAULT TRUE,
    cash_deposit_enabled BOOLEAN DEFAULT FALSE,
    balance_inquiry_enabled BOOLEAN DEFAULT TRUE,
    mini_statement_enabled BOOLEAN DEFAULT TRUE,
    pin_change_enabled BOOLEAN DEFAULT TRUE,
    last_maintenance_at TIMESTAMP,
    next_maintenance_at TIMESTAMP,
    last_cash_refilled_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (address_id) REFERENCES address(address_id),
    FOREIGN KEY (branch_id) REFERENCES branch(branch_id)
);

-- Transaction Table
CREATE TABLE transaction (
    transaction_id VARCHAR(50) PRIMARY KEY,
    sender_account_id VARCHAR(50),
    receiver_account_id VARCHAR(50),
    transaction_type VARCHAR(20) NOT NULL,
    amount DECIMAL(15,2) NOT NULL,
    currency VARCHAR(10) DEFAULT 'INR',
    channel_type VARCHAR(20),
    channel_id VARCHAR(50),
    transaction_status VARCHAR(20) NOT NULL,
    geo_location VARCHAR(255),
    ip_address VARCHAR(50),
    device_id VARCHAR(100),
    sender_balance_before DECIMAL(15,2),
    sender_balance_after DECIMAL(15,2),
    receiver_balance_before DECIMAL(15,2),
    receiver_balance_after DECIMAL(15,2),
    remarks TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (sender_account_id) REFERENCES account(account_id),
    FOREIGN KEY (receiver_account_id) REFERENCES account(account_id)
);

-- Idempotency Record Table
CREATE TABLE idempotency_record (
    atm_id VARCHAR(50) NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    session_id VARCHAR(50),
    transaction_id VARCHAR(50),
    status VARCHAR(50) NOT NULL,
    response TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP,
    PRIMARY KEY (atm_id, idempotency_key)
);
