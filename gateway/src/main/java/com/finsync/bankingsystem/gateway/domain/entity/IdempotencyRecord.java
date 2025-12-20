package com.finsync.bankingsystem.gateway.domain.entity;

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
    private IdempotencyRecordStatus status;
    private String response;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;



    public static enum IdempotencyRecordStatus{
        IN_PROGRESS,
        COMPLETED,
        FAILED;

        public boolean isFinal(){
            return this == COMPLETED || this == FAILED;
        }

        public boolean isInProgress(){
            return this == IN_PROGRESS;
        }

    }
}
