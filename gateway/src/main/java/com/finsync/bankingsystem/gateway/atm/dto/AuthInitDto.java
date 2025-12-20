package com.finsync.bankingsystem.gateway.atm.dto;

import com.finsync.bankingsystem.gateway.core.validation.Valids;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
    public static class AuthInitRequestDto {
        
        @NotBlank(message = "ATM ID is required")
        @Valids.AtmId
        private String atmId;
        
        @NotBlank(message = "Card number is required")
        @Pattern(regexp = "^[0-9]{13,19}$", message = "Invalid card number format")
        private String cardNumber;
        
        @NotBlank(message = "Expiry date is required")
        @Pattern(regexp = "^(0[1-9]|1[0-2])/[0-9]{4}$", message = "Expiry must be in MM/yyyy format")
        private String expiry;
        
        @NotBlank(message = "CVV hash is required")
        @Size(min = 64, max = 64, message = "CVV hash must be exactly 64 characters (SHA-256)")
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
    public static class AuthInitResponseDto {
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
