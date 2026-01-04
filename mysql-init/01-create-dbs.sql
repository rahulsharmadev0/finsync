-- 01-create-dbs.sql
CREATE DATABASE IF NOT EXISTS sbi_db;
CREATE DATABASE IF NOT EXISTS hdfc_db;
CREATE DATABASE IF NOT EXISTS card_network_db;
CREATE DATABASE IF NOT EXISTS atm_local_db;

-- ATM Local Database Schema
USE atm_local_db;

-- ATM Cassette table for cash denominations
-- ============================================================================
-- TABLE: atm_cash_inventory
-- ⚠️  WARNING: DO NOT USE DIRECT INSERT ON THIS TABLE!
-- ⚠️  For safe insertion, use: CALL usp_initialize_cash_inventory(p_atm_id, @result, @message)
-- ============================================================================
-- PURPOSE:
-- Acts as the aggregate root for physical cash state of a single ATM.
-- Stores the coarse-grained total cash value and versioning metadata.
-- Used for optimistic locking, reconciliation, and crash recovery.
-- One row represents one physical ATM machine.
-- ============================================================================
CREATE TABLE atm_cash_inventory (
  atm_id VARCHAR(20) PRIMARY KEY,
  total_cash_value BIGINT NOT NULL DEFAULT 0,
  last_updated TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  version INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  
  INDEX idx_last_updated (last_updated)
);

-- ============================================================================
-- TABLE: atm_cassette
-- PURPOSE:
-- Represents physical cash cassettes installed in an ATM.
-- Tracks denomination-wise note counts, capacity limits, and thresholds.
-- Used by ATM Server to calculate dispensability and detect low-cash states.
-- Each row maps to one physical cassette slot inside an ATM.
-- ============================================================================
CREATE TABLE atm_cassette (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,
  slot_number INT NOT NULL,
  denomination INT NOT NULL,  -- 100, 200, 500, 2000
  note_count INT NOT NULL DEFAULT 0,
  max_capacity INT NOT NULL DEFAULT 2000,
  min_threshold INT NOT NULL DEFAULT 50,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  last_dispensed_at TIMESTAMP(6), -- When was the last time this cassette gave money to a customer?
  last_replenished_at TIMESTAMP(6), -- When did an engineer last put physical notes into this cassette?
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  
  UNIQUE KEY uk_atm_slot (atm_id, slot_number),
  UNIQUE KEY uk_atm_denomination (atm_id, denomination),
  FOREIGN KEY fk_atm_id (atm_id) REFERENCES atm_cash_inventory(atm_id) ON DELETE CASCADE,
  
  INDEX idx_atm_id (atm_id),
  INDEX idx_denomination (denomination),
  INDEX idx_is_active (is_active),
  INDEX idx_note_count (note_count)
);


-- ============================================================================
-- TABLE: cassette_transaction
-- ⚠️  WARNING: DO NOT USE DIRECT INSERT ON THIS TABLE!
-- ⚠️  For safe insertion, use: CALL usp_append_cassette_transaction(...)
-- ⚠️  This is an APPEND-ONLY immutable audit log. ATM Server validates all state before calling.
-- ============================================================================
-- PURPOSE:
-- Immutable audit log of all cassette-level cash movements.
-- Captures dispense, accept, replenish, and manual adjustments.
-- Maintains before/after note counts for full traceability.
-- Used for audits, dispute resolution, and regulatory compliance.
-- ============================================================================
CREATE TABLE cassette_transaction (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,
  cassette_id BIGINT NOT NULL,
  denomination INT NOT NULL,
  transaction_type ENUM('DISPENSE', 'ACCEPT', 'REPLENISH', 'MANUAL_ADJUSTMENT') NOT NULL,
  note_count INT NOT NULL,
  previous_count INT NOT NULL,
  new_count INT NOT NULL,
  reference_id VARCHAR(40),  -- Link to Gateway transaction_id (withdrawal or deposit)
  engineer_id VARCHAR(20),  -- Who performed the action
  reason VARCHAR(255),  -- "Low cash alert", "Manual correction", etc.
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  
  FOREIGN KEY fk_atm_id (atm_id) REFERENCES atm_cash_inventory(atm_id) ON DELETE RESTRICT,
  FOREIGN KEY fk_cassette_id (cassette_id) REFERENCES atm_cassette(id) ON DELETE RESTRICT,
  
  INDEX idx_atm_id (atm_id),
  INDEX idx_cassette_id (cassette_id),
  INDEX idx_transaction_type (transaction_type),
  INDEX idx_created_at (created_at),
  INDEX idx_reference_id (reference_id)
);


