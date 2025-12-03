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
        expiry_date VARCHAR(5) NOT NULL,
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


-- Sample Data for Testing
-- Insert sample issuer banks (Using IFSC-compliant 4-letter bank codes)
INSERT INTO
    issuer_banks (
        bank_id,
        bank_name,
        bank_code,
        grpc_endpoint,
        rest_endpoint,
        is_active,
        country,
        supported_card_types
    )
VALUES
    (
        'BANK001',
        'FinSync Bank',
        'FINS',
        'localhost:9091',
        'http://localhost:8080',
        TRUE,
        'IND',
        'VISA,MASTERCARD,RUPAY'
    ),
    (
        'BANK002',
        'State Bank of India',
        'SBIN',
        'localhost:9093',
        'http://localhost:8083',
        TRUE,
        'IND',
        'VISA,MASTERCARD,RUPAY'
    ),
    (
        'BANK003',
        'HDFC Bank',
        'HDFC',
        'localhost:9094',
        'http://localhost:8084',
        TRUE,
        'IND',
        'VISA,MASTERCARD,RUPAY'
    ),
    (
        'BANK004',
        'ICICI Bank',
        'ICIC',
        'localhost:9095',
        'http://localhost:8085',
        TRUE,
        'IND',
        'VISA,MASTERCARD,RUPAY'
    );

-- Insert sample cards
INSERT INTO
    cards (
        card_id,
        card_number,
        card_type,
        expiry_date,
        cvv_hash,
        issuer_bank_id,
        issuer_bank_name,
        account_number,
        cardholder_name,
        status,
        is_active
    )
VALUES
    (
        '550e8400-e29b-41d4-a716-446655440001',
        '4532123456789012',
        'VISA',
        '12/25',
        'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3',
        'BANK001',
        'FinSync Bank',
        '1234567890',
        'John Doe',
        'ACTIVE',
        TRUE
    ),
    (
        '550e8400-e29b-41d4-a716-446655440002',
        '5412345678901234',
        'MASTERCARD',
        '06/26',
        'b3a8e0e1f9ab1bfe3a36f231f676f78bb30a519d2b21e6c530c0eee8ebb4a5d0',
        'BANK002',
        'Global Bank',
        '2345678901',
        'Jane Smith',
        'ACTIVE',
        TRUE
    ),
    (
        '550e8400-e29b-41d4-a716-446655440003',
        '6012345678901234',
        'RUPAY',
        '03/27',
        'f2ca1bb6c7e907d06dafe4687e579fce76b37e4e93b7605022da52e6ccc26fd2',
        'BANK003',
        'National Bank',
        '3456789012',
        'Bob Johnson',
        'ACTIVE',
        TRUE
    ),
    (
        '550e8400-e29b-41d4-a716-446655440004',
        '4532987654321098',
        'VISA',
        '09/24',
        '8d23cf6c86e834a7aa6eded54c26ce2bb2e74903538c61bdd5d2197997ab2f72',
        'BANK001',
        'FinSync Bank',
        '4567890123',
        'Alice Williams',
        'ACTIVE',
        TRUE
    ),
    (
        '550e8400-e29b-41d4-a716-446655440005',
        '5412987654321098',
        'MASTERCARD',
        '11/25',
        'ebe2d7de33c2b1ad6c8a15fc4c7d8b53a06c0b8c7e23d88c2d4b8c4c6c4c6c4c',
        'BANK002',
        'Global Bank',
        '5678901234',
        'Charlie Brown',
        'BLOCKED',
        FALSE
    );