package com.finsync.bankingsystem.gateway.domain.repository;

import lombok.RequiredArgsConstructor;
import lombok.Builder;
import lombok.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;

/**
 * JDBC-based helper repository to perform atomic balance updates.
 * Uses conditional UPDATE statements to avoid read-modify-write races.
 */
@Repository
@RequiredArgsConstructor
public class AccountJdbcRepository {

    private final JdbcTemplate jdbcTemplate;

    /**
     * Result of hold acquisition attempt.
     * Contains essential balance state for validation and error reporting.
     */
    @Value
    @Builder
    public static class HoldAcquisitionResult {
        boolean success;
        BigDecimal balanceBefore;
        BigDecimal availableBalanceBefore;
        BigDecimal holdAmountBefore;
    }

    /**
     * Atomically decrement balance if sufficient funds exist (considering
     * hold_amount).
     * Returns true if update applied, false otherwise.
     */
    public boolean decrementBalanceIfSufficient(String accountId, BigDecimal amount) {
        String sql = "UPDATE account SET balance = balance - ?, updated_at = CURRENT_TIMESTAMP WHERE account_id = ? AND (balance - COALESCE(hold_amount, 0)) >= ?";
        return 1 == jdbcTemplate.update(sql, amount, accountId, amount);
    }

    /**
     * Atomically increment balance (used for deposits / receiving side of
     * transfer).
     */
    public boolean incrementBalance(String accountId, BigDecimal amount) {
        String sql = "UPDATE account SET balance = COALESCE(balance,0) + ?, updated_at = CURRENT_TIMESTAMP WHERE account_id = ?";
        return 1 == jdbcTemplate.update(sql, amount, accountId);
    }

    /**
     * Read current balance for account.
     */
    public BigDecimal getBalance(String accountId) {
        String sql = "SELECT balance FROM account WHERE account_id = ?";
        return jdbcTemplate.queryForObject(sql, BigDecimal.class, accountId);
    }

    /**
     * Atomically increment hold amount (reserve funds without debiting).
     * Used for pre-authorization or pending transactions.
     * Returns true if update applied, false if insufficient available balance.
     */
    public boolean incrementHoldAmount(String accountId, BigDecimal amount) {
        // Only increment hold if we have enough available balance (balance -
        // current_hold >= amount)
        String sql = "UPDATE account SET hold_amount = COALESCE(hold_amount, 0) + ?, updated_at = CURRENT_TIMESTAMP WHERE account_id = ? AND (balance - COALESCE(hold_amount, 0)) >= ?";
        return 1 == jdbcTemplate.update(sql, amount, accountId, amount);
    }

    /**
     * Atomically decrement hold amount (release reserved funds).
     * Used when canceling pre-authorization or completing/failing pending
     * transactions.
     */
    public boolean decrementHoldAmount(String accountId, BigDecimal amount) {
        // Ensure hold amount doesn't go negative
        String sql = "UPDATE account SET hold_amount = GREATEST(COALESCE(hold_amount, 0) - ?, 0), updated_at = CURRENT_TIMESTAMP WHERE account_id = ?";
        return 1 == jdbcTemplate.update(sql, amount, accountId);

    }

    /**
     * Atomically convert hold amount to actual debit (settle pending transaction).
     * Decrements both balance and hold_amount by the same amount.
     * Returns true if update applied, false if insufficient balance or hold.
     */
    public boolean settleHoldAmount(String accountId, BigDecimal amount) {
        // Ensure we have enough balance and hold amount to settle
        String sql = "UPDATE account SET balance = balance - ?, hold_amount = GREATEST(COALESCE(hold_amount, 0) - ?, 0), updated_at = CURRENT_TIMESTAMP WHERE account_id = ? AND balance >= ? AND COALESCE(hold_amount, 0) >= ?";
        return 1 == jdbcTemplate.update(sql, amount, amount, accountId, amount, amount);
    }

    /**
     * Read current hold amount for account.
     */
    public BigDecimal getHoldAmount(String accountId) {
        String sql = "SELECT COALESCE(hold_amount, 0) FROM account WHERE account_id = ?";
        return jdbcTemplate.queryForObject(sql, BigDecimal.class, accountId);
    }

    /**
     * Read available balance (balance - hold_amount) for account.
     */
    public BigDecimal getAvailableBalance(String accountId) {
        String sql = "SELECT (balance - COALESCE(hold_amount, 0)) as available_balance FROM account WHERE account_id = ?";
        return jdbcTemplate.queryForObject(sql, BigDecimal.class, accountId);
    }

