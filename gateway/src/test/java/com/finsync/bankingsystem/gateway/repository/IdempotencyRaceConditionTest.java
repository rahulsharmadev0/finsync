package com.finsync.bankingsystem.gateway.repository;

import com.finsync.bankingsystem.gateway.domain.entity.IdempotencyRecord;
import com.finsync.bankingsystem.gateway.domain.entity.IdempotencyRecord.IdempotencyRecordStatus;
import com.finsync.bankingsystem.gateway.domain.repository.IdempotencyJdbcRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Test to verify that idempotency repository handles concurrent requests correctly
 * and prevents race conditions.
 */
public class IdempotencyRaceConditionTest {

    private EmbeddedDatabase db;
    private JdbcTemplate jdbcTemplate;
    private IdempotencyJdbcRepository repo;

    @BeforeEach
    void setUp() {
        db = new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .addScript("classpath:test-schema.sql")
                .build();

        jdbcTemplate = new JdbcTemplate(db);
        repo = new IdempotencyJdbcRepository(jdbcTemplate);
    }

    @AfterEach
    void tearDown() {
        db.shutdown();
    }

    @Test
    void concurrentInsertPlaceholder_onlyOneSucceeds() throws InterruptedException, ExecutionException {
        String atmId = "ATM-001";
        String idempotencyKey = "test-key-001";
        int threads = 10;

        ExecutorService svc = Executors.newFixedThreadPool(threads);
        List<Callable<Boolean>> tasks = new ArrayList<>();

        IdempotencyRecord placeholder = IdempotencyRecord.builder()
                .atmId(atmId)
                .idempotencyKey(idempotencyKey)
                .sessionId("SESSION-001")
                .status(IdempotencyRecordStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        // Submit 10 concurrent insert attempts
        for (int i = 0; i < threads; i++) {
            tasks.add(() -> repo.insertPlaceholder(placeholder));
        }

        List<Future<Boolean>> results = svc.invokeAll(tasks);

        // Count successful insertions
        int successCount = 0;
        for (Future<Boolean> f : results) {
            if (f.get()) {
                successCount++;
            }
        }

        // Exactly one should succeed
        Assertions.assertEquals(1, successCount, "Exactly one thread should successfully insert the placeholder");

        // Verify the record exists in DB
        Optional<IdempotencyRecord> record = repo.findByAtmIdAndKey(atmId, idempotencyKey);
        Assertions.assertTrue(record.isPresent(), "Idempotency record should exist in DB");
        Assertions.assertEquals("IN_PROGRESS", record.get().getStatus());

        svc.shutdown();
    }

    @Test
    void markSuccess_onlySucceedsWhenInProgress() {
        String atmId = "ATM-002";
        String idempotencyKey = "test-key-002";

        // Insert placeholder
        IdempotencyRecord placeholder = IdempotencyRecord.builder()
                .atmId(atmId)
                .idempotencyKey(idempotencyKey)
                .sessionId("SESSION-002")
                .status(IdempotencyRecordStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        boolean inserted = repo.insertPlaceholder(placeholder);
        Assertions.assertTrue(inserted);

        // Mark as success
        boolean marked = repo.markSuccess(atmId, idempotencyKey, "TXN-001", 
            "{\"status\":\"success\"}", LocalDateTime.now().plusHours(24));
        Assertions.assertTrue(marked, "First markSuccess should succeed");

        // Try to mark as success again - should fail because status is already SUCCESS
        boolean remarked = repo.markSuccess(atmId, idempotencyKey, "TXN-002", 
            "{\"status\":\"success\"}", LocalDateTime.now().plusHours(24));
        Assertions.assertFalse(remarked, "Second markSuccess should fail - record already SUCCESS");

        // Verify the record has the first transaction ID
        Optional<IdempotencyRecord> record = repo.findByAtmIdAndKey(atmId, idempotencyKey);
        Assertions.assertTrue(record.isPresent());
        Assertions.assertEquals("SUCCESS", record.get().getStatus());
        Assertions.assertEquals("TXN-001", record.get().getTransactionId());
    }

    @Test
    void concurrentMarkSuccess_onlyOneSucceeds() throws InterruptedException, ExecutionException {
        String atmId = "ATM-003";
        String idempotencyKey = "test-key-003";

        // Insert placeholder
        IdempotencyRecord placeholder = IdempotencyRecord.builder()
                .atmId(atmId)
                .idempotencyKey(idempotencyKey)
                .sessionId("SESSION-003")
                .status(IdempotencyRecordStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        boolean inserted = repo.insertPlaceholder(placeholder);
        Assertions.assertTrue(inserted);

        // Try to mark success concurrently with different transaction IDs
        int threads = 5;
        ExecutorService svc = Executors.newFixedThreadPool(threads);
        List<Callable<Boolean>> tasks = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final int txnNum = i;
            tasks.add(() -> repo.markSuccess(atmId, idempotencyKey, "TXN-" + txnNum, 
                "{\"txn\":" + txnNum + "}", LocalDateTime.now().plusHours(24)));
        }

        List<Future<Boolean>> results = svc.invokeAll(tasks);

        // Count successful marks
        int successCount = 0;
        for (Future<Boolean> f : results) {
            if (f.get()) {
                successCount++;
            }
        }

        // Exactly one should succeed
        Assertions.assertEquals(1, successCount, "Exactly one thread should successfully mark as SUCCESS");

        svc.shutdown();
    }

    @Test
    void findByAtmIdAndKeyForUpdate_preventsPhantomReads() throws InterruptedException {
        String atmId = "ATM-004";
        String idempotencyKey = "test-key-004";

        // Insert a record
        IdempotencyRecord placeholder = IdempotencyRecord.builder()
                .atmId(atmId)
                .idempotencyKey(idempotencyKey)
                .sessionId("SESSION-004")
                .status(IdempotencyRecordStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        repo.insertPlaceholder(placeholder);

        CountDownLatch latch1 = new CountDownLatch(1);
        CountDownLatch latch2 = new CountDownLatch(1);
        AtomicInteger updateAttempts = new AtomicInteger(0);

        // Thread 1: Acquire FOR UPDATE lock
        Thread t1 = new Thread(() -> {
            try {
                jdbcTemplate.execute("BEGIN");
                Optional<IdempotencyRecord> record = repo.findByAtmIdAndKeyForUpdate(atmId, idempotencyKey);
                Assertions.assertTrue(record.isPresent());
                
                latch1.countDown(); // Signal that lock is acquired
                latch2.await(); // Wait for thread 2 to attempt update
                
                Thread.sleep(100); // Hold lock a bit longer
                jdbcTemplate.execute("COMMIT");
            } catch (Exception e) {
                e.printStackTrace();
            }
        });

        // Thread 2: Try to update the same record
        Thread t2 = new Thread(() -> {
            try {
                latch1.await(); // Wait for thread 1 to acquire lock
                
                // This update should be blocked until thread 1 releases the lock
                long startTime = System.currentTimeMillis();
                repo.markSuccess(atmId, idempotencyKey, "TXN-UPDATE", 
                    "{\"updated\":true}", LocalDateTime.now().plusHours(24));
                long duration = System.currentTimeMillis() - startTime;
                
                updateAttempts.incrementAndGet();
                latch2.countDown();
                
                // Verify that the update was delayed (indicating lock was held)
                Assertions.assertTrue(duration > 50, "Update should have been delayed by the FOR UPDATE lock");
            } catch (Exception e) {
                e.printStackTrace();
            }
        });

        t1.start();
        t2.start();

        t1.join(5000);
        t2.join(5000);

        Assertions.assertEquals(1, updateAttempts.get(), "Update should have completed");
    }

    @Test
    void markFailed_allowsCleanup() {
        String atmId = "ATM-005";
        String idempotencyKey = "test-key-005";

        // Insert placeholder
        IdempotencyRecord placeholder = IdempotencyRecord.builder()
                .atmId(atmId)
                .idempotencyKey(idempotencyKey)
                .sessionId("SESSION-005")
                .status(IdempotencyRecordStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        repo.insertPlaceholder(placeholder);

        // Mark as failed
        repo.markFailed(atmId, idempotencyKey, "Test failure");

        // Verify status
        Optional<IdempotencyRecord> record = repo.findByAtmIdAndKey(atmId, idempotencyKey);
        Assertions.assertTrue(record.isPresent());
        Assertions.assertEquals(IdempotencyRecordStatus.FAILED, record.get().getStatus());
        Assertions.assertEquals("Test failure", record.get().getResponse());

        // Delete the failed record to allow retry
        repo.deleteByAtmIdAndKey(atmId, idempotencyKey);

        // Verify deleted
        Optional<IdempotencyRecord> deletedRecord = repo.findByAtmIdAndKey(atmId, idempotencyKey);
        Assertions.assertFalse(deletedRecord.isPresent(), "Record should be deleted");

        // Should be able to insert again
        boolean reinserted = repo.insertPlaceholder(placeholder);
        Assertions.assertTrue(reinserted, "Should be able to insert after deletion");
    }
}
