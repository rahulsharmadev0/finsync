-- data-hdfc.sql
-- ============================================================================
-- HDFC BANK - SAMPLE DATA FOR TESTING (Port 8081/9091)
-- ============================================================================

-- ============================================================================
-- ADDRESSES (Address normalization - insert before all entities)
-- ============================================================================
INSERT INTO address (address_id, address_line1, address_line2, city, state, postal_code, country, latitude, longitude, is_verified)
VALUES
-- Branch addresses
('ADDR-HDFC-BR-001', 'Ground Floor, Turner Road', 'Near Bandra Station', 'Mumbai', 'Maharashtra', '400050', 'India', 19.0596, 72.8295, TRUE),
('ADDR-HDFC-BR-002', '1st Floor, DN Nagar', 'Andheri West', 'Mumbai', 'Maharashtra', '400053', 'India', 19.1368, 72.8340, TRUE),
('ADDR-HDFC-BR-003', 'Block A, Connaught Place', 'Inner Circle', 'New Delhi', 'Delhi', '110001', 'India', 28.6315, 77.2167, TRUE),
('ADDR-HDFC-BR-004', '5th Block, Koramangala', 'Near Sony World Signal', 'Bangalore', 'Karnataka', '560095', 'India', 12.9352, 77.6245, TRUE),
('ADDR-HDFC-BR-005', 'EPIP Zone, Whitefield', 'Phase 1', 'Bangalore', 'Karnataka', '560066', 'India', 12.9698, 77.7499, TRUE),
('ADDR-HDFC-BR-006', 'Old Panvel Road', 'Near Railway Station', 'Navi Mumbai', 'Maharashtra', '410206', 'India', 19.0144, 73.1196, TRUE),
-- Customer addresses
('ADDR-HDFC-CU-001', '789 Park Street', NULL, 'Kolkata', 'West Bengal', '700016', 'India', NULL, NULL, TRUE),
('ADDR-HDFC-CU-002', '321 Jubilee Hills', NULL, 'Hyderabad', 'Telangana', '500033', 'India', NULL, NULL, TRUE),
('ADDR-HDFC-CU-003', '654 Connaught Place', NULL, 'New Delhi', 'Delhi', '110001', 'India', NULL, NULL, TRUE),
('ADDR-HDFC-CU-004', '234 Sardar Patel Road', NULL, 'Ahmedabad', 'Gujarat', '380001', 'India', NULL, NULL, TRUE),
('ADDR-HDFC-CU-005', '567 Marine Drive', NULL, 'Mumbai', 'Maharashtra', '400020', 'India', NULL, NULL, TRUE),
-- ATM addresses (offsite ATMs)
('ADDR-HDFC-ATM-001', 'Linking Road', 'Andheri West', 'Mumbai', 'Maharashtra', '400102', 'India', 19.1450, 72.8290, TRUE),
('ADDR-HDFC-ATM-002', 'Juhu Beach Road', NULL, 'Mumbai', 'Maharashtra', '400049', 'India', 19.0990, 72.8264, TRUE);