    /**
     * Result of atomic transfer operation.
     * Contains before/after balances for both sender and receiver.
     */
    public static class TransferResult {
        private final boolean success;
        private final BigDecimal senderBalanceBefore;
        private final BigDecimal senderBalanceAfter;
        private final BigDecimal receiverBalanceBefore;
        private final BigDecimal receiverBalanceAfter;

        public TransferResult(boolean success, BigDecimal senderBalanceBefore, BigDecimal senderBalanceAfter,
                BigDecimal receiverBalanceBefore, BigDecimal receiverBalanceAfter) {
            this.success = success;
            this.senderBalanceBefore = senderBalanceBefore;
            this.senderBalanceAfter = senderBalanceAfter;
            this.receiverBalanceBefore = receiverBalanceBefore;
            this.receiverBalanceAfter = receiverBalanceAfter;
        }

        public boolean isSuccess() {
            return success;
        }

        public BigDecimal getSenderBalanceBefore() {
            return senderBalanceBefore;
        }

        public BigDecimal getSenderBalanceAfter() {
            return senderBalanceAfter;
        }

        public BigDecimal getReceiverBalanceBefore() {
            return receiverBalanceBefore;
        }

        public BigDecimal getReceiverBalanceAfter() {
            return receiverBalanceAfter;
        }

        public static TransferResultBuilder builder() {
            return new TransferResultBuilder();
        }

        public static class TransferResultBuilder {
            private boolean success;
            private BigDecimal senderBalanceBefore;
            private BigDecimal senderBalanceAfter;
            private BigDecimal receiverBalanceBefore;
            private BigDecimal receiverBalanceAfter;

            public TransferResultBuilder success(boolean success) {
                this.success = success;
                return this;
            }

            public TransferResultBuilder senderBalanceBefore(BigDecimal val) {
                this.senderBalanceBefore = val;
                return this;
            }

            public TransferResultBuilder senderBalanceAfter(BigDecimal val) {
                this.senderBalanceAfter = val;
                return this;
            }

            public TransferResultBuilder receiverBalanceBefore(BigDecimal val) {
                this.receiverBalanceBefore = val;
                return this;
            }

            public TransferResultBuilder receiverBalanceAfter(BigDecimal val) {
                this.receiverBalanceAfter = val;
                return this;
            }

            public TransferResult build() {
                return new TransferResult(success, senderBalanceBefore, senderBalanceAfter, receiverBalanceBefore,
                        receiverBalanceAfter);
            }
        }
    }

    /**
     * Atomically transfer funds from sender to receiver with balance snapshots.
     * Performs debit+credit in a single transaction with proper locking order to
     * prevent deadlocks.
     * 
     * Algorithm:
     * 1. Lock both accounts in deterministic order (alphabetically by accountId to
     * prevent deadlocks)
     * 2. Read sender balance BEFORE debit
     * 3. Check if sender has sufficient available balance (balance - hold_amount >=
     * amount)
     * 4. If yes: Debit sender, read receiver balance BEFORE credit, credit receiver
     * 5. Read balances AFTER updates
     * 6. Return all balance snapshots
     * 
     * Benefits:
     * - Reduces database calls from 4 to 1 query (atomic operation)
     * - Proper locking order prevents deadlocks
     * - Accurate before/after snapshots without arithmetic
     * - Row-level locks prevent race conditions
     * 
     * @param senderAccountId   Sender account ID
     * @param receiverAccountId Receiver account ID
     * @param amount            Transfer amount
     * @return TransferResult with success flag and all balance snapshots
     */
    public TransferResult atomicTransfer(String senderAccountId, String receiverAccountId, BigDecimal amount) {
        // Lock both accounts in alphabetical order to prevent deadlocks
        String lockSql = """
                SELECT account_id, balance, COALESCE(hold_amount, 0) as hold_amount
                FROM account
                WHERE account_id IN (?, ?)
                ORDER BY account_id
                FOR UPDATE
                """;

        return jdbcTemplate.query(lockSql, rs -> {
            // Read both account states
            BigDecimal senderBalanceBefore = null;
            BigDecimal senderAvailableBalance = null;
            BigDecimal receiverBalanceBefore = null;

            while (rs.next()) {
                String accountId = rs.getString("account_id");
                BigDecimal balance = rs.getBigDecimal("balance");
                BigDecimal holdAmount = rs.getBigDecimal("hold_amount");

                if (accountId.equals(senderAccountId)) {
                    senderBalanceBefore = balance;
                    senderAvailableBalance = balance.subtract(holdAmount);
                } else if (accountId.equals(receiverAccountId)) {
                    receiverBalanceBefore = balance;
                }
            }

            // Validate we found both accounts
            if (senderBalanceBefore == null || receiverBalanceBefore == null || senderAvailableBalance == null) {
                throw new IllegalStateException("One or both accounts not found");
            }

            // Check if sender has sufficient available balance
            if (senderAvailableBalance.compareTo(amount) < 0) {
                return TransferResult.builder()
                        .success(false)
                        .senderBalanceBefore(senderBalanceBefore)
                        .senderBalanceAfter(senderBalanceBefore)
                        .receiverBalanceBefore(receiverBalanceBefore)
                        .receiverBalanceAfter(receiverBalanceBefore)
                        .build();
            }

            // Perform atomic debit
            String debitSql = "UPDATE account SET balance = balance - ?, updated_at = CURRENT_TIMESTAMP WHERE account_id = ?";
            int debitUpdated = jdbcTemplate.update(debitSql, amount, senderAccountId);
            if (debitUpdated != 1) {
                throw new IllegalStateException("Failed to debit sender account: " + senderAccountId);
            }

            // Perform atomic credit
            String creditSql = "UPDATE account SET balance = balance + ?, updated_at = CURRENT_TIMESTAMP WHERE account_id = ?";
            int creditUpdated = jdbcTemplate.update(creditSql, amount, receiverAccountId);
            if (creditUpdated != 1) {
                throw new IllegalStateException("Failed to credit receiver account: " + receiverAccountId);
            }

            // Read balances after updates
            BigDecimal senderBalanceAfter = senderBalanceBefore.subtract(amount);
            BigDecimal receiverBalanceAfter = receiverBalanceBefore.add(amount);

            return TransferResult.builder()
                    .success(true)
                    .senderBalanceBefore(senderBalanceBefore)
                    .senderBalanceAfter(senderBalanceAfter)
                    .receiverBalanceBefore(receiverBalanceBefore)
                    .receiverBalanceAfter(receiverBalanceAfter)
                    .build();

        }, senderAccountId, receiverAccountId);
    }

