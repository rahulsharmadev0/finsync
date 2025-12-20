package com.finsync.bankingsystem.gateway.repository;

import com.finsync.bankingsystem.gateway.domain.entity.IdempotencyRecord;
import com.finsync.bankingsystem.gateway.domain.entity.IdempotencyRecord.IdempotencyRecordStatus;
import com.finsync.bankingsystem.gateway.domain.repository.IdempotencyJdbcRepository;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class IdempotencyJdbcRepositoryTest {

    private IdempotencyJdbcRepository repo;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:idemp;DB_CLOSE_DELAY=-1;MODE=MySQL");
        ds.setUser("sa");
        ds.setPassword("");
        jdbc = new JdbcTemplate(ds);

        // create table
        jdbc.execute("CREATE TABLE idempotency_record (atm_id VARCHAR(50) NOT NULL, idempotency_key VARCHAR(255) NOT NULL, session_id VARCHAR(50), transaction_id VARCHAR(50), status VARCHAR(50) NOT NULL, response TEXT, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, expires_at TIMESTAMP, PRIMARY KEY (atm_id, idempotency_key))");

        repo = new IdempotencyJdbcRepository(jdbc);
    }

    @Test
    void insertPlaceholder_and_markSuccess_flow() {
        IdempotencyRecord r = IdempotencyRecord.builder()
            .atmId("ATM1")
            .idempotencyKey("key-123")
            .sessionId("s1")
            .status(IdempotencyRecordStatus.IN_PROGRESS)
            .createdAt(LocalDateTime.now())
            .expiresAt(LocalDateTime.now().plusHours(24))
            .build();

        boolean first = repo.insertPlaceholder(r);
        assertThat(first).isTrue();

        boolean second = repo.insertPlaceholder(r);
        assertThat(second).isFalse();

        repo.markSuccess("ATM1", "key-123", "TXN-1", "{\"ok\":true}\n", LocalDateTime.now().plusHours(24));

        var found = repo.findByAtmIdAndKey("ATM1", "key-123");
        assertThat(found).isPresent();
        assertThat(found.get().getTransactionId()).isEqualTo("TXN-1");
        assertThat(found.get().getStatus()).isEqualTo(IdempotencyRecordStatus.COMPLETED);
    }
}