-- ============================================================================
-- TABLE: low_cash_alert
-- PURPOSE:
-- Tracks low-cash alerts triggered when cassette note count
-- falls below configured minimum thresholds.
-- Supports alert lifecycle management (active, acknowledged, resolved).
-- Used by operations and engineers to manage ATM cash availability.
-- ============================================================================
CREATE TABLE low_cash_alert (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  atm_id VARCHAR(20) NOT NULL,
  cassette_id BIGINT NOT NULL,
  denomination INT NOT NULL,
  current_count INT NOT NULL,
  min_threshold INT NOT NULL,
  alert_status ENUM('ACTIVE', 'ACKNOWLEDGED', 'RESOLVED') NOT NULL DEFAULT 'ACTIVE',
  acknowledged_by VARCHAR(20),
  acknowledged_at TIMESTAMP(6),
  resolved_at TIMESTAMP(6),
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  
  FOREIGN KEY fk_atm_id (atm_id) REFERENCES atm_cash_inventory(atm_id) ON DELETE CASCADE,
  FOREIGN KEY fk_cassette_id (cassette_id) REFERENCES atm_cassette(id) ON DELETE CASCADE,
  
  INDEX idx_atm_id (atm_id),
  INDEX idx_alert_status (alert_status),
  INDEX idx_created_at (created_at)
);


-- ============================================================================
-- FUNCTIONS FOR ATM CASH INVENTORY MANAGEMENT
-- ============================================================================

-- ============================================================================
-- FUNCTION: validate_cash_amount
-- PURPOSE: Validates that cash amount is within acceptable range
-- RETURNS: 1 if valid, 0 if invalid
-- ============================================================================
DELIMITER $$
CREATE FUNCTION validate_cash_amount(p_amount BIGINT)
RETURNS INT
DETERMINISTIC
READS SQL DATA
BEGIN
  DECLARE v_result INT DEFAULT 0;
  
  -- Check if amount is non-negative and within realistic bounds (0 to 10 billion)
  IF p_amount >= 0 AND p_amount <= 10000000000 THEN
    SET v_result = 1;
  END IF;
  
  RETURN v_result;
END$$
DELIMITER ;

-- ============================================================================
-- FUNCTION: calculate_cassette_total_cash
-- PURPOSE: Calculates total cash value from all cassettes for a given ATM
-- RETURNS: Total cash value in BIGINT
-- ============================================================================
DELIMITER $$
CREATE FUNCTION calculate_cassette_total_cash(p_atm_id VARCHAR(20))
RETURNS BIGINT
READS SQL DATA
BEGIN
  DECLARE v_total_cash BIGINT DEFAULT 0;
  
  SELECT COALESCE(SUM(note_count * denomination), 0) INTO v_total_cash
  FROM atm_cassette
  WHERE atm_id = p_atm_id AND is_active = TRUE;
  
  RETURN v_total_cash;
END$$
DELIMITER ;


-- ============================================================================
-- FUNCTION: get_atm_cash_inventory_status
-- PURPOSE: Returns a JSON status of cash inventory for an ATM
-- RETURNS: JSON string with inventory details
-- ============================================================================
DELIMITER $$
CREATE FUNCTION get_atm_cash_inventory_status(p_atm_id VARCHAR(20))
RETURNS JSON
READS SQL DATA
BEGIN
  DECLARE v_result JSON;
  
  SELECT JSON_OBJECT(
    'atm_id', atm_id,
    'total_cash_value', total_cash_value,
    'version', version,
    'last_updated', last_updated,
    'cassette_count', (SELECT COUNT(*) FROM atm_cassette WHERE atm_id = p_atm_id AND is_active = TRUE),
    'calculated_total', calculate_cassette_total_cash(p_atm_id)
  ) INTO v_result
  FROM atm_cash_inventory
  WHERE atm_id = p_atm_id;
  
  RETURN v_result;
END$$
DELIMITER ;


-- ============================================================================
-- STORED PROCEDURES FOR ATM CASH INVENTORY MANAGEMENT
-- ============================================================================

