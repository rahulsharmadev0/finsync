package com.finsync.bankingsystem.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

public class DepositDto {

    /**
     * Request DTO for cash deposit.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DepositRequest {
        private String sessionToken;
        private String atmId;
        private BigDecimal amount;
        private String encryptedPin;
    }

    /**
     * Response DTO for cash deposit.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DepositResponse {
        private String transactionId;
        private String status;
        private BigDecimal amount;
        private BigDecimal balanceAfter;
        private String message;
    }
}
