package com.finsync.bankingsystem.gateway.repository;

import com.finsync.bankingsystem.gateway.domain.entity.IdempotencyRecord;
import com.finsync.bankingsystem.gateway.domain.entity.IdempotencyRecord.IdempotencyRecordStatus;
import com.finsync.bankingsystem.gateway.domain.repository.IdempotencyRedisRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDateTime;
import java.time.Duration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

public class IdempotencyRepositoryTest {

    private RedisTemplate<String, String> redisTemplate;
    private ValueOperations<String, String> valueOps;
    private IdempotencyRedisRepository repo;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        redisTemplate = Mockito.mock(RedisTemplate.class);
        valueOps = Mockito.mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        repo = new IdempotencyRedisRepository(redisTemplate);
    }

    @Test
    void claimIfAbsent_success_when_setIfAbsent_true() {
        when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(Boolean.TRUE);

        IdempotencyRecord placeholder = IdempotencyRecord.builder()
            .idempotencyKey("key1")
            .atmId("ATM1")
            .sessionId("S1")
            .status(IdempotencyRecordStatus.IN_PROGRESS)
            .createdAt(LocalDateTime.now())
            .expiresAt(LocalDateTime.now().plusHours(24))
            .build();

        boolean claimed = repo.claimIfAbsent(placeholder);
        Assertions.assertTrue(claimed);
    }

    @Test
    void claimIfAbsent_fails_when_setIfAbsent_false() {
        when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(Boolean.FALSE);

        IdempotencyRecord placeholder = IdempotencyRecord.builder()
            .idempotencyKey("key2")
            .atmId("ATM1")
            .sessionId("S1")
            .status(IdempotencyRecordStatus.IN_PROGRESS)
            .createdAt(LocalDateTime.now())
            .expiresAt(LocalDateTime.now().plusHours(24))
            .build();

        boolean claimed = repo.claimIfAbsent(placeholder);
        Assertions.assertFalse(claimed);
    }
}
