package com.finsync.bankingsystem.gateway.repository;

import com.finsync.bankingsystem.gateway.domain.model.AtmSession;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.Optional;

/**
 * Redis-based repository for ATM session management.
 * Uses Spring Data Redis with custom serialization.
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AtmSessionRepository {
    
    private static final String SESSION_KEY_PREFIX = "atm:session:";
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(3); // 3 minutes as per spec
    
    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    
    /**
     * Save ATM session to Redis with TTL
     */
    public void save(AtmSession session) {
        try {
            String key = SESSION_KEY_PREFIX + session.getSessionId();
            String value = objectMapper.writeValueAsString(session);
            redisTemplate.opsForValue().set(key, value, DEFAULT_TTL);
            log.info("Session saved: sessionId={}, atmId={}", session.getSessionId(), session.getAtmId());
        } catch (JsonProcessingException e) {
            log.error("Error serializing session", e);
            throw new RuntimeException("Failed to save session", e);
        }
    }
    
    /**
     * Find ATM session by session ID
     */
    public Optional<AtmSession> findBySessionId(String sessionId) {
        try {
            String key = SESSION_KEY_PREFIX + sessionId;
            String value = redisTemplate.opsForValue().get(key);
            
            if (value == null) {
                log.warn("Session not found: sessionId={}", sessionId);
                return Optional.empty();
            }
            
            AtmSession session = objectMapper.readValue(value, AtmSession.class);
            
            if (!session.isValid()) {
                log.warn("Session expired: sessionId={}", sessionId);
                delete(sessionId);
                return Optional.empty();
            }
            
            return Optional.of(session);
        } catch (JsonProcessingException e) {
            log.error("Error deserializing session", e);
            return Optional.empty();
        }
    }
    
    /**
     * Update session last access time
     */
    public void updateLastAccessTime(AtmSession session) {
        save(session); // Re-save with updated timestamp and refresh TTL
    }
    
    /**
     * Delete session from Redis
     */
    public void delete(String sessionId) {
        String key = SESSION_KEY_PREFIX + sessionId;
        redisTemplate.delete(key);
        log.info("Session deleted: sessionId={}", sessionId);
    }
    
    /**
     * Check if session exists
     */
    public boolean exists(String sessionId) {
        String key = SESSION_KEY_PREFIX + sessionId;
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }
}
