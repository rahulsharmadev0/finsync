package com.finsync.bankingsystem.gateway.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Idempotency record stored in Redis to prevent duplicate transactions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IdempotencyRecord {
    
    private String idempotencyKey;
    private String atmId;
    private String sessionId;
    private String transactionId;
    private String status;
    private String response;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
}