-- ============================================================================
-- PROCEDURE: usp_initialize_cash_inventory
-- PURPOSE: Initialize cash inventory for a new ATM
-- PARAMS: p_atm_id - ATM identifier
-- RETURNS: Success status (0 = success, 1 = ATM already exists, 2 = error)
-- ============================================================================
DELIMITER $$
CREATE PROCEDURE usp_initialize_cash_inventory(
  IN p_atm_id VARCHAR(20),
  OUT p_result INT,
  OUT p_message VARCHAR(255)
)
BEGIN
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    SET p_result = 2;
    SET p_message = 'Error: Failed to initialize cash inventory';
  END;
  
  -- Check if ATM already exists
  IF EXISTS (SELECT 1 FROM atm_cash_inventory WHERE atm_id = p_atm_id) THEN
    SET p_result = 1;
    SET p_message = 'Error: Cash inventory already exists for this ATM';
  ELSE
    INSERT INTO atm_cash_inventory (atm_id, total_cash_value, version)
    VALUES (p_atm_id, 0, 1);
    
    SET p_result = 0;
    SET p_message = 'Success: Cash inventory initialized';
  END IF;
END$$
DELIMITER ;

-- ============================================================================
-- PROCEDURE: usp_check_cash_inventory_version
-- PURPOSE: Check current version for optimistic locking (read-only check)
-- PARAMS:
--   p_atm_id - ATM identifier
-- RETURNS: Current version and derived cash total from cassettes
-- ============================================================================
DELIMITER $$
CREATE PROCEDURE usp_check_cash_inventory_version(
  IN p_atm_id VARCHAR(20)
)
BEGIN
  SELECT 
    atm_id,
    total_cash_value as recorded_total,
    version,
    last_updated,
    calculate_cassette_total_cash(atm_id) as derived_total,
    CASE 
      WHEN total_cash_value = calculate_cassette_total_cash(atm_id) THEN 'MATCH'
      ELSE 'MISMATCH'
    END as inventory_status
  FROM atm_cash_inventory
  WHERE atm_id = p_atm_id;
END$$
DELIMITER ;

-- ============================================================================
-- PROCEDURE: usp_append_cassette_transaction
-- PURPOSE: Append-only transaction log (ATM Server initiates all movements)
-- PARAMS:
--   p_atm_id - ATM identifier
--   p_cassette_id - Cassette ID
--   p_denomination - Note denomination
--   p_transaction_type - DISPENSE, ACCEPT, REPLENISH, MANUAL_ADJUSTMENT
--   p_note_count - Number of notes in transaction
--   p_previous_count - Count before transaction (for audit)
--   p_new_count - Count after transaction (for audit)
--   p_reference_id - Link to Gateway transaction_id
--   p_engineer_id - Who performed action (if applicable)
--   p_reason - Reason for transaction
-- RETURNS: transaction_id (0 if error), result status, message
-- NOTE: This is APPEND-ONLY. ATM Server validates all state before calling.
-- ============================================================================
DELIMITER $$
CREATE PROCEDURE usp_append_cassette_transaction(
  IN p_atm_id VARCHAR(20),
  IN p_cassette_id BIGINT,
  IN p_denomination INT,
  IN p_transaction_type VARCHAR(30),
  IN p_note_count INT,
  IN p_previous_count INT,
  IN p_new_count INT,
  IN p_reference_id VARCHAR(40),
  IN p_engineer_id VARCHAR(20),
  IN p_reason VARCHAR(255),
  OUT p_transaction_id BIGINT,
  OUT p_result INT,
  OUT p_message VARCHAR(255)
)
BEGIN
  DECLARE v_cassette_exists INT;
  DECLARE v_calculated_value BIGINT;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    SET p_transaction_id = 0;
    SET p_result = 2;
    SET p_message = 'Error: Failed to append transaction';
  END;
  
  -- Validate cassette exists
  SELECT COUNT(*) INTO v_cassette_exists
  FROM atm_cassette
  WHERE id = p_cassette_id AND atm_id = p_atm_id;
  
  IF v_cassette_exists = 0 THEN
    SET p_transaction_id = 0;
    SET p_result = 1;
    SET p_message = 'Error: Cassette not found';
  ELSE
    -- APPEND transaction (immutable)
    INSERT INTO cassette_transaction 
    (atm_id, cassette_id, denomination, transaction_type, note_count, 
     previous_count, new_count, reference_id, engineer_id, reason, created_at)
    VALUES 
    (p_atm_id, p_cassette_id, p_denomination, p_transaction_type, p_note_count,
     p_previous_count, p_new_count, p_reference_id, p_engineer_id, p_reason, CURRENT_TIMESTAMP(6));
    
    SET p_transaction_id = LAST_INSERT_ID();
    SET p_result = 0;
    SET p_message = 'Success: Transaction appended to immutable log';
  END IF;
END$$
DELIMITER ;

