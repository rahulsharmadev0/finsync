package com.finsync.bankingsystem.gateway.repository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import com.finsync.bankingsystem.gateway.domain.repository.AccountJdbcRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class AccountJdbcRepositoryConcurrencyTest {

    private EmbeddedDatabase db;
    private JdbcTemplate jdbcTemplate;
    private AccountJdbcRepository repo;

    @BeforeEach
    void setUp() {
        db = new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .addScript("classpath:test-schema.sql")
                .build();

        jdbcTemplate = new JdbcTemplate(db);
        repo = new AccountJdbcRepository(jdbcTemplate);

        // insert a single account with balance 1000
        jdbcTemplate.update("INSERT INTO account(account_id, balance, hold_amount) VALUES (?,?,?)", "ACCT-1", new BigDecimal("1000.00"), new BigDecimal("0.00"));
    }

    @AfterEach
    void tearDown() {
        db.shutdown();
    }

    @Test
    void concurrentDecrement_shouldNotOverdraw() throws InterruptedException, ExecutionException {
        int threads = 10;
        BigDecimal withdrawAmount = new BigDecimal("200.00");

        ExecutorService svc = Executors.newFixedThreadPool(threads);
        List<Callable<Boolean>> tasks = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            tasks.add(() -> repo.decrementBalanceIfSufficient("ACCT-1", withdrawAmount));
        }

        List<Future<Boolean>> results = svc.invokeAll(tasks);

        int success = 0;
        for (Future<Boolean> f : results) {
            if (f.get()) success++;
        }

        // With balance 1000 and withdraw 200, at most 5 should succeed
        Assertions.assertEquals(5, success, "Exactly five withdrawals should succeed");

        BigDecimal finalBalance = repo.getBalance("ACCT-1");
        Assertions.assertEquals(new BigDecimal("0.00"), finalBalance.setScale(2), "Final balance should be 0.00");
        svc.shutdown();
    }
}
