-- data.sql

-- Insert sample issuer banks
INSERT INTO issuer_banks (bank_id, bank_name, bank_code, grpc_endpoint, rest_endpoint, is_active, country, supported_card_types)
VALUES
('BANK-SBI', 'State Bank of India', 'SBIN', 'localhost:9092', 'http://localhost:8082', TRUE, 'IND', 'VISA,MASTERCARD,RUPAY'),
('BANK-HDFC', 'HDFC Bank', 'HDFC', 'localhost:9091', 'http://localhost:8081', TRUE, 'IND', 'VISA,MASTERCARD,RUPAY');

-- Insert sample cards corresponding to SBI and HDFC data
INSERT INTO cards (card_id, card_number, card_type, expiry_date, cvv_hash, issuer_bank_id, issuer_bank_name, account_number, cardholder_name, status, is_active)
VALUES
-- SBI Cards
('UUID-SBI-001', '4000123456789001', 'VISA', '01/29', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-SBI', 'State Bank of India', '1001000000001', 'Rahul Sharma', 'ACTIVE', TRUE),
('UUID-SBI-002', '5000123456789002', 'MASTERCARD', '01/29', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-SBI', 'State Bank of India', '1001000000002', 'Priya Verma', 'ACTIVE', TRUE),
-- HDFC Cards
('UUID-HDFC-001', '4000200020000001', 'VISA', '03/29', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-HDFC', 'HDFC Bank', '2001000000001', 'Amit Kumar', 'ACTIVE', TRUE),
('UUID-HDFC-002', '3700200020000002', 'AMEX', '04/29', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'BANK-HDFC', 'HDFC Bank', '2001000000002', 'Sneha Reddy', 'ACTIVE', TRUE);
