-- data.sql
-- ============================================================================
-- CARD NETWORK DATA (Port 8086/9095)
-- GLOBAL REGISTRY
-- ============================================================================

-- 1. Issuer Banks (Gateway endpoints)
-- Using INSERT IGNORE to make this script idempotent (safe for re-runs)
INSERT IGNORE INTO issuer_banks (bank_id, bank_name, bank_code, grpc_endpoint, rest_endpoint, is_active, country, supported_card_types)
VALUES
('BANK-SBI', 'State Bank of India', 'SBIN', 'localhost:9093', 'http://localhost:8082', TRUE, 'IND', 'VISA,MASTERCARD,RUPAY,AMEX'),
('BANK-HDFC', 'HDFC Bank', 'HDFC', 'localhost:9091', 'http://localhost:8081', TRUE, 'IND', 'VISA,MASTERCARD,RUPAY,AMEX');

-- 2. Global Card Registry (Maps ALL Cards to their Issuer Bank)
--    CRITICAL: Card Numbers MUST match exactly what is in data-sbi.sql and data-hdfc.sql
--    This registry allows Card Network to route transactions to the correct issuer bank

-- ===========================================
-- SBI BANK CARDS (Routed to BANK-SBI @ localhost:9093)
-- ===========================================
INSERT IGNORE INTO cards (card_id, card_number, card_type, expiry_at, cvv_hash, issuer_bank_id, issuer_bank_name, account_number, cardholder_name, status, is_active)
VALUES
-- SBI Debit Cards
('CARD-SBI-001', '4532123456789001', 'DEBIT', '2029-01-01', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-SBI', 'State Bank of India', '1001000000001', 'Rahul Sharma', 'ACTIVE', TRUE),
('CARD-SBI-002', '5234567890123002', 'DEBIT', '2029-01-15', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-SBI', 'State Bank of India', '1001000000002', 'Rahul Sharma', 'ACTIVE', TRUE),
('CARD-SBI-003', '4532123456789003', 'DEBIT', '2029-02-01', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-SBI', 'State Bank of India', '1001000000003', 'Priya Patel', 'ACTIVE', TRUE),
('CARD-SBI-004', '5234567890123004', 'DEBIT', '2029-02-15', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-SBI', 'State Bank of India', '1001000000005', 'Karan Singh', 'ACTIVE', TRUE),

-- SBI Credit Cards
('CARD-SBI-005', '3782345678901016', 'CREDIT', '2029-01-01', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-SBI', 'State Bank of India', '1001000000002', 'Rahul Sharma', 'ACTIVE', TRUE),
('CARD-SBI-006', '3782456789012017', 'CREDIT', '2029-02-01', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-SBI', 'State Bank of India', '1001000000004', 'Priya Patel', 'ACTIVE', TRUE),
('CARD-SBI-007', '4532123456789007', 'CREDIT', '2029-03-01', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-SBI', 'State Bank of India', '1001000000007', 'Anjali Nair', 'ACTIVE', TRUE);

-- ===========================================
-- HDFC BANK CARDS (Routed to BANK-HDFC @ localhost:9091)
-- ===========================================
INSERT IGNORE INTO cards (card_id, card_number, card_type, expiry_at, cvv_hash, issuer_bank_id, issuer_bank_name, account_number, cardholder_name, status, is_active)
VALUES
-- HDFC Debit Cards
('CARD-HDFC-001', '4111200020000001', 'DEBIT', '2029-01-01', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-HDFC', 'HDFC Bank', '2001000000001', 'Amit Kumar', 'ACTIVE', TRUE),
('CARD-HDFC-002', '5234200020000002', 'DEBIT', '2029-01-15', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-HDFC', 'HDFC Bank', '2001000000002', 'Amit Kumar', 'ACTIVE', TRUE),
('CARD-HDFC-003', '4111200020000003', 'DEBIT', '2029-02-01', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-HDFC', 'HDFC Bank', '2001000000003', 'Sneha Reddy', 'ACTIVE', TRUE),
('CARD-HDFC-004', '5234200020000004', 'DEBIT', '2029-02-15', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-HDFC', 'HDFC Bank', '2001000000005', 'Vikram Malhotra', 'ACTIVE', TRUE),

-- HDFC Credit Cards
('CARD-HDFC-005', '3700200020000005', 'CREDIT', '2029-01-01', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-HDFC', 'HDFC Bank', '2001000000002', 'Amit Kumar', 'ACTIVE', TRUE),
('CARD-HDFC-006', '3700200020000006', 'CREDIT', '2029-02-01', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-HDFC', 'HDFC Bank', '2001000000004', 'Sneha Reddy', 'ACTIVE', TRUE),
('CARD-HDFC-007', '4111200020000007', 'CREDIT', '2029-03-01', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-HDFC', 'HDFC Bank', '2001000000007', 'Neha Desai', 'ACTIVE', TRUE);

-- ============================================================================
-- VERIFICATION SUMMARY
-- ============================================================================
-- Total Cards Registered: 14 (7 SBI + 7 HDFC)
-- This allows cross-bank ATM transactions:
--   - SBI cards can be used at HDFC ATMs (routed to BANK-SBI)
--   - HDFC cards can be used at SBI ATMs (routed to BANK-HDFC)
-- ============================================================================
