package com.finsync.bankingsystem.gateway.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * ATM Session model for Redis storage.
 * Represents an active ATM session after successful PIN authentication.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AtmSession {
    
    private String sessionId;
    private String atmId;
    private String cardNumber;
    private String accountId;
    private String customerId;
    private String tlsSessionId;
    private String deviceCertThumbprint;
    private LocalDateTime createdAt;
    private LocalDateTime lastAccessTime;
    private LocalDateTime expiresAt;
    private Integer expiresInSeconds;
    
    /**
     * Check if session is still valid
     */
    public boolean isValid() {
        return LocalDateTime.now().isBefore(expiresAt);
    }
}
