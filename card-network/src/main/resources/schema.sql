-- Card Network Database Schema
DROP TABLE IF EXISTS cards;

DROP TABLE IF EXISTS transactions;

DROP TABLE IF EXISTS issuer_banks;

-- Cards Table
CREATE TABLE
    IF NOT EXISTS cards (
        id BIGINT AUTO_INCREMENT PRIMARY KEY,
        card_number VARCHAR(16) NOT NULL UNIQUE,
        card_type VARCHAR(20) NOT NULL,
        expiry_date VARCHAR(5) NOT NULL,
        cvv VARCHAR(4) NOT NULL,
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
        id BIGINT AUTO_INCREMENT PRIMARY KEY,
        transaction_id VARCHAR(50) NOT NULL UNIQUE,
        request_id VARCHAR(50) NOT NULL,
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
        INDEX idx_transaction_id (transaction_id),
        INDEX idx_request_id (request_id),
        INDEX idx_card_number (card_number),
        INDEX idx_status (status),
        INDEX idx_created_at (created_at)
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Issuer Banks Table
CREATE TABLE
    IF NOT EXISTS issuer_banks (
        id BIGINT AUTO_INCREMENT PRIMARY KEY,
        bank_id VARCHAR(50) NOT NULL UNIQUE,
        bank_name VARCHAR(100) NOT NULL,
        bank_code VARCHAR(4) NOT NULL UNIQUE COMMENT 'IFSC bank code (first 4 letters)',
        grpc_endpoint VARCHAR(255) NOT NULL,
        rest_endpoint VARCHAR(255),
        is_active BOOLEAN NOT NULL DEFAULT TRUE,
        country VARCHAR(50) NOT NULL DEFAULT 'IND',
        supported_card_types VARCHAR(100) NOT NULL,
        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
        INDEX idx_bank_id (bank_id),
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
        card_number,
        card_type,
        expiry_date,
        cvv,
        issuer_bank_id,
        issuer_bank_name,
        account_number,
        cardholder_name,
        status,
        is_active
    )
VALUES
    (
        '4532123456789012',
        'VISA',
        '12/25',
        '123',
        'BANK001',
        'FinSync Bank',
        '1234567890',
        'John Doe',
        'ACTIVE',
        TRUE
    ),
    (
        '5412345678901234',
        'MASTERCARD',
        '06/26',
        '456',
        'BANK002',
        'Global Bank',
        '2345678901',
        'Jane Smith',
        'ACTIVE',
        TRUE
    ),
    (
        '6012345678901234',
        'RUPAY',
        '03/27',
        '789',
        'BANK003',
        'National Bank',
        '3456789012',
        'Bob Johnson',
        'ACTIVE',
        TRUE
    ),
    (
        '4532987654321098',
        'VISA',
        '09/24',
        '321',
        'BANK001',
        'FinSync Bank',
        '4567890123',
        'Alice Williams',
        'ACTIVE',
        TRUE
    ),
    (
        '5412987654321098',
        'MASTERCARD',
        '11/25',
        '654',
        'BANK002',
        'Global Bank',
        '5678901234',
        'Charlie Brown',
        'BLOCKED',
        FALSE
    );