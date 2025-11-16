package com.finsync.bankingsystem.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

public class AuthInitDto {

    /**
     * Request DTO for ATM authentication initialization.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuthInitRequest {
        private String atmId;
        private String cardNumber;
        private String expiry;
        private String cvvHash; // SHA-256 hash of CVV
    }

    /**
     * Response DTO for ATM authentication initialization.
     * Returns masked card and account information.
     * NEW FLOW: Now includes session_token and expiry timestamp
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuthInitResponse {
        // NEW: Session management fields
        private String sessionToken;           // Session token for subsequent operations
        private Long sessionExpiresAt;         // Unix timestamp (milliseconds)
        
        // Card holder information
        private String cardHolderName;
        
        // Account information
        private String accountType;            // SAVINGS, CURRENT, etc.
        private String accountNumber;
        
        // Card information
        private String cardType;               // CREDIT, DEBIT
        private String cardStatus;             // ACTIVE, BLOCKED, etc.
        private String maskedCardNumber;       // e.g., "411111******1111"
        private String expiryDate;             // MM/yyyy format
        
        // Status
        private String status;                 // APPROVED, DECLINED, etc.
    }
}