-- ============================================================================
-- BRANCHES (Branch master data)
-- ============================================================================
INSERT INTO branch (branch_id, ifsc_code, branch_name, branch_type, address_id, manager_name, contact_phone, contact_email, services_offered, working_hours, established_date, is_active)
VALUES
('BRANCH-HDFC-MUM-001', 'HDFC0000001', 'HDFC Bank Bandra West Main Branch', 'MAIN', 'ADDR-HDFC-BR-001', 'Rajesh Sharma', '+91-2226420001', 'bandra.west@hdfcbank.com', 'SAVINGS,CURRENT,LOANS,LOCKERS,FOREX,NRI', 'Mon-Fri: 10:00-16:00, Sat: 10:00-13:00', '1995-03-15', TRUE),
('BRANCH-HDFC-MUM-002', 'HDFC0000002', 'HDFC Bank Andheri Branch', 'URBAN', 'ADDR-HDFC-BR-002', 'Priya Mehta', '+91-2226420002', 'andheri@hdfcbank.com', 'SAVINGS,CURRENT,LOANS,LOCKERS', 'Mon-Fri: 10:00-16:00, Sat: 10:00-13:00', '2000-08-20', TRUE),
('BRANCH-HDFC-DEL-001', 'HDFC0000003', 'HDFC Bank Connaught Place Branch', 'MAIN', 'ADDR-HDFC-BR-003', 'Vikram Singh', '+91-1141420001', 'cp.delhi@hdfcbank.com', 'SAVINGS,CURRENT,LOANS,LOCKERS,FOREX,NRI', 'Mon-Fri: 10:00-16:00, Sat: 10:00-13:00', '1997-06-10', TRUE),
('BRANCH-HDFC-BLR-001', 'HDFC0000004', 'HDFC Bank Koramangala Branch', 'URBAN', 'ADDR-HDFC-BR-004', 'Anita Rao', '+91-8041420001', 'koramangala@hdfcbank.com', 'SAVINGS,CURRENT,LOANS,LOCKERS', 'Mon-Fri: 10:00-16:00, Sat: 10:00-13:00', '2005-11-25', TRUE),
('BRANCH-HDFC-BLR-002', 'HDFC0000005', 'HDFC Bank Whitefield Branch', 'URBAN', 'ADDR-HDFC-BR-005', 'Suresh Kumar', '+91-8041420002', 'whitefield@hdfcbank.com', 'SAVINGS,CURRENT,LOANS', 'Mon-Fri: 10:00-16:00, Sat: 10:00-13:00', '2010-03-18', TRUE),
('BRANCH-HDFC-MUM-003', 'HDFC0000006', 'HDFC Bank Panvel Extension', 'EXTENSION', 'ADDR-HDFC-BR-006', 'Amit Desai', '+91-2226420003', 'panvel@hdfcbank.com', 'SAVINGS,CURRENT', 'Mon-Fri: 10:00-14:00, Sat: 10:00-12:00', '2015-07-12', TRUE);


-- ============================================================================
-- USERS (Login credentials)
-- ============================================================================
INSERT INTO users (id, username, email, password_hash, role, first_name, last_name, enabled)
VALUES 
('USER-HDFC-001', 'amit_hdfc', 'rahulsharmadev.talk@gmail.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Amit', 'Kumar', TRUE),
('USER-HDFC-002', 'sneha_hdfc', 'sneha.hdfc@example.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Sneha', 'Reddy', TRUE),
('USER-HDFC-003', 'vikram_hdfc', 'vikram.hdfc@example.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Vikram', 'Malhotra', TRUE),
('USER-HDFC-004', 'neha_hdfc', 'neha.hdfc@example.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Neha', 'Desai', TRUE),
('USER-HDFC-005', 'raj_hdfc', 'raj.hdfc@example.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Raj', 'Kapoor', TRUE);

-- ============================================================================
-- CUSTOMERS (5 customers with address_id FK)
-- ============================================================================
INSERT INTO customer (customer_id, customer_number, first_name, last_name, email, phone, customer_status, date_of_birth, gender, address_id)
VALUES 
('CUST-HDFC-001', 'HDFC2001', 'Amit', 'Kumar', 'rahulsharmadev.talk@gmail.com', '9876543201', 'ACTIVE', '1988-03-10', 'MALE', 'ADDR-HDFC-CU-001'),
('CUST-HDFC-002', 'HDFC2002', 'Sneha', 'Reddy', 'sneha.hdfc@example.com', '9876543202', 'ACTIVE', '1995-11-25', 'FEMALE', 'ADDR-HDFC-CU-002'),
('CUST-HDFC-003', 'HDFC2003', 'Vikram', 'Malhotra', 'vikram.hdfc@example.com', '9876543203', 'ACTIVE', '1987-07-30', 'MALE', 'ADDR-HDFC-CU-003'),
('CUST-HDFC-004', 'HDFC2004', 'Neha', 'Desai', 'neha.hdfc@example.com', '9876543204', 'ACTIVE', '1993-04-18', 'FEMALE', 'ADDR-HDFC-CU-004'),
('CUST-HDFC-005', 'HDFC2005', 'Raj', 'Kapoor', 'raj.hdfc@example.com', '9876543205', 'ACTIVE', '1991-12-05', 'MALE', 'ADDR-HDFC-CU-005');

