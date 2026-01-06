-- data-sbi.sql
-- ============================================================================
-- SBI BANK - SAMPLE DATA FOR TESTING (Port 8082/9092)
-- ============================================================================

-- ============================================================================
-- ADDRESSES (Address normalization - insert before all entities)
-- ============================================================================
INSERT INTO address (address_id, address_line1, address_line2, city, state, postal_code, country, latitude, longitude, is_verified)
VALUES
-- Branch addresses
('ADDR-SBI-BR-001', 'Mumbai Samachar Marg', 'Fort Area', 'Mumbai', 'Maharashtra', '400001', 'India', 18.9338, 72.8354, TRUE),
('ADDR-SBI-BR-002', 'Shivaji Park Road', 'Dadar West', 'Mumbai', 'Maharashtra', '400028', 'India', 19.0176, 72.8430, TRUE),
('ADDR-SBI-BR-003', 'Parliament Street', 'Near Jantar Mantar', 'New Delhi', 'Delhi', '110001', 'India', 28.6304, 77.2177, TRUE),
('ADDR-SBI-BR-004', 'Mahatma Gandhi Road', 'Near Trinity Circle', 'Bangalore', 'Karnataka', '560001', 'India', 12.9716, 77.5946, TRUE),
('ADDR-SBI-BR-005', '100 Feet Road', 'Indiranagar', 'Bangalore', 'Karnataka', '560038', 'India', 12.9783, 77.6408, TRUE),
('ADDR-SBI-BR-006', 'Sector 10, Kharghar', 'Near APMC Market', 'Navi Mumbai', 'Maharashtra', '410210', 'India', 19.0433, 73.0700, TRUE),
-- Customer addresses
('ADDR-SBI-CU-001', '123 MG Road', NULL, 'Bangalore', 'Karnataka', '560001', 'India', NULL, NULL, TRUE),
('ADDR-SBI-CU-002', '456 Linking Road', NULL, 'Mumbai', 'Maharashtra', '400050', 'India', NULL, NULL, TRUE),
('ADDR-SBI-CU-003', '789 Civil Lines', NULL, 'Jaipur', 'Rajasthan', '302006', 'India', NULL, NULL, TRUE),
('ADDR-SBI-CU-004', '234 MG Road', NULL, 'Kochi', 'Kerala', '682016', 'India', NULL, NULL, TRUE),
('ADDR-SBI-CU-005', '567 Brigade Road', NULL, 'Bangalore', 'Karnataka', '560025', 'India', NULL, NULL, TRUE),
-- ATM addresses (offsite ATMs)
('ADDR-SBI-ATM-001', 'Churchgate Station', NULL, 'Mumbai', 'Maharashtra', '400020', 'India', 18.9322, 72.8264, TRUE),
('ADDR-SBI-ATM-002', 'Bandra Station Road', NULL, 'Mumbai', 'Maharashtra', '400050', 'India', 19.0596, 72.8295, TRUE);

-- ============================================================================
-- BRANCHES (Branch master data)
-- ============================================================================
INSERT INTO branch (branch_id, ifsc_code, branch_name, branch_type, address_id, manager_name, contact_phone, contact_email, services_offered, working_hours, established_date, is_active)
VALUES
('BRANCH-SBI-MUM-001', 'SBIN0000001', 'SBI Mumbai Main Branch', 'MAIN', 'ADDR-SBI-BR-001', 'Ramesh Kumar', '+91-2222660001', 'mumbai.main@sbi.co.in', 'SAVINGS,CURRENT,LOANS,LOCKERS,FOREX,NRI,GOLD_LOANS', 'Mon-Fri: 10:00-16:00, Sat: 10:00-13:00', '1955-07-01', TRUE),
('BRANCH-SBI-MUM-002', 'SBIN0000002', 'SBI Dadar Branch', 'URBAN', 'ADDR-SBI-BR-002', 'Sunita Patil', '+91-2222660002', 'dadar@sbi.co.in', 'SAVINGS,CURRENT,LOANS,LOCKERS', 'Mon-Fri: 10:00-16:00, Sat: 10:00-13:00', '1960-04-12', TRUE),
('BRANCH-SBI-DEL-001', 'SBIN0000003', 'SBI Parliament Street Branch', 'MAIN', 'ADDR-SBI-BR-003', 'Suresh Verma', '+91-1123320001', 'parliament.st@sbi.co.in', 'SAVINGS,CURRENT,LOANS,LOCKERS,FOREX,NRI', 'Mon-Fri: 10:00-16:00, Sat: 10:00-13:00', '1958-03-25', TRUE),
('BRANCH-SBI-BLR-001', 'SBIN0000004', 'SBI MG Road Branch', 'URBAN', 'ADDR-SBI-BR-004', 'Lakshmi Rao', '+91-8025580001', 'mgroad.blr@sbi.co.in', 'SAVINGS,CURRENT,LOANS,LOCKERS', 'Mon-Fri: 10:00-16:00, Sat: 10:00-13:00', '1965-09-15', TRUE),
('BRANCH-SBI-BLR-002', 'SBIN0000005', 'SBI Indiranagar Branch', 'URBAN', 'ADDR-SBI-BR-005', 'Arun Murthy', '+91-8025580002', 'indiranagar@sbi.co.in', 'SAVINGS,CURRENT,LOANS', 'Mon-Fri: 10:00-16:00, Sat: 10:00-13:00', '2002-01-20', TRUE),
('BRANCH-SBI-RUR-001', 'SBIN0000006', 'SBI Kharghar Rural Branch', 'RURAL', 'ADDR-SBI-BR-006', 'Ganesh Pawar', '+91-2227410001', 'kharghar@sbi.co.in', 'SAVINGS,CURRENT,KISAN_CREDIT', 'Mon-Fri: 10:00-14:00, Sat: 10:00-12:00', '2008-05-10', TRUE);

