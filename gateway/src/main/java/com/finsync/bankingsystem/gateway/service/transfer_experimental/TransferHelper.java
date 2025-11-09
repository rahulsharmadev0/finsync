package com.finsync.bankingsystem.gateway.service.transfer_experimental;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finsync.bankingsystem.gateway.domain.model.IdempotencyRecord;
import com.finsync.bankingsystem.gateway.domain.repository.IdempotencyJdbcRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Helper class with shared utility methods for transfer strategies.
 * 
 * Centralizes common operations like:
 * - Idempotency management
 * - Transaction ID generation
 * - PIN validation
 * - Response building
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TransferHelper {
    
    /**
     * Store idempotency record for completed transfer.
     */
    public void storeIdempotency(
            String atmId,
            String idempotencyKey,
            String sessionId,
            String txnId,
            Object response,
            IdempotencyJdbcRepository idempotencyRepo,
            ObjectMapper objectMapper) {
        
        try {
            String responseJson = objectMapper.writeValueAsString(response);
            
            boolean updated = idempotencyRepo.markSuccess(
                atmId, idempotencyKey, txnId, responseJson,
                LocalDateTime.now().plusHours(24));
            
            if (!updated) {
                log.warn("Failed to mark idempotency record as SUCCESS: atmId={}, key={}",
                        atmId, idempotencyKey);
            }
            
            // TODO: Publish to Redis after transaction commit (same as original code)
            
        } catch (Exception e) {
            log.error("Error storing idempotency record", e);
            // Don't throw - this is best-effort
        }
    }
}
