package com.finsync.bankingsystem.gateway.dto;

import com.finsync.bankingsystem.gateway.validation.Valids;
import com.finsync.bankingsystem.gateway.validation.ValidTransactionAmount;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

public class WithdrawDto {

    /**
     * Request DTO for cash withdrawal.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WithdrawRequestDto {
        
        @NotBlank(message = "Session token is required")
        @Pattern(regexp = "^[A-Za-z0-9_-]{20,50}$", message = "Invalid session token format")
        private String sessionToken;
        
        @NotBlank(message = "ATM ID is required")
        @Valids.AtmId
        private String atmId;
        
        @ValidTransactionAmount(min = 100.0, max = 50000.0, message = "Withdrawal amount must be between ₹100 and ₹50,000")
        private BigDecimal amount;
        
        @NotBlank(message = "Encrypted PIN is required")
        @Pattern(regexp = "(^\\d{4}$)|(^[A-Fa-f0-9]{64,256}$)", message = "Encrypted PIN must be either a 4-digit PIN (testing) or a 64-256 hex string")
        private String encryptedPin;
    }

    /**
     * Response DTO for cash withdrawal.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WithdrawResponseDto {
        private String transactionId;
        private String status;
        private BigDecimal amount;
        private BigDecimal balanceAfter;
        private String message;
    }
}