-- ============================================================================
-- PROCEDURE: usp_sync_inventory_from_cassettes
-- PURPOSE: Application-driven sync of derived total (NOT auto-correction)
-- NOTE: App calls this AFTER all cassette updates complete and decides
--       if mismatch is acceptable or needs intervention
-- PARAMS:
--   p_atm_id - ATM identifier
--   p_expected_version - Current version app has (optimistic lock check)
-- RETURNS: sync_status, recorded_total, derived_total, version_match_result
-- ============================================================================
DELIMITER $$
CREATE PROCEDURE usp_sync_inventory_from_cassettes(
  IN p_atm_id VARCHAR(20),
  IN p_expected_version INT,
  OUT p_sync_status VARCHAR(50),
  OUT p_recorded_total BIGINT,
  OUT p_derived_total BIGINT,
  OUT p_version_match INT,
  OUT p_result INT
)
BEGIN
  DECLARE v_current_version INT;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    SET p_result = 2;
    SET p_sync_status = 'ERROR';
    SET p_recorded_total = 0;
    SET p_derived_total = 0;
    SET p_version_match = 0;
  END;
  
  -- Get current recorded total and version
  SELECT total_cash_value, version INTO p_recorded_total, v_current_version
  FROM atm_cash_inventory
  WHERE atm_id = p_atm_id;
  
  IF p_recorded_total IS NULL THEN
    SET p_result = 1;
    SET p_sync_status = 'ATM_NOT_FOUND';
    SET p_version_match = 0;
  ELSE
    -- Calculate derived total from cassettes
    SET p_derived_total = calculate_cassette_total_cash(p_atm_id);
    
    -- Check version match
    IF v_current_version = p_expected_version THEN
      SET p_version_match = 1;
    ELSE
      SET p_version_match = 0;
    END IF;
    
    -- Report status WITHOUT correcting
    IF p_recorded_total = p_derived_total THEN
      SET p_sync_status = 'MATCH';
      SET p_result = 0;
    ELSE
      SET p_sync_status = 'MISMATCH';
      SET p_result = 0;  -- Not an error, app decides what to do
    END IF;
  END IF;
END$$
DELIMITER ;

-- ============================================================================
-- PROCEDURE: usp_update_inventory_recorded_total
-- PURPOSE: Application updates recorded total after resolving mismatch
-- NOTE: App is responsible for deciding when/if to update. Database doesn't auto-correct.
-- PARAMS:
--   p_atm_id - ATM identifier
--   p_current_version - Version app has (optimistic lock)
--   p_new_recorded_total - New value (app calculated this based on business logic)
-- RETURNS: result (0=success, 1=version mismatch, 2=error), new_version
-- ============================================================================
DELIMITER $$
CREATE PROCEDURE usp_update_inventory_recorded_total(
  IN p_atm_id VARCHAR(20),
  IN p_current_version INT,
  IN p_new_recorded_total BIGINT,
  OUT p_result INT,
  OUT p_message VARCHAR(255),
  OUT p_new_version INT
)
BEGIN
  DECLARE v_rows_affected INT;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    SET p_result = 2;
    SET p_message = 'Error: Database error during update';
    SET p_new_version = 0;
  END;
  
  -- Validate amount
  IF validate_cash_amount(p_new_recorded_total) = 0 THEN
    SET p_result = 2;
    SET p_message = 'Error: Invalid cash amount';
    SET p_new_version = 0;
  ELSE
    -- Optimistic lock: only update if version matches
    UPDATE atm_cash_inventory
    SET total_cash_value = p_new_recorded_total,
        version = version + 1,
        last_updated = CURRENT_TIMESTAMP(6)
    WHERE atm_id = p_atm_id AND version = p_current_version;
    
    SET v_rows_affected = ROW_COUNT();
    
    IF v_rows_affected = 0 THEN
      -- Version mismatch - concurrent update detected
      SELECT version INTO p_new_version
      FROM atm_cash_inventory
      WHERE atm_id = p_atm_id;
      
      SET p_result = 1;
      SET p_message = 'Error: Optimistic lock failed - version mismatch. App must retry.';
    ELSE
      -- Success
      SELECT version INTO p_new_version
      FROM atm_cash_inventory
      WHERE atm_id = p_atm_id;
      
      SET p_result = 0;
      SET p_message = 'Success: Recorded total updated (app-decided resolution)';
    END IF;
  END IF;
END$$
DELIMITER ;

