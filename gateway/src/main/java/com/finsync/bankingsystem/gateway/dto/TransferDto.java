package com.finsync.bankingsystem.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

public class TransferDto {

    /**
     * Request DTO for fund transfer.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TransferRequest {
        private String sessionToken;
        private String atmId;
        private String toAccountNumber;
        private BigDecimal amount;
        private String remarks;
    }

    /**
     * Response DTO for fund transfer.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TransferResponse {
        private String transactionId;
        private String status;
        private BigDecimal amount;
        private String toAccountNumber;
        private BigDecimal balanceAfter;
        private String message;
    }
}
