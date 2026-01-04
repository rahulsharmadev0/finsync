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
DROP TABLE IF EXISTS atm_binding;
DROP TABLE IF EXISTS cards;
DROP TABLE IF EXISTS account;
DROP TABLE IF EXISTS atm;
DROP TABLE IF EXISTS branch;
DROP TABLE IF EXISTS identity_verification;
DROP TABLE IF EXISTS customer;
DROP TABLE IF EXISTS users;
DROP TABLE IF EXISTS address;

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

-- Address Table (Reusable for all entities)
CREATE TABLE IF NOT EXISTS address (
    address_id VARCHAR(50) PRIMARY KEY COMMENT 'Unique address identifier',
    address_line1 VARCHAR(200) NOT NULL COMMENT 'Building/Street address',
    address_line2 VARCHAR(200) COMMENT 'Additional address details (optional)',
    city VARCHAR(100) NOT NULL COMMENT 'City name',
    state VARCHAR(100) NOT NULL COMMENT 'State/Province name',
    postal_code VARCHAR(20) NOT NULL COMMENT 'PIN/ZIP code',
    country VARCHAR(100) NOT NULL DEFAULT 'India' COMMENT 'Country name',
    latitude DECIMAL(10,7) COMMENT 'GPS latitude for location services',
    longitude DECIMAL(10,7) COMMENT 'GPS longitude for location services',
    is_verified BOOLEAN NOT NULL DEFAULT FALSE COMMENT 'Whether address has been verified',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Record creation timestamp',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Record update timestamp',
    
    -- Indexes for performance
    INDEX idx_city (city),
    INDEX idx_state (state),
    INDEX idx_postal_code (postal_code),
    INDEX idx_country (country),
    INDEX idx_verified (is_verified),
    INDEX idx_location (latitude, longitude)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Normalized address table for all entities';

-- Branch Table
CREATE TABLE IF NOT EXISTS branch (
    branch_id VARCHAR(50) PRIMARY KEY COMMENT 'Unique branch identifier (e.g., BRANCH-HDFC-MUM-001)',
    ifsc_code VARCHAR(11) NOT NULL UNIQUE COMMENT 'IFSC code of the branch (format: XXXX0XXXXXX)',
    branch_name VARCHAR(100) NOT NULL COMMENT 'Official name of the branch',
    branch_type VARCHAR(20) NOT NULL DEFAULT 'URBAN' COMMENT 'Branch type: MAIN, URBAN, RURAL, EXTENSION',
    
    -- Address (Foreign Key to address table)
    address_id VARCHAR(50) NOT NULL COMMENT 'Reference to address table',
    
    -- Contact Information
    manager_name VARCHAR(100) COMMENT 'Branch manager name',
    contact_phone VARCHAR(15) COMMENT 'Branch contact phone (format: +91-9876543210)',
    contact_email VARCHAR(100) COMMENT 'Branch email address',
    
    -- Branch Capabilities
    services_offered VARCHAR(500) COMMENT 'Comma-separated services: SAVINGS,LOANS,LOCKERS,FOREX',
    working_hours VARCHAR(100) COMMENT 'Working hours (e.g., Mon-Fri: 10AM-4PM, Sat: 10AM-2PM)',
    
    -- Metadata
    established_date DATE COMMENT 'Date when branch was established',
    is_active BOOLEAN NOT NULL DEFAULT TRUE COMMENT 'Whether branch is operational',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Record creation timestamp',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Record update timestamp',
    
    -- Foreign Keys
    FOREIGN KEY (address_id) REFERENCES address(address_id) ON DELETE RESTRICT,
    
    -- Constraints
    CONSTRAINT chk_branch_type CHECK (branch_type IN ('MAIN', 'URBAN', 'RURAL', 'EXTENSION')),
    
    -- Indexes for performance
    INDEX idx_ifsc_code (ifsc_code),
    INDEX idx_address_id (address_id),
    INDEX idx_branch_type (branch_type),
    INDEX idx_is_active (is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Branch master data with location and contact details';

-- Identity Verification Table (Generic verification system)
CREATE TABLE IF NOT EXISTS identity_verification (
    verification_id VARCHAR(50) PRIMARY KEY COMMENT 'Unique verification identifier',
    
    -- Polymorphic target
    entity_type ENUM('CUSTOMER', 'EMPLOYEE', 'BUSINESS') NOT NULL COMMENT 'Type of entity being verified',
    entity_id VARCHAR(50) NOT NULL COMMENT 'Reference to entity (customer_id, employee_id, etc.)',
    
    -- Verification type
    verification_type ENUM('KYC', 'KYB', 'AML', 'CKYC') NOT NULL COMMENT 'Type of verification process',
    
    -- Document details
    document_type VARCHAR(50) NOT NULL COMMENT 'Document type: AADHAAR, PAN, PASSPORT, DRIVING_LICENSE, VOTER_ID',
    document_number VARCHAR(100) NOT NULL COMMENT 'Document identification number',
    
    -- Verification status
    status ENUM('PENDING', 'VERIFIED', 'REJECTED', 'EXPIRED') NOT NULL DEFAULT 'PENDING' COMMENT 'Current verification status',
    verified_by VARCHAR(100) COMMENT 'Verification authority (e.g., UIDAI, Income Tax Dept)',
    verified_at DATETIME COMMENT 'Timestamp when verification was completed',
    expires_at DATETIME COMMENT 'Verification expiry timestamp (if applicable)',
    
    -- Flexible metadata (JSON for additional verification data)
    metadata JSON COMMENT 'Additional verification metadata as JSON',
    
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Record creation timestamp',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Record update timestamp',
    
    -- Constraints
    UNIQUE KEY uq_active_verification (entity_type, entity_id, verification_type),
    CONSTRAINT chk_document_not_empty CHECK (LENGTH(TRIM(document_number)) > 0),
    
    -- Indexes for performance
    INDEX idx_entity (entity_type, entity_id),
    INDEX idx_status (status),
    INDEX idx_verification_type (verification_type),
    INDEX idx_expires_at (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Generic identity verification system for all entities';

-- Customer Table
CREATE TABLE IF NOT EXISTS customer (
    customer_id VARCHAR(50) PRIMARY KEY COMMENT 'Unique customer identifier',
    customer_number VARCHAR(20) UNIQUE NOT NULL COMMENT 'Customer reference number',
    first_name VARCHAR(100) NOT NULL COMMENT 'Customer first name',
    last_name VARCHAR(100) COMMENT 'Customer last name',
    date_of_birth DATE COMMENT 'Date of birth (must be 18+ for account opening)',
    gender ENUM('MALE', 'FEMALE', 'OTHER') COMMENT 'Customer gender',
    email VARCHAR(255) UNIQUE COMMENT 'Unique email address',
    phone VARCHAR(20) COMMENT 'Contact phone number',
    
    -- Address (Foreign Key to address table)
    address_id VARCHAR(50) COMMENT 'Reference to address table (optional during registration)',
    
    -- Customer Status
    customer_status ENUM('ACTIVE', 'INACTIVE', 'SUSPENDED', 'CLOSED') NOT NULL DEFAULT 'ACTIVE' COMMENT 'Account status',
    
    -- Audit timestamps
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Record creation timestamp',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Record update timestamp',
    
    -- Foreign Keys
    FOREIGN KEY (address_id) REFERENCES address(address_id) ON DELETE SET NULL,
    
    -- Indexes for performance
    INDEX idx_customer_number (customer_number),
    INDEX idx_email (email),
    INDEX idx_phone (phone),
    INDEX idx_customer_status (customer_status),
    INDEX idx_address_id (address_id)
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
    atm_id VARCHAR(50) PRIMARY KEY COMMENT 'Unique ATM identifier',
    
    -- Address (Foreign Key to address table)
    address_id VARCHAR(50) NOT NULL COMMENT 'Reference to address table',
    
    ifsc_code VARCHAR(11) COMMENT 'IFSC code of the branch (NULL for offsite ATMs serving multiple banks)',
    atm_type ENUM('ONSITE', 'OFFSITE') DEFAULT 'OFFSITE' COMMENT 'ATM location type',
    atm_status ENUM('ONLINE', 'OFFLINE', 'MAINTENANCE', 'OUT_OF_SERVICE') DEFAULT 'ONLINE' COMMENT 'Current ATM status',
    -- NOTE: Cash capacity and balance removed - ATM Server manages cash inventory
    cash_withdrawal_enabled BOOLEAN DEFAULT TRUE COMMENT 'Is withdrawal service enabled',
    cash_deposit_enabled BOOLEAN DEFAULT FALSE COMMENT 'Is deposit service enabled',
    balance_inquiry_enabled BOOLEAN DEFAULT TRUE COMMENT 'Is balance inquiry enabled',
    mini_statement_enabled BOOLEAN DEFAULT TRUE COMMENT 'Is mini statement enabled',
    pin_change_enabled BOOLEAN DEFAULT TRUE COMMENT 'Is PIN change enabled',
    last_maintenance_at DATETIME COMMENT 'Last maintenance timestamp',
    next_maintenance_at DATETIME COMMENT 'Next scheduled maintenance timestamp',
    -- NOTE: Cash refill timestamp managed by ATM Server, not tracked in Gateway
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Record creation timestamp',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Record update timestamp',
    
    -- Foreign Keys
    FOREIGN KEY (address_id) REFERENCES address(address_id) ON DELETE RESTRICT,
    
    -- Indexes for performance
    INDEX idx_address_id (address_id),
    INDEX idx_atm_status (atm_status),
    INDEX idx_atm_type (atm_type),
    INDEX idx_ifsc_code (ifsc_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='ATM machines metadata';

-- ============================================================================
-- ATM BINDING TABLE - Distributed Terminal Lock
-- ============================================================================
-- Enforces 1:1 relationship between Physical Terminal (machine_id) and 
-- Logical ATM Entity (atm_id). Uses database-level constraints for 
-- race-condition-free binding.

CREATE TABLE IF NOT EXISTS atm_binding (
    atm_id            VARCHAR(50) PRIMARY KEY COMMENT 'PK: One ATM can only have one binding',
    machine_id        VARCHAR(50) UNIQUE NOT NULL COMMENT 'UNIQUE: One machine can only bind to one ATM',
    binding_status    ENUM('BOUND', 'UNBOUND') NOT NULL DEFAULT 'BOUND' COMMENT 'Current binding status',
    bound_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'When binding was created',
    last_heartbeat_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT 'Last heartbeat from terminal',
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Record creation timestamp',
    updated_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Record update timestamp',
    
    -- Foreign Key to ensure ATM exists
    CONSTRAINT fk_atm_binding_atm FOREIGN KEY (atm_id) 
        REFERENCES atm(atm_id) ON DELETE CASCADE,
    
    -- Indexes for queries
    INDEX idx_atm_binding_machine_id (machine_id),
    INDEX idx_atm_binding_status (binding_status),
    INDEX idx_atm_binding_heartbeat (last_heartbeat_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 
  COMMENT='Distributed lock table for ATM terminal binding - enforces 1:1 terminal-to-ATM relationship';

-- Transaction Table
CREATE TABLE IF NOT EXISTS transaction (
    transaction_id VARCHAR(50) PRIMARY KEY,
    sender_account_id VARCHAR(50),
    receiver_account_id VARCHAR(50),
    transaction_type ENUM('DEBIT', 'CREDIT', 'TRANSFER', 'WITHDRAWAL', 'DEPOSIT', 'PAYMENT', 'REFUND') NOT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    currency VARCHAR(3) DEFAULT 'INR',
    channel_type ENUM('ATM', 'UPI', 'NEFT', 'RTGS', 'IMPS', 'CARD_NETWORK') NOT NULL,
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

