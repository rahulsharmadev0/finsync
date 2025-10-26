package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.model.IdempotencyRecord;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.Optional;
import com.finsync.bankingsystem.gateway.domain.model.IdempotencyRecord;

/**
 * Redis-based repository for idempotency key management.
 * Prevents duplicate transaction processing.
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class IdempotencyRedisRepository {
    
    private static final String IDEMPOTENCY_KEY_PREFIX = "idempotency:";
    private static final Duration DEFAULT_TTL = Duration.ofHours(24); // 24 hours retention
    
    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper()
        .registerModule(new JavaTimeModule())
        .configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    
    /**
     * Save idempotency record to Redis
     */
    public void save(IdempotencyRecord record) {
        try {
            String key = IDEMPOTENCY_KEY_PREFIX + record.getAtmId() + ":" + record.getIdempotencyKey();
            String value = objectMapper.writeValueAsString(record);
            redisTemplate.opsForValue().set(key, value, DEFAULT_TTL);
            log.info("Idempotency record saved: key={}", record.getIdempotencyKey());
        } catch (JsonProcessingException e) {
            log.error("Error serializing idempotency record", e);
            throw new RuntimeException("Failed to save idempotency record", e);
        }
    }
    
    /**
     * Find idempotency record by ATM ID and key
     */
    public Optional<IdempotencyRecord> findByAtmIdAndKey(String atmId, String idempotencyKey) {
        try {
            String key = IDEMPOTENCY_KEY_PREFIX + atmId + ":" + idempotencyKey;
            String value = redisTemplate.opsForValue().get(key);
            
            if (value == null) {
                return Optional.empty();
            }
            
            IdempotencyRecord record = objectMapper.readValue(value, IdempotencyRecord.class);
            return Optional.of(record);
        } catch (JsonProcessingException e) {
            log.error("Error deserializing idempotency record", e);
            return Optional.empty();
        }
    }

    /**
     * Atomically claim an idempotency key with a placeholder record (e.g., IN_PROGRESS).
     * Returns true if the claim succeeded and the caller can proceed; false if key already exists.
     */
    public boolean claimIfAbsent(IdempotencyRecord placeholder) {
        try {
            String key = IDEMPOTENCY_KEY_PREFIX + placeholder.getAtmId() + ":" + placeholder.getIdempotencyKey();
            String value = objectMapper.writeValueAsString(placeholder);
            Boolean success = redisTemplate.opsForValue().setIfAbsent(key, value, DEFAULT_TTL);
            if (Boolean.TRUE.equals(success)) {
                log.info("Idempotency key claimed: key={}", placeholder.getIdempotencyKey());
                return true;
            }
            return false;
        } catch (JsonProcessingException e) {
            log.error("Error serializing idempotency placeholder", e);
            return false;
        }
    }
    
    /**
     * Check if idempotency key exists
     */
    public boolean exists(String atmId, String idempotencyKey) {
        String key = IDEMPOTENCY_KEY_PREFIX + atmId + ":" + idempotencyKey;
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }

    /**
     * Delete idempotency key (used to rollback placeholder claims when downstream failure occurs).
     */
    public void delete(String atmId, String idempotencyKey) {
        String key = IDEMPOTENCY_KEY_PREFIX + atmId + ":" + idempotencyKey;
        redisTemplate.delete(key);
        log.info("Idempotency key deleted: atmId={}, key={}", atmId, idempotencyKey);
    }
}