-- ============================================================================
-- USERS (Login credentials)
-- ============================================================================
INSERT INTO users (id, username, email, password_hash, role, first_name, last_name, enabled)
VALUES 
('USER-SBI-001', 'rahul_sbi', 'rahul.sbi@example.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Rahul', 'Sharma', TRUE),
('USER-SBI-002', 'priya_sbi', 'priya.sbi@example.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Priya', 'Patel', TRUE),
('USER-SBI-003', 'karan_sbi', 'karan.sbi@example.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Karan', 'Singh', TRUE),
('USER-SBI-004', 'anjali_sbi', 'anjali.sbi@example.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Anjali', 'Nair', TRUE),
('USER-SBI-005', 'rohan_sbi', 'rohan.sbi@example.com', '$2a$10$D/..passwordhash...', 'CUSTOMER', 'Rohan', 'Gupta', TRUE);

-- ============================================================================
-- CUSTOMERS (5 customers with address_id FK)
-- ============================================================================
INSERT INTO customer (customer_id, customer_number, first_name, last_name, email, phone, customer_status, date_of_birth, gender, address_id)
VALUES 
('CUST-SBI-001', 'SBI1001', 'Rahul', 'Sharma', 'rahulsharmadev.talk@gmail.com', '9876543210', 'ACTIVE', '1990-05-15', 'MALE', 'ADDR-SBI-CU-001'),
('CUST-SBI-002', 'SBI1002', 'Priya', 'Patel', 'priya.sbi@example.com', '9876543211', 'ACTIVE', '1992-08-20', 'FEMALE', 'ADDR-SBI-CU-002'),
('CUST-SBI-003', 'SBI1003', 'Karan', 'Singh', 'karan.sbi@example.com', '9876543212', 'ACTIVE', '1985-09-12', 'MALE', 'ADDR-SBI-CU-003'),
('CUST-SBI-004', 'SBI1004', 'Anjali', 'Nair', 'anjali.sbi@example.com', '9876543213', 'ACTIVE', '1994-06-28', 'FEMALE', 'ADDR-SBI-CU-004'),
('CUST-SBI-005', 'SBI1005', 'Rohan', 'Gupta', 'rohan.sbi@example.com', '9876543214', 'ACTIVE', '1989-11-03', 'MALE', 'ADDR-SBI-CU-005');

-- ============================================================================
-- IDENTITY VERIFICATION (KYC records for customers)
-- ============================================================================
INSERT INTO identity_verification (verification_id, entity_type, entity_id, verification_type, document_type, document_number, status, verified_by, verified_at)
VALUES
('VER-SBI-KYC-001', 'CUSTOMER', 'CUST-SBI-001', 'KYC', 'AADHAAR', '234567890123', 'VERIFIED', 'UIDAI', NOW()),
('VER-SBI-KYC-002', 'CUSTOMER', 'CUST-SBI-002', 'KYC', 'AADHAAR', '34567890123', 'VERIFIED', 'UIDAI', NOW()),
('VER-SBI-KYC-003', 'CUSTOMER', 'CUST-SBI-003', 'KYC', 'PAN', 'KLMNO1234P', 'VERIFIED', 'Income Tax Department', NOW()),
('VER-SBI-KYC-004', 'CUSTOMER', 'CUST-SBI-004', 'KYC', 'AADHAAR', '456789012345', 'VERIFIED', 'UIDAI', NOW()),
('VER-SBI-KYC-005', 'CUSTOMER', 'CUST-SBI-005', 'KYC', 'AADHAAR', '567890123456', 'VERIFIED', 'UIDAI', NOW());

