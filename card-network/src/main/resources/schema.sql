-- Card Network Database Schema
DROP TABLE IF EXISTS cards;
DROP TABLE IF EXISTS transactions; 
DROP TABLE IF EXISTS issuer_banks;

-- Cards Table
CREATE TABLE
    IF NOT EXISTS cards (
        card_id VARCHAR(36) PRIMARY KEY COMMENT 'UUID primary key',
        card_number VARCHAR(16) NOT NULL UNIQUE,
        card_type VARCHAR(20) NOT NULL,
        expiry_at DATE NOT NULL COMMENT 'Card expiry date',
        cvv_hash VARCHAR(64) NOT NULL COMMENT 'SHA-256 hash of CVV',
        issuer_bank_id VARCHAR(50) NOT NULL,
        issuer_bank_name VARCHAR(100) NOT NULL,
        account_number VARCHAR(20) NOT NULL,
        cardholder_name VARCHAR(100) NOT NULL,
        status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
        is_active BOOLEAN NOT NULL DEFAULT TRUE,
        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
        INDEX idx_card_number (card_number),
        INDEX idx_issuer_bank_id (issuer_bank_id),
        INDEX idx_status (status)
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Transactions Table
CREATE TABLE
    IF NOT EXISTS transactions (
        transaction_id VARCHAR(36) PRIMARY KEY COMMENT 'UUID primary key',
        request_id VARCHAR(50) NOT NULL,
        external_transaction_id VARCHAR(50) COMMENT 'External/reference transaction ID',
        card_number VARCHAR(16) NOT NULL,
        transaction_type VARCHAR(30) NOT NULL,
        amount DECIMAL(15, 2) NOT NULL,
        currency VARCHAR(3) NOT NULL DEFAULT 'USD',
        atm_id VARCHAR(50),
        issuer_bank_id VARCHAR(50),
        recipient_bank_id VARCHAR(50),
        recipient_account_number VARCHAR(20),
        status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
        response_code VARCHAR(50),
        response_message VARCHAR(255),
        remarks TEXT,
        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
        INDEX idx_request_id (request_id),
        INDEX idx_card_number (card_number),
        INDEX idx_status (status),
        INDEX idx_created_at (created_at)
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Issuer Banks Table
CREATE TABLE
    IF NOT EXISTS issuer_banks (
        bank_id VARCHAR(50) PRIMARY KEY COMMENT 'Business identifier as primary key',
        bank_name VARCHAR(100) NOT NULL,
        bank_code VARCHAR(4) NOT NULL UNIQUE COMMENT 'IFSC bank code (first 4 letters)',
        grpc_endpoint VARCHAR(255) NOT NULL,
        rest_endpoint VARCHAR(255),
        is_active BOOLEAN NOT NULL DEFAULT TRUE,
        country VARCHAR(50) NOT NULL DEFAULT 'IND',
        supported_card_types VARCHAR(100) NOT NULL,
        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
        INDEX idx_bank_code (bank_code),
        INDEX idx_is_active (is_active)
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;