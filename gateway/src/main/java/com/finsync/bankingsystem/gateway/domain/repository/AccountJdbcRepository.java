package com.finsync.bankingsystem.gateway.domain.repository;

import lombok.RequiredArgsConstructor;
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
     * Atomically decrement balance if sufficient funds exist (considering hold_amount).
     * Returns true if update applied, false otherwise.
     */
    public boolean decrementBalanceIfSufficient(String accountId, BigDecimal amount) {
        String sql = "UPDATE account SET balance = balance - ?, updated_at = CURRENT_TIMESTAMP WHERE account_id = ? AND (balance - COALESCE(hold_amount, 0)) >= ?";
        int updated = jdbcTemplate.update(sql, amount, accountId, amount);
        return updated == 1;
    }

    /**
     * Atomically increment balance (used for deposits / receiving side of transfer).
     */
    public void incrementBalance(String accountId, BigDecimal amount) {
        String sql = "UPDATE account SET balance = COALESCE(balance,0) + ?, updated_at = CURRENT_TIMESTAMP WHERE account_id = ?";
        jdbcTemplate.update(sql, amount, accountId);
    }

    /**
     * Read current balance for account.
     */
    public BigDecimal getBalance(String accountId) {
        String sql = "SELECT balance FROM account WHERE account_id = ?";
        return jdbcTemplate.queryForObject(sql, BigDecimal.class, accountId);
    }
}
