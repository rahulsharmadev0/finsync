CREATE TABLE account (
  account_id VARCHAR(50) PRIMARY KEY,
  balance DECIMAL(15,2) DEFAULT 0.00,
  hold_amount DECIMAL(15,2) DEFAULT 0.00,
  updated_at TIMESTAMP
);