-- ============================================================================
-- PROCEDURE: usp_get_cash_inventory
-- PURPOSE: Retrieve cash inventory details with status
-- PARAMS: p_atm_id - ATM identifier
-- RETURNS: Inventory record with status information
-- ============================================================================
DELIMITER $$
CREATE PROCEDURE usp_get_cash_inventory(
  IN p_atm_id VARCHAR(20)
)
BEGIN
  SELECT 
    atm_id,
    total_cash_value,
    version,
    last_updated,
    created_at,
    updated_at,
    calculate_cassette_total_cash(atm_id) as calculated_from_cassettes,
    (SELECT COUNT(*) FROM atm_cassette WHERE atm_id = p_atm_id AND is_active = TRUE) as active_cassette_count
  FROM atm_cash_inventory
  WHERE atm_id = p_atm_id;
END$$
DELIMITER ;


-- ============================================================================
-- TRIGGERS - APPEND-ONLY AUDIT LOG ONLY
-- NOTE: NO AUTO-CORRECTIONS. Database is read-only for cash_inventory total.
-- All updates come from application after ATM Server validates state.
-- ============================================================================

-- ============================================================================
-- TRIGGER: trg_atm_cash_inventory_before_insert
-- PURPOSE: Validate data before inserting new ATM cash inventory record
-- ============================================================================
DELIMITER $$
CREATE TRIGGER trg_atm_cash_inventory_before_insert
BEFORE INSERT ON atm_cash_inventory
FOR EACH ROW
BEGIN
  -- Initialize timestamps if not provided
  IF NEW.created_at IS NULL THEN
    SET NEW.created_at = CURRENT_TIMESTAMP(6);
  END IF;
  
  IF NEW.updated_at IS NULL THEN
    SET NEW.updated_at = CURRENT_TIMESTAMP(6);
  END IF;
  
  IF NEW.last_updated IS NULL THEN
    SET NEW.last_updated = CURRENT_TIMESTAMP(6);
  END IF;
  
  -- Initialize version if not provided
  IF NEW.version IS NULL THEN
    SET NEW.version = 1;
  END IF;
  
  -- Initialize total_cash_value if not provided
  IF NEW.total_cash_value IS NULL THEN
    SET NEW.total_cash_value = 0;
  END IF;
  
  -- Validate cash amount
  IF NEW.total_cash_value < 0 OR NEW.total_cash_value > 10000000000 THEN
    SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Invalid cash amount: must be between 0 and 10000000000';
  END IF;
END$$
DELIMITER ;

-- ============================================================================
-- TRIGGER: trg_atm_cash_inventory_before_update
-- PURPOSE: Auto-update timestamps and validate data on update
-- NOTE: This trigger does NOT auto-correct inventory.
--       Optimistic lock failures are app responsibility.
-- ============================================================================
DELIMITER $$
CREATE TRIGGER trg_atm_cash_inventory_before_update
BEFORE UPDATE ON atm_cash_inventory
FOR EACH ROW
BEGIN
  -- Auto-update the updated_at timestamp
  SET NEW.updated_at = CURRENT_TIMESTAMP(6);
  
  -- Auto-update last_updated when total_cash_value changes
  IF NEW.total_cash_value != OLD.total_cash_value THEN
    SET NEW.last_updated = CURRENT_TIMESTAMP(6);
  END IF;
  
  -- Prevent modification of created_at
  SET NEW.created_at = OLD.created_at;
  
  -- Validate cash amount
  IF NEW.total_cash_value < 0 OR NEW.total_cash_value > 10000000000 THEN
    SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Invalid cash amount: must be between 0 and 10000000000';
  END IF;
  
  -- Prevent version from decreasing (for optimistic locking)
  IF NEW.version < OLD.version THEN
    SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Version number cannot decrease';
  END IF;
END$$
DELIMITER ;


-- ============================================================================
-- TRIGGER: trg_atm_cassette_before_update
-- PURPOSE: Validate cassette update only - do NOT modify parent inventory
-- NOTE: Application decides when/if to sync parent after cassette changes
-- ============================================================================
DELIMITER $$
CREATE TRIGGER trg_atm_cassette_before_update
BEFORE UPDATE ON atm_cassette
FOR EACH ROW
BEGIN
  -- Update timestamps
  SET NEW.updated_at = CURRENT_TIMESTAMP(6);
  SET NEW.created_at = OLD.created_at;
  
  -- Validate note count doesn't exceed capacity
  IF NEW.note_count > NEW.max_capacity THEN
    SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Note count cannot exceed cassette capacity';
  END IF;
  
  -- NOTE: Do NOT update parent atm_cash_inventory here
  -- Application calls usp_sync_inventory_from_cassettes after validating
  -- cassette change is complete
END$$
DELIMITER ;
