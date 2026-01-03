-- ============================================================================
-- ATM Cash Management - Database Initialization Script
-- ============================================================================
-- Purpose: Initialize cash inventory and cassettes for ATM-001
-- Run this after executing schema.sql
-- ============================================================================

-- Initialize cash inventory for ATM-001
INSERT INTO atm_cash_inventory (atm_id, total_cash_value, version)
VALUES ('ATM-001', 0, 1)
ON DUPLICATE KEY UPDATE atm_id = atm_id;

-- Insert/Update cassettes for ATM-001
-- Slot 1: 2000 denomination
INSERT INTO atm_cassette (atm_id, slot_number, denomination, note_count, max_capacity, min_threshold, is_active)
VALUES ('ATM-001', 1, 2000, 500, 2000, 50, TRUE)
ON DUPLICATE KEY UPDATE 
    note_count = 500,
    max_capacity = 2000,
    min_threshold = 50,
    is_active = TRUE;

-- Slot 2: 500 denomination
INSERT INTO atm_cassette (atm_id, slot_number, denomination, note_count, max_capacity, min_threshold, is_active)
VALUES ('ATM-001', 2, 500, 800, 2000, 50, TRUE)
ON DUPLICATE KEY UPDATE 
    note_count = 800,
    max_capacity = 2000,
    min_threshold = 50,
    is_active = TRUE;

-- Slot 3: 200 denomination
INSERT INTO atm_cassette (atm_id, slot_number, denomination, note_count, max_capacity, min_threshold, is_active)
VALUES ('ATM-001', 3, 200, 1000, 2000, 50, TRUE)
ON DUPLICATE KEY UPDATE 
    note_count = 1000,
    max_capacity = 2000,
    min_threshold = 50,
    is_active = TRUE;

-- Slot 4: 100 denomination
INSERT INTO atm_cassette (atm_id, slot_number, denomination, note_count, max_capacity, min_threshold, is_active)
VALUES ('ATM-001', 4, 100, 1500, 2000, 50, TRUE)
ON DUPLICATE KEY UPDATE 
    note_count = 1500,
    max_capacity = 2000,
    min_threshold = 50,
    is_active = TRUE;

-- Calculate and update total cash value
UPDATE atm_cash_inventory
SET total_cash_value = (
    SELECT SUM(note_count * denomination)
    FROM atm_cassette
    WHERE atm_id = 'ATM-001' AND is_active = TRUE
),
version = version + 1
WHERE atm_id = 'ATM-001';

-- Verify setup
SELECT 
    'ATM Inventory' as info_type,
    atm_id,
    total_cash_value,
    version,
    last_updated
FROM atm_cash_inventory
WHERE atm_id = 'ATM-001'

UNION ALL

SELECT 
    CONCAT('Cassette Slot ', slot_number) as info_type,
    atm_id,
    CONCAT(denomination, ' x ', note_count, ' = ₹', (denomination * note_count)) as total_cash_value,
    IF(is_active, 'ACTIVE', 'INACTIVE') as version,
    NULL as last_updated
FROM atm_cassette
WHERE atm_id = 'ATM-001'
ORDER BY info_type;

-- Expected total: ₹2,100,000
-- (2000 x 500) + (500 x 800) + (200 x 1000) + (100 x 1500)
-- = 1,000,000 + 400,000 + 200,000 + 150,000
-- = ₹21,50,000
