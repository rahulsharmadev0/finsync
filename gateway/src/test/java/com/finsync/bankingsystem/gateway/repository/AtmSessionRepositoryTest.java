package com.finsync.bankingsystem.gateway.repository;

import com.finsync.bankingsystem.gateway.domain.model.AtmSession;
import com.finsync.bankingsystem.gateway.domain.repository.AtmSessionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AtmSessionRepositoryTest {

    private RedisTemplate<String, String> redisTemplate;
    private ValueOperations<String, String> valueOps;
    private AtmSessionRepository repository;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
    //noinspection unchecked
    redisTemplate = (RedisTemplate<String, String>) mock(RedisTemplate.class);
    //noinspection unchecked
    valueOps = (ValueOperations<String, String>) mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        repository = new AtmSessionRepository(redisTemplate);

        objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    @Test
    void updateLastAccessTime_refreshesExpiresAtAndWritesWithSessionTTL() throws Exception {
        AtmSession session = AtmSession.builder()
            .sessionId("sess-123")
            .atmId("ATM-1")
            .cardNumber("411111******1111")
            .accountId("acct-1")
            .customerId("cust-1")
            .createdAt(LocalDateTime.now().minusMinutes(5))
            .lastAccessTime(LocalDateTime.now().minusMinutes(5))
            .expiresAt(LocalDateTime.now().minusMinutes(2))
            .expiresInSeconds(180)
            .build();

        repository.updateLastAccessTime(session);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> valueCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Duration> ttlCaptor = ArgumentCaptor.forClass(Duration.class);

        verify(valueOps, times(1)).set(keyCaptor.capture(), valueCaptor.capture(), ttlCaptor.capture());

        String key = keyCaptor.getValue();
        assertThat(key).isEqualTo("atm:session:" + session.getSessionId());

        Duration ttl = ttlCaptor.getValue();
        assertThat(ttl).isEqualTo(Duration.ofSeconds(session.getExpiresInSeconds()));

        String json = valueCaptor.getValue();
        AtmSession written = objectMapper.readValue(json, AtmSession.class);

        // expiresAt should be approximately now + expiresInSeconds
        LocalDateTime expected = LocalDateTime.now().plusSeconds(session.getExpiresInSeconds());
        // Allow small clock drift: check written.expiresAt is after now and within 5 seconds of expected
        assertThat(written.getExpiresAt()).isAfter(LocalDateTime.now().minusSeconds(1));
        assertThat(written.getExpiresAt()).isBefore(expected.plusSeconds(5));
        assertThat(written.getLastAccessTime()).isAfter(LocalDateTime.now().minusSeconds(1));
    }
}
