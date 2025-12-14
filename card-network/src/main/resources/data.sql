-- data.sql
-- ============================================================================
-- CARD NETWORK DATA (Port 8086/9096)
-- GLOBAL REGISTRY
-- ============================================================================

-- 1. Issuer Banks (Gateway endpoints)
-- Using INSERT IGNORE to make this script idempotent (safe for re-runs)
INSERT IGNORE INTO issuer_banks (bank_id, bank_name, bank_code, grpc_endpoint, rest_endpoint, is_active, country, supported_card_types)
VALUES
('BANK-SBI', 'State Bank of India', 'SBIN', 'localhost:9093', 'http://localhost:8082', TRUE, 'IND', 'VISA,MASTERCARD,RUPAY'),
('BANK-HDFC', 'HDFC Bank', 'HDFC', 'localhost:9091', 'http://localhost:8081', TRUE, 'IND', 'VISA,MASTERCARD,RUPAY');

-- 2. Global Card Registry (Maps all Cards to their Issuer Bank)
--    Crucial: Card Number MUST match what is in data-sbi.sql and data-hdfc.sql

-- SBI Cards (Routed to BANK-SBI)
INSERT IGNORE INTO cards (card_id, card_number, card_type, expiry_date, cvv_hash, issuer_bank_id, issuer_bank_name, account_number, cardholder_name, status, is_active)
VALUES
('UUID-SBI-001', '4000123456789001', 'VISA', '01/29', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-SBI', 'State Bank of India', '1001000000001', 'Rahul Sharma', 'ACTIVE', TRUE),
('UUID-SBI-002', '5000123456789002', 'MASTERCARD', '01/29', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-SBI', 'State Bank of India', '1001000000002', 'Priya Verma', 'ACTIVE', TRUE);

-- HDFC Cards (Routed to BANK-HDFC)
INSERT IGNORE INTO cards (card_id, card_number, card_type, expiry_date, cvv_hash, issuer_bank_id, issuer_bank_name, account_number, cardholder_name, status, is_active)
VALUES
('UUID-HDFC-001', '4111200020000001', 'VISA', '03/29', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-HDFC', 'HDFC Bank', '2001000000001', 'Amit Kumar', 'ACTIVE', TRUE),
('UUID-HDFC-002', '3700200020000002', 'AMEX', '04/29', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-HDFC', 'HDFC Bank', '2001000000002', 'Sneha Reddy', 'ACTIVE', TRUE);