-- ============================================================================
-- IDENTITY VERIFICATION (KYC records for customers)
-- ============================================================================
INSERT INTO identity_verification (verification_id, entity_type, entity_id, verification_type, document_type, document_number, status, verified_by, verified_at)
VALUES
('VER-HDFC-KYC-001', 'CUSTOMER', 'CUST-HDFC-001', 'KYC', 'PAN', 'ABCDE1234F', 'VERIFIED', 'Income Tax Department', NOW()),
('VER-HDFC-KYC-002', 'CUSTOMER', 'CUST-HDFC-002', 'KYC', 'AADHAAR', '234567890123', 'VERIFIED', 'UIDAI', NOW()),
('VER-HDFC-KYC-003', 'CUSTOMER', 'CUST-HDFC-003', 'KYC', 'AADHAAR', '345678901234', 'VERIFIED', 'UIDAI', NOW()),
('VER-HDFC-KYC-004', 'CUSTOMER', 'CUST-HDFC-004', 'KYC', 'PAN', 'FGHIJ5678K', 'VERIFIED', 'Income Tax Department', NOW()),
('VER-HDFC-KYC-005', 'CUSTOMER', 'CUST-HDFC-005', 'KYC', 'AADHAAR', '456789012345', 'VERIFIED', 'UIDAI', NOW());

-- ============================================================================
-- ACCOUNTS (8 accounts - linked to branches)
-- ============================================================================
INSERT INTO account (account_id, account_number, customer_id, ifsc_code, account_type, account_status, balance, hold_amount, currency, opened_at)
VALUES 
-- Customer 1 accounts (Mumbai - Bandra Main Branch)
('ACCT-HDFC-001', '2001000000001', 'CUST-HDFC-001', 'HDFC0000001', 'SAVINGS', 'ACTIVE', 120000.00, 0.00, 'INR', NOW()),
('ACCT-HDFC-002', '2001000000002', 'CUST-HDFC-001', 'HDFC0000001', 'CURRENT', 'ACTIVE', 250000.00, 10000.00, 'INR', NOW()),
-- Customer 2 accounts (Mumbai - Andheri Branch)
('ACCT-HDFC-003', '2001000000003', 'CUST-HDFC-002', 'HDFC0000002', 'SAVINGS', 'ACTIVE', 85000.00, 0.00, 'INR', NOW()),
('ACCT-HDFC-004', '2001000000004', 'CUST-HDFC-002', 'HDFC0000002', 'CURRENT', 'ACTIVE', 180000.00, 5000.00, 'INR', NOW()),
-- Customer 3 accounts (New Delhi - Connaught Place Branch)
('ACCT-HDFC-005', '2001000000005', 'CUST-HDFC-003', 'HDFC0000003', 'SAVINGS', 'ACTIVE', 95000.00, 0.00, 'INR', NOW()),
-- Customer 4 accounts (Bangalore - Koramangala Branch)
('ACCT-HDFC-006', '2001000000006', 'CUST-HDFC-004', 'HDFC0000004', 'SAVINGS', 'ACTIVE', 150000.00, 0.00, 'INR', NOW()),
('ACCT-HDFC-007', '2001000000007', 'CUST-HDFC-004', 'HDFC0000004', 'CURRENT', 'ACTIVE', 320000.00, 15000.00, 'INR', NOW()),
-- Customer 5 accounts (Bangalore - Whitefield Branch)
('ACCT-HDFC-008', '2001000000008', 'CUST-HDFC-005', 'HDFC0000005', 'SAVINGS', 'ACTIVE', 68000.00, 0.00, 'INR', NOW());

