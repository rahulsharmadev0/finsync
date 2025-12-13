-- data-sbi.sql
-- ============================================================================
-- SBI BANK DATA (Port 8082/9092)
-- ============================================================================

-- 1. Users (Login credentials)
INSERT INTO users (id, username, email, password_hash, role, first_name, last_name, enabled)
VALUES 
('USER-SBI-001', 'rahul_sbi', 'rahul.sbi@example.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Rahul', 'Sharma', TRUE),
('USER-SBI-002', 'priya_sbi', 'priya.sbi@example.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Priya', 'Verma', TRUE);

-- 2. Customers
INSERT INTO customer (customer_id, customer_number, first_name, last_name, email, phone, customer_status, kyc_status, date_of_birth, gender, address, city, state, postal_code, country, kyc_approved_date, kyc_document_type, kyc_document_number)
VALUES 
('CUST-SBI-001', 'SBI1001', 'Rahul', 'Sharma', 'rahul.sbi@example.com', '9800000001', 'ACTIVE', 'APPROVED', '1990-05-15', 'MALE', '123 SBI Lane', 'Bangalore', 'Karnataka', '560001', 'India', NOW(), 'AADHAAR', 'AADHAAR-SBI-001'),
('CUST-SBI-002', 'SBI1002', 'Priya', 'Verma', 'priya.sbi@example.com', '9800000002', 'ACTIVE', 'APPROVED', '1992-08-20', 'FEMALE', '456 Linking Road', 'Mumbai', 'Maharashtra', '400050', 'India', NOW(), 'AADHAAR', 'AADHAAR-SBI-002');

-- 3. Accounts (IFSC: SBIN0000001)
INSERT INTO account (account_id, account_number, customer_id, ifsc_code, account_type, account_status, balance, hold_amount, currency, opened_at)
VALUES 
('ACCT-SBI-001', '1001000000001', 'CUST-SBI-001', 'SBIN0000001', 'SAVINGS', 'ACTIVE', 50000.00, 0.00, 'INR', NOW()),
('ACCT-SBI-002', '1001000000002', 'CUST-SBI-002', 'SBIN0000001', 'SAVINGS', 'ACTIVE', 75000.00, 0.00, 'INR', NOW());

-- 4. Cards (Issued by SBI)
-- Note: hsm_pin and cvv_hash are standard test values
INSERT INTO cards (card_id, account_id, card_number, card_type, card_status, credit_limit, available_credit, hsm_pin, key_version, master_key_id, cvv_hash, network, issued_at, expiry_at, is_kyc_verified, is_international_allowed, two_factor_enabled)
VALUES 
('CARD-SBI-001', 'ACCT-SBI-001', '4000123456789001', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'xHdAnXAy1ZS+4Lfsi4daXZ4EHJ2JnrkrifujQtUlqo0=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-01-01', '2029-01-01', TRUE, FALSE, TRUE),
('CARD-SBI-002', 'ACCT-SBI-002', '5000123456789002', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'efVlvXnG3IXbcaM4joUT9CLcDo7xaYRU4dAEUPR9Ttg=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'MASTERCARD', '2024-01-15', '2029-01-15', TRUE, TRUE, TRUE);

-- 5. ATMs (SBI Owned)
INSERT INTO atm (atm_id, address, latitude, longitude, ifsc_code, atm_type, atm_status, total_cash_capacity, current_cash_balance, cash_withdrawal_enabled, cash_deposit_enabled, balance_inquiry_enabled, mini_statement_enabled, pin_change_enabled, last_cash_refilled_at)
VALUES 
('ATM-SBI-001', 'SBI Main Branch, Bangalore', 12.9716000, 77.5946000, 'SBIN0000001', 'ONSITE', 'ONLINE', 2000000.00, 1500000.00, TRUE, TRUE, TRUE, TRUE, TRUE, NOW());

-- 6. Initial "On-Us" Transaction History (SBI Card used at SBI ATM/System)
INSERT INTO transaction (transaction_id, sender_account_id, receiver_account_id, transaction_type, amount, currency, channel_type, channel_id, transaction_status, sender_balance_before, sender_balance_after, remarks, created_at)
VALUES 
('TXN-SBI-001', 'ACCT-SBI-001', NULL, 'WITHDRAWAL', 2000.00, 'INR', 'ATM', 'ATM-SBI-001', 'APPROVED', 52000.00, 50000.00, 'Cash Withdrawal', DATE_SUB(NOW(), INTERVAL 1 DAY));
