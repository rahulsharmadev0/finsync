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
        private String cvv;
    }

    /**
     * Response DTO for ATM authentication initialization.
     * Returns masked card and account information.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuthInitResponse {
        private String cardHolderName;
        private String accountType;
        private String accountNumber;
        private String cardNumber; // Masked
        private String expiryDate;
        private String cardStatus;
        private String cardType;
        private String status;
    }
}