-- ============================================================================
-- CARDS (hsm_pin 1234, CVV 123)
-- ============================================================================
-- hsm_pin 1234: efVlvXnG3IXbcaM4joUT9CLcDo7xaYRU4dAEUPR9Ttg=
-- CVV 123: a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3
INSERT INTO cards (card_id, account_id, card_number, card_type, card_status, credit_limit, available_credit, hsm_pin, key_version, master_key_id, cvv_hash, network, issued_at, expiry_at, is_kyc_verified, is_international_allowed, two_factor_enabled)
VALUES 
-- Debit cards
('CARD-HDFC-001', 'ACCT-HDFC-001', '4111200020000001', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'aRW0LduAMgWnmpIRaryT2oHmicv0TYL1udKRwdsMI5o=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-01-01', '2029-01-01', TRUE, FALSE, TRUE),
('CARD-HDFC-002', 'ACCT-HDFC-002', '5234200020000002', 'DEBIT', 'ACTIVE', 0.00, 0.00, '2+pPOpvLANqyZBfZ46T74EppLHe+q/Psw8CSi67DarE=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'MASTERCARD', '2024-01-15', '2029-01-15', TRUE, TRUE, TRUE),
('CARD-HDFC-003', 'ACCT-HDFC-003', '4111200020000003', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'kHl7XqyAe0sEgXACTRgU+wNWmf8LaBXtnMDbYhaynFQ=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-02-01', '2029-02-01', TRUE, FALSE, TRUE),
('CARD-HDFC-004', 'ACCT-HDFC-005', '5234200020000004', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'HbnhJ55q6WhZTBUjZeXJwRlbgqFApBRQx1Yl2DdTNlk=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'MASTERCARD', '2024-02-15', '2029-02-15', TRUE, TRUE, TRUE),
-- Credit cards
('CARD-HDFC-005', 'ACCT-HDFC-002', '3700200020000005', 'CREDIT', 'ACTIVE', 500000.00, 450000.00, 'pE/Fw1J9+vgvVRQaMsKfrisUWhAlMU25ksikNPaHMdo=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'AMEX', '2024-01-01', '2029-01-01', TRUE, TRUE, TRUE),
('CARD-HDFC-006', 'ACCT-HDFC-004', '3700200020000006', 'CREDIT', 'ACTIVE', 300000.00, 280000.00, 'myvuxY3skFfcasvoQJm0kgrhts1k8JCUQa5FWiueCfM=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'AMEX', '2024-02-01', '2029-02-01', TRUE, TRUE, TRUE),
('CARD-HDFC-007', 'ACCT-HDFC-007', '4111200020000007', 'CREDIT', 'ACTIVE', 400000.00, 390000.00, 'xXGp5K3YG05DX0YwPknojVDfCvRoH0ISaVMWRdOP220=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-03-01', '2029-03-01', TRUE, TRUE, TRUE);

-- ============================================================================
-- ATMs (6 ATMs with address_id FK - onsite ATMs use branch addresses)
-- ============================================================================
INSERT INTO atm (atm_id, address_id, ifsc_code, atm_type, atm_status, cash_withdrawal_enabled, cash_deposit_enabled, balance_inquiry_enabled, mini_statement_enabled, pin_change_enabled, last_maintenance_at, next_maintenance_at)
VALUES 
-- Onsite ATMs (use branch addresses)
('ATM2001001', 'ADDR-HDFC-BR-001', 'HDFC0000001', 'ONSITE', 'ONLINE', TRUE, TRUE, TRUE, TRUE, TRUE, NULL, NULL),
('ATM2001002', 'ADDR-HDFC-BR-002', 'HDFC0000002', 'ONSITE', 'ONLINE', TRUE, TRUE, TRUE, TRUE, TRUE, NULL, NULL),
('ATM2003001', 'ADDR-HDFC-BR-003', 'HDFC0000003', 'ONSITE', 'ONLINE', TRUE, TRUE, TRUE, TRUE, TRUE, NULL, NULL),
('ATM2003002', 'ADDR-HDFC-BR-004', 'HDFC0000004', 'ONSITE', 'ONLINE', TRUE, TRUE, TRUE, TRUE, TRUE, NULL, NULL),
-- Offsite ATMs (use dedicated addresses with GPS)
('ATM2002001', 'ADDR-HDFC-ATM-001', 'HDFC0000002', 'OFFSITE', 'ONLINE', TRUE, FALSE, TRUE, TRUE, TRUE, NULL, NULL),
('ATM2002002', 'ADDR-HDFC-ATM-002', NULL, 'OFFSITE', 'ONLINE', TRUE, FALSE, TRUE, TRUE, TRUE, NULL, NULL);

-- ============================================================================
-- ATM BINDINGS (Distributed 1:1 Terminal-to-ATM binding)
-- ============================================================================
-- NOTE: This table is intentionally left empty for fresh testing.
-- Bindings are created dynamically when a terminal selects an ATM.
-- The machine_id comes from browser LocalStorage (bsync_machine_id).
--
-- DO NOT pre-create bindings here! The binding must be created dynamically
-- when the frontend binds to an ATM, otherwise the machine_id won't match
-- and capability sync will fail with "Not authorized - no active binding".
--
-- Example (for documentation purposes only - DO NOT UNCOMMENT):
-- INSERT INTO atm_binding (atm_id, machine_id, binding_status, bound_at, last_heartbeat_at)
-- VALUES ('ATM2001001', 'demo-terminal-hdfc-001', 'BOUND', NOW(), NOW());

-- ============================================================================
-- TRANSACTIONS (30 transactions for testing)
-- ============================================================================
INSERT INTO transaction (transaction_id, sender_account_id, receiver_account_id, transaction_type, amount, currency, channel_type, channel_id, transaction_status, sender_balance_before, sender_balance_after, receiver_balance_before, receiver_balance_after, remarks, created_at)
VALUES 
-- Withdrawals
('TXN-HDFC-001', 'ACCT-HDFC-001', NULL, 'WITHDRAWAL', 5000.00, 'INR', 'ATM', 'ATM2001001', 'APPROVED', 125000.00, 120000.00, NULL, NULL, 'ATM Withdrawal at ATM2001001', DATE_SUB(NOW(), INTERVAL 5 DAY)),
('TXN-HDFC-002', 'ACCT-HDFC-003', NULL, 'WITHDRAWAL', 3000.00, 'INR', 'ATM', 'ATM2002001', 'APPROVED', 88000.00, 85000.00, NULL, NULL, 'ATM Withdrawal at ATM2002001', DATE_SUB(NOW(), INTERVAL 4 DAY)),
('TXN-HDFC-003', 'ACCT-HDFC-005', NULL, 'WITHDRAWAL', 2000.00, 'INR', 'ATM', 'ATM2003001', 'APPROVED', 97000.00, 95000.00, NULL, NULL, 'ATM Withdrawal at ATM2003001', DATE_SUB(NOW(), INTERVAL 3 DAY)),
-- Deposits
('TXN-HDFC-004', NULL, 'ACCT-HDFC-001', 'DEPOSIT', 25000.00, 'INR', 'ATM', 'ATM2001001', 'APPROVED', NULL, NULL, 120000.00, 145000.00, 'ATM Deposit at ATM2001001', DATE_SUB(NOW(), INTERVAL 3 DAY)),
('TXN-HDFC-005', NULL, 'ACCT-HDFC-006', 'DEPOSIT', 30000.00, 'INR', 'ATM', 'ATM2001001', 'APPROVED', NULL, NULL, 150000.00, 180000.00, 'ATM Deposit at ATM2001001', DATE_SUB(NOW(), INTERVAL 2 DAY)),
-- Transfers
('TXN-HDFC-006', 'ACCT-HDFC-002', 'ACCT-HDFC-003', 'TRANSFER', 10000.00, 'INR', 'ATM', 'ATM2001001', 'APPROVED', 250000.00, 240000.00, 85000.00, 95000.00, 'ATM Transfer', DATE_SUB(NOW(), INTERVAL 5 DAY)),
('TXN-HDFC-007', 'ACCT-HDFC-004', 'ACCT-HDFC-005', 'TRANSFER', 15000.00, 'INR', 'ATM', 'ATM2002001', 'APPROVED', 180000.00, 165000.00, 95000.00, 110000.00, 'ATM Transfer', DATE_SUB(NOW(), INTERVAL 4 DAY)),
-- UPI Transactions
('TXN-HDFC-008', 'ACCT-HDFC-003', 'ACCT-HDFC-001', 'TRANSFER', 5000.00, 'INR', 'UPI', 'UPI-HDFC-001', 'APPROVED', 95000.00, 90000.00, 145000.00, 150000.00, 'UPI Payment', DATE_SUB(NOW(), INTERVAL 1 DAY)),
('TXN-HDFC-009', 'ACCT-HDFC-005', 'ACCT-HDFC-006', 'TRANSFER', 8000.00, 'INR', 'UPI', 'UPI-HDFC-002', 'APPROVED', 110000.00, 102000.00, 180000.00, 188000.00, 'UPI Payment', DATE_SUB(NOW(), INTERVAL 1 DAY)),
-- NEFT Transactions
('TXN-HDFC-010', 'ACCT-HDFC-002', 'ACCT-HDFC-004', 'TRANSFER', 20000.00, 'INR', 'NEFT', 'NEFT-HDFC-001', 'APPROVED', 240000.00, 220000.00, 165000.00, 185000.00, 'NEFT Transfer', DATE_SUB(NOW(), INTERVAL 2 DAY)),
-- Failed Transactions
('TXN-HDFC-011', 'ACCT-HDFC-008', NULL, 'WITHDRAWAL', 100000.00, 'INR', 'ATM', 'ATM2001001', 'DECLINED', 68000.00, 68000.00, NULL, NULL, 'Insufficient funds', DATE_SUB(NOW(), INTERVAL 1 DAY)),
-- Recent transactions (last 24 hours)
('TXN-HDFC-012', 'ACCT-HDFC-001', NULL, 'WITHDRAWAL', 4000.00, 'INR', 'ATM', 'ATM2001001', 'APPROVED', 150000.00, 146000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 12 HOUR)),
('TXN-HDFC-013', 'ACCT-HDFC-006', NULL, 'WITHDRAWAL', 6000.00, 'INR', 'ATM', 'ATM2001001', 'APPROVED', 188000.00, 182000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 6 HOUR)),
('TXN-HDFC-014', 'ACCT-HDFC-003', NULL, 'WITHDRAWAL', 2500.00, 'INR', 'ATM', 'ATM2002001', 'APPROVED', 90000.00, 87500.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 3 HOUR)),
('TXN-HDFC-015', 'ACCT-HDFC-001', NULL, 'WITHDRAWAL', 3500.00, 'INR', 'ATM', 'ATM2001002', 'APPROVED', 146000.00, 142500.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 1 HOUR));

-- ============================================================================
-- DATA VERIFICATION AND STATISTICS
-- ============================================================================

-- Display summary statistics
SELECT 'HDFC Bank - Database Setup Complete!' AS Status;
SELECT COUNT(*) AS Total_Customers FROM customer;
SELECT COUNT(*) AS Total_Accounts FROM account;
SELECT COUNT(*) AS Total_Cards FROM cards;
SELECT COUNT(*) AS Total_ATMs FROM atm;
SELECT COUNT(*) AS Total_Transactions FROM transaction;
SELECT SUM(balance) AS Total_Balance_In_System FROM account WHERE account_status = 'ACTIVE';
SELECT COUNT(*) AS Active_Cards FROM cards WHERE card_status = 'ACTIVE';
SELECT COUNT(*) AS Online_ATMs FROM atm WHERE atm_status = 'ONLINE';

-- ============================================================================
-- END OF HDFC SCHEMA
-- ============================================================================
