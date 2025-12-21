package com.finsync.bankingsystem.gateway.atm.dto;

import lombok.Builder;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.util.List;

public class MiniStatementDto {

    @Data
    @Builder
    public static class RequestDto {
        @NotBlank
        private String sessionToken;
        @NotBlank
        private String atmId;
        private String encryptedPin;
        private int daysAgo;
    }

    @Data
    @Builder
    public static class ResponseDto {
        private String requestId;
        private boolean success;
        private String message;
        private List<TransactionItemDto> transactions;
    }

    @Data
    @Builder
    public static class TransactionItemDto {
        private String date;
        private String narration;
        private String referenceNumber;
        private String transactionType; // DR / CR
        private BigDecimal amount;
        private BigDecimal balance;
    }
}