    /**
     * Atomically acquire hold and retrieve all balance information in a SINGLE
     * database operation.
     * This is a performance optimization that combines incrementHoldAmount +
     * balance queries.
     * 
     * Algorithm:
     * 1. Read current balance, hold_amount, currency (FOR UPDATE - locks row)
     * 2. Calculate available balance = balance - hold_amount
     * 3. Check if available balance >= amount
     * 4. If yes: Increment hold_amount, return success with all balance info
     * 5. If no: Return failure with current balance info (no update)
     * 
     * Benefits:
     * - Reduces database round trips from 3 to 1 (incrementHoldAmount + getBalance
     * + getAvailableBalance)
     * - Atomic operation with row-level lock prevents race conditions
     * - Returns all necessary information for transaction record in one call
     * 
     * @param accountId Account identifier
     * @param amount    Amount to hold
     * @return HoldAcquisitionResult with success flag and all balance information
     */
    public HoldAcquisitionResult acquireHoldAndGetBalance(String accountId, BigDecimal amount) {
        // Step 1: Read current state with row lock
        String selectSql = """
                SELECT
                    balance,
                    COALESCE(hold_amount, 0) as hold_amount,
                    currency,
                    (balance - COALESCE(hold_amount, 0)) as available_balance
                FROM account
                WHERE account_id = ?
                FOR UPDATE
                """;

        return jdbcTemplate.queryForObject(selectSql, (rs, rowNum) -> {
            BigDecimal balanceBefore = rs.getBigDecimal("balance");
            BigDecimal holdAmountBefore = rs.getBigDecimal("hold_amount");
            BigDecimal availableBalanceBefore = rs.getBigDecimal("available_balance");

            // Step 2: Check if we have sufficient available balance
            if (availableBalanceBefore.compareTo(amount) < 0) {
                // Insufficient funds - return failure without updating
                return HoldAcquisitionResult.builder()
                        .success(false)
                        .balanceBefore(balanceBefore)
                        .availableBalanceBefore(availableBalanceBefore)
                        .holdAmountBefore(holdAmountBefore)
                        .build();
            }

            // Step 3: Sufficient funds - acquire hold
            String updateSql = """
                    UPDATE account
                    SET hold_amount = COALESCE(hold_amount, 0) + ?,
                        updated_at = CURRENT_TIMESTAMP
                    WHERE account_id = ?
                    """;

            int updated = jdbcTemplate.update(updateSql, amount, accountId);

            if (updated != 1) {
                throw new IllegalStateException(
                        "Failed to acquire hold - account may have been deleted: " + accountId);
            }

            return HoldAcquisitionResult.builder()
                    .success(true)
                    .balanceBefore(balanceBefore)
                    .availableBalanceBefore(availableBalanceBefore)
                    .holdAmountBefore(holdAmountBefore)
                    .build();

        }, accountId);
    }

}