-- ============================================================================
-- ACCOUNTS (8 accounts - linked to branches)
-- ============================================================================
INSERT INTO account (account_id, account_number, customer_id, ifsc_code, account_type, account_status, balance, hold_amount, currency, opened_at)
VALUES 
-- Customer 1 accounts (Bangalore - MG Road Branch)
('ACCT-SBI-001', '1001000000001', 'CUST-SBI-001', 'SBIN0000004', 'SAVINGS', 'ACTIVE', 50000.00, 0.00, 'INR', NOW()),
('ACCT-SBI-002', '1001000000002', 'CUST-SBI-001', 'SBIN0000004', 'CURRENT', 'ACTIVE', 150000.00, 5000.00, 'INR', NOW()),
-- Customer 2 accounts (Mumbai - Mumbai Main Branch)
('ACCT-SBI-003', '1001000000003', 'CUST-SBI-002', 'SBIN0000001', 'SAVINGS', 'ACTIVE', 75000.00, 0.00, 'INR', NOW()),
('ACCT-SBI-004', '1001000000004', 'CUST-SBI-002', 'SBIN0000001', 'CURRENT', 'ACTIVE', 200000.00, 8000.00, 'INR', NOW()),
-- Customer 3 accounts (Delhi - Parliament Street Branch)
('ACCT-SBI-005', '1001000000005', 'CUST-SBI-003', 'SBIN0000003', 'SAVINGS', 'ACTIVE', 135000.00, 0.00, 'INR', NOW()),
-- Customer 4 accounts (Mumbai - Dadar Branch)
('ACCT-SBI-006', '1001000000006', 'CUST-SBI-004', 'SBIN0000002', 'SAVINGS', 'ACTIVE', 92000.00, 0.00, 'INR', NOW()),
('ACCT-SBI-007', '1001000000007', 'CUST-SBI-004', 'SBIN0000002', 'CURRENT', 'ACTIVE', 175000.00, 10000.00, 'INR', NOW()),
-- Customer 5 accounts (Bangalore - Indiranagar Branch)
('ACCT-SBI-008', '1001000000008', 'CUST-SBI-005', 'SBIN0000005', 'SAVINGS', 'ACTIVE', 82000.00, 0.00, 'INR', NOW());

