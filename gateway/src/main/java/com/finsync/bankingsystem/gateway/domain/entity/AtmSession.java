package com.finsync.bankingsystem.gateway.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * ATM Session model for Redis storage.
 * Represents an active ATM session after card insertion and varifyed by card
 * network.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AtmSession {
    private String sessionId;
    private String atmId;
    private String cardNumber;
    /**
     * Card expiry date as presented at authentication (format: MM/yyyy or similar).
     * Stored for convenience in the session so downstream services can access
     * the card metadata without additional DB lookups.
     */
    private String cardExpiryDate;
    /**
     * Placeholder to store encrypted CVV reference if absolutely required.
     * WARNING: Storing CVV in plaintext is PCI-sensitive and should be avoided.
     * If you must store a CVV-related value, persist only an encrypted token or
     * a vault/HSM reference here (never the raw CVV). The field name reflects
     * that the value should be stored encrypted.
     */
    private String cardCvvEncrypted;
    /**
     * If card validation was routed through the Card Network, this captures the
     * request identifier used for validation (useful for tracing / correlation).
     */
    private String validationRequestId;
    /**
     * Timestamp (epoch millis) when the card validation request was made.
     *
     * Note: removed by default in recent change requests to reduce session
     * payload size. Use Card Network tracing or DB audit logs when detailed
     * latency/audit data is required.
     */
    private String tlsSessionId;
    private String deviceCertThumbprint;

    /**
     * Indicates if this session is for an external card (not issued by this bank).
     * When true, transactions are routed through Card Network to the issuer bank.
     */
    @Builder.Default
    private Boolean isExternalCard = false;

    /**
     * Issuer bank ID for external cards.
     * Used to route transactions to the correct issuer bank via Card Network.
     */
    private String issuerBankId;

    private LocalDateTime createdAt;
    private LocalDateTime lastAccessTime;
    private LocalDateTime expiresAt;

    /**
     * Check if session is still valid
     */
    public boolean isValid() {
        return LocalDateTime.now().isBefore(expiresAt);
    }
}
