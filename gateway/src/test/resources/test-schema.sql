CREATE TABLE account (
  account_id VARCHAR(50) PRIMARY KEY,
  balance DECIMAL(15,2) DEFAULT 0.00,
  hold_amount DECIMAL(15,2) DEFAULT 0.00,
  updated_at TIMESTAMP
);

-- Idempotency Record Table (for testing)
CREATE TABLE idempotency_record (
    atm_id VARCHAR(50) NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    session_id VARCHAR(50),
    transaction_id VARCHAR(50),
    status VARCHAR(50) NOT NULL,
    response TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP,
    PRIMARY KEY (atm_id, idempotency_key)
);
