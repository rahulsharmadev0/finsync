-- data-hdfc.sql

-- Insert sample customers (HDFC specific)
INSERT INTO customer (customer_id, customer_number, first_name, last_name, email, phone, customer_status, kyc_status, date_of_birth, gender, address, city, state, postal_code, country, kyc_approved_date, kyc_document_type, kyc_document_number)
VALUES 
('CUST-HDFC-001', 'HDFC2001', 'Amit', 'Kumar', 'amit.hdfc@example.com', '9900000001', 'ACTIVE', 'APPROVED', '1988-03-10', 'MALE', '789 HDFC Park', 'Kolkata', 'West Bengal', '700016', 'India', NOW(), 'PAN', 'PAN-HDFC-001'),
('CUST-HDFC-002', 'HDFC2002', 'Sneha', 'Reddy', 'sneha.hdfc@example.com', '9900000002', 'ACTIVE', 'APPROVED', '1995-11-25', 'FEMALE', '321 HDFC Hills', 'Hyderabad', 'Telangana', '500033', 'India', NOW(), 'AADHAAR', 'AADHAAR-HDFC-002');

-- Insert sample accounts (HDFC specific - IFSC starts with HDFC)
INSERT INTO account (account_id, account_number, customer_id, ifsc_code, account_type, account_status, balance, hold_amount, currency, opened_at)
VALUES 
('ACCT-HDFC-001', '2001000000001', 'CUST-HDFC-001', 'HDFC0000001', 'SAVINGS', 'ACTIVE', 120000.00, 0.00, 'INR', NOW()),
('ACCT-HDFC-002', '2001000000002', 'CUST-HDFC-002', 'HDFC0000002', 'CURRENT', 'ACTIVE', 250000.00, 10000.00, 'INR', NOW());

-- Insert sample cards
INSERT INTO cards (card_id, account_id, card_number, card_type, card_status, credit_limit, available_credit, hsm_pin, key_version, master_key_id, cvv_hash, network, issued_at, expiry_at, is_kyc_verified, is_international_allowed, two_factor_enabled)
VALUES 
('CARD-HDFC-001', 'ACCT-HDFC-001', '4000200020000001', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'xHdAnXAy1ZS+4Lfsi4daXZ4EHJ2JnrkrifujQtUlqo0=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-03-01', '2029-03-01', TRUE, FALSE, TRUE),
('CARD-HDFC-002', 'ACCT-HDFC-002', '3700200020000002', 'CREDIT', 'ACTIVE', 500000.00, 450000.00, 'efVlvXnG3IXbcaM4joUT9CLcDo7xaYRU4dAEUPR9Ttg=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'AMEX', '2024-04-15', '2029-04-15', TRUE, TRUE, TRUE);

-- Insert sample ATMs
INSERT INTO atm (atm_id, address, latitude, longitude, ifsc_code, atm_type, atm_status, total_cash_capacity, current_cash_balance, cash_withdrawal_enabled, cash_deposit_enabled, balance_inquiry_enabled, mini_statement_enabled, pin_change_enabled, last_cash_refilled_at)
VALUES 
('ATM-HDFC-001', 'HDFC Plaza, Kolkata', 22.5726000, 88.3639000, 'HDFC0000001', 'ONSITE', 'ONLINE', 3000000.00, 2500000.00, TRUE, TRUE, TRUE, TRUE, TRUE, NOW());