-- ============================================================================
-- CARDS (hsm_pin 1234, CVV 123)
-- ============================================================================
-- hsm_pin 1234: efVlvXnG3IXbcaM4joUT9CLcDo7xaYRU4dAEUPR9Ttg=
-- CVV 123: a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3
INSERT INTO cards (card_id, account_id, card_number, card_type, card_status, credit_limit, available_credit, hsm_pin, key_version, master_key_id, cvv_hash, network, issued_at, expiry_at, is_kyc_verified, is_international_allowed, two_factor_enabled)
VALUES 
-- Debit cards
('CARD-SBI-001', 'ACCT-SBI-001', '4532123456789001', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'TflJzBA1GfdJ+gX+NBd6C+JZs+kL1/qs1UrA3v8T6BM=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-01-01', '2029-01-01', TRUE, FALSE, TRUE),
('CARD-SBI-002', 'ACCT-SBI-002', '5234567890123002', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'wPEyi7G8yc0qLB0hPCF0hs039A5ehfFJ5gBwEWbR7l8=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'MASTERCARD', '2024-01-15', '2029-01-15', TRUE, TRUE, TRUE),
('CARD-SBI-003', 'ACCT-SBI-003', '4532123456789003', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'DP2JRVEZghh6SCuveW6hAaNNeCgQQPNEnDMdLyUmyLk=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-02-01', '2029-02-01', TRUE, FALSE, TRUE),
('CARD-SBI-004', 'ACCT-SBI-005', '5234567890123004', 'DEBIT', 'ACTIVE', 0.00, 0.00, 'fXudGwiul03bqvTZLHxB50g2NfTfG8471k/aQ3YFyIw=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'MASTERCARD', '2024-02-15', '2029-02-15', TRUE, TRUE, TRUE),
-- Credit cards
('CARD-SBI-005', 'ACCT-SBI-002', '3782345678901016', 'CREDIT', 'ACTIVE', 100000.00, 100000.00, '6BouKIjADP5EI+06IRfwfv6SsinAXggUzPT5Z01d54Q=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'AMEX', '2024-01-01', '2029-01-01', TRUE, TRUE, TRUE),
('CARD-SBI-006', 'ACCT-SBI-004', '3782456789012017', 'CREDIT', 'ACTIVE', 150000.00, 145000.00, 'RE89Qm7ILtqlzKuY4uQEYXuP3Caq02ryd3S3Bv3HUN0=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'AMEX', '2024-02-01', '2029-02-01', TRUE, TRUE, TRUE),
('CARD-SBI-007', 'ACCT-SBI-007', '4532123456789007', 'CREDIT', 'ACTIVE', 200000.00, 195000.00, 'LglAk8NZiHt1yjXvfKC0iIUYx4nE1cD/fYAvjdxqcVM=', 1, 'MASTER_KEY_V1', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'VISA', '2024-03-01', '2029-03-01', TRUE, TRUE, TRUE);

-- ============================================================================
-- ATMs (6 ATMs with address_id FK - onsite ATMs use branch addresses)
-- ============================================================================
INSERT INTO atm (atm_id, address_id, ifsc_code, atm_type, atm_status, cash_withdrawal_enabled, cash_deposit_enabled, balance_inquiry_enabled, mini_statement_enabled, pin_change_enabled, last_maintenance_at, next_maintenance_at)
VALUES 
-- Onsite ATMs (use branch addresses)
('ATM1001001', 'ADDR-SBI-BR-001', 'SBIN0000001', 'ONSITE', 'ONLINE', TRUE, TRUE, TRUE, TRUE, TRUE, NULL, NULL),
('ATM1001002', 'ADDR-SBI-BR-002', 'SBIN0000002', 'ONSITE', 'ONLINE', TRUE, TRUE, TRUE, TRUE, TRUE, NULL, NULL),
('ATM1003001', 'ADDR-SBI-BR-003', 'SBIN0000003', 'ONSITE', 'ONLINE', TRUE, TRUE, TRUE, TRUE, TRUE, NULL, NULL),
('ATM1004001', 'ADDR-SBI-BR-004', 'SBIN0000004', 'ONSITE', 'ONLINE', TRUE, TRUE, TRUE, TRUE, TRUE, NULL, NULL),
-- Offsite ATMs (use dedicated addresses with GPS)
('ATM1002001', 'ADDR-SBI-ATM-001', NULL, 'OFFSITE', 'ONLINE', TRUE, FALSE, TRUE, TRUE, TRUE, NULL, NULL),
('ATM1002002', 'ADDR-SBI-ATM-002', NULL, 'OFFSITE', 'ONLINE', TRUE, FALSE, TRUE, TRUE, TRUE, NULL, NULL);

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
-- VALUES ('ATM1001001', 'demo-terminal-sbi-001', 'BOUND', NOW(), NOW());

-- ============================================================================
-- TRANSACTIONS (15 transactions for testing)
-- ============================================================================
INSERT INTO transaction (transaction_id, sender_account_id, receiver_account_id, transaction_type, amount, currency, channel_type, channel_id, transaction_status, sender_balance_before, sender_balance_after, receiver_balance_before, receiver_balance_after, remarks, created_at)
VALUES 
-- Withdrawals
('TXN-SBI-001', 'ACCT-SBI-001', NULL, 'WITHDRAWAL', 5000.00, 'INR', 'ATM', 'ATM1001001', 'APPROVED', 55000.00, 50000.00, NULL, NULL, 'ATM Withdrawal at ATM1001001', DATE_SUB(NOW(), INTERVAL 5 DAY)),
('TXN-SBI-002', 'ACCT-SBI-003', NULL, 'WITHDRAWAL', 4000.00, 'INR', 'ATM', 'ATM1002001', 'APPROVED', 79000.00, 75000.00, NULL, NULL, 'ATM Withdrawal at ATM1002001', DATE_SUB(NOW(), INTERVAL 4 DAY)),
('TXN-SBI-003', 'ACCT-SBI-005', NULL, 'WITHDRAWAL', 3000.00, 'INR', 'ATM', 'ATM1003001', 'APPROVED', 138000.00, 135000.00, NULL, NULL, 'ATM Withdrawal at ATM1003001', DATE_SUB(NOW(), INTERVAL 3 DAY)),
-- Deposits
('TXN-SBI-004', NULL, 'ACCT-SBI-001', 'DEPOSIT', 20000.00, 'INR', 'ATM', 'ATM1001001', 'APPROVED', NULL, NULL, 50000.00, 70000.00, 'ATM Deposit at ATM1001001', DATE_SUB(NOW(), INTERVAL 4 DAY)),
('TXN-SBI-005', NULL, 'ACCT-SBI-006', 'DEPOSIT', 15000.00, 'INR', 'ATM', 'ATM1004001', 'APPROVED', NULL, NULL, 92000.00, 107000.00, 'ATM Deposit at ATM1004001', DATE_SUB(NOW(), INTERVAL 3 DAY)),
-- Transfers
('TXN-SBI-006', 'ACCT-SBI-002', 'ACCT-SBI-003', 'TRANSFER', 10000.00, 'INR', 'ATM', 'ATM1001001', 'APPROVED', 150000.00, 140000.00, 75000.00, 85000.00, 'ATM Transfer', DATE_SUB(NOW(), INTERVAL 5 DAY)),
('TXN-SBI-007', 'ACCT-SBI-004', 'ACCT-SBI-005', 'TRANSFER', 12000.00, 'INR', 'ATM', 'ATM1002001', 'APPROVED', 200000.00, 188000.00, 135000.00, 147000.00, 'ATM Transfer', DATE_SUB(NOW(), INTERVAL 4 DAY)),
-- UPI Transactions
('TXN-SBI-008', 'ACCT-SBI-003', 'ACCT-SBI-001', 'TRANSFER', 5000.00, 'INR', 'UPI', 'UPI-SBI-001', 'APPROVED', 85000.00, 80000.00, 70000.00, 75000.00, 'UPI Payment', DATE_SUB(NOW(), INTERVAL 1 DAY)),
('TXN-SBI-009', 'ACCT-SBI-005', 'ACCT-SBI-006', 'TRANSFER', 7000.00, 'INR', 'UPI', 'UPI-SBI-002', 'APPROVED', 147000.00, 140000.00, 107000.00, 114000.00, 'UPI Payment', DATE_SUB(NOW(), INTERVAL 1 DAY)),
-- NEFT Transactions
('TXN-SBI-010', 'ACCT-SBI-002', 'ACCT-SBI-004', 'TRANSFER', 25000.00, 'INR', 'NEFT', 'NEFT-SBI-001', 'APPROVED', 140000.00, 115000.00, 188000.00, 213000.00, 'NEFT Transfer', DATE_SUB(NOW(), INTERVAL 2 DAY)),
-- Failed Transactions
('TXN-SBI-011', 'ACCT-SBI-008', NULL, 'WITHDRAWAL', 150000.00, 'INR', 'ATM', 'ATM1001001', 'DECLINED', 82000.00, 82000.00, NULL, NULL, 'Insufficient funds', DATE_SUB(NOW(), INTERVAL 1 DAY)),
-- Recent transactions (last 24 hours)
('TXN-SBI-012', 'ACCT-SBI-001', NULL, 'WITHDRAWAL', 2000.00, 'INR', 'ATM', 'ATM1001001', 'APPROVED', 75000.00, 73000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 12 HOUR)),
('TXN-SBI-013', 'ACCT-SBI-006', NULL, 'WITHDRAWAL', 5000.00, 'INR', 'ATM', 'ATM1004001', 'APPROVED', 114000.00, 109000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 8 HOUR)),
('TXN-SBI-014', 'ACCT-SBI-003', NULL, 'WITHDRAWAL', 3000.00, 'INR', 'ATM', 'ATM1002001', 'APPROVED', 80000.00, 77000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 4 HOUR)),
('TXN-SBI-015', 'ACCT-SBI-001', NULL, 'WITHDRAWAL', 4000.00, 'INR', 'ATM', 'ATM1001002', 'APPROVED', 73000.00, 69000.00, NULL, NULL, 'ATM Withdrawal', DATE_SUB(NOW(), INTERVAL 30 MINUTE));

-- ============================================================================
-- DATA VERIFICATION AND STATISTICS
-- ============================================================================

-- Display summary statistics
SELECT 'SBI Bank - Database Setup Complete!' AS Status;
SELECT COUNT(*) AS Total_Customers FROM customer;
SELECT COUNT(*) AS Total_Accounts FROM account;
SELECT COUNT(*) AS Total_Cards FROM cards;
SELECT COUNT(*) AS Total_ATMs FROM atm;
SELECT COUNT(*) AS Total_Transactions FROM transaction;
SELECT SUM(balance) AS Total_Balance_In_System FROM account WHERE account_status = 'ACTIVE';
SELECT COUNT(*) AS Active_Cards FROM cards WHERE card_status = 'ACTIVE';
SELECT COUNT(*) AS Online_ATMs FROM atm WHERE atm_status = 'ONLINE';

-- ============================================================================
-- END OF SBI SCHEMA
-- ============================================================================
