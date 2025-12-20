package com.finsync.bankingsystem.gateway.atm.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

public class PinVerificationDto {

    /**
     * Request DTO for PIN verification.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PinVerificationRequestDto {
        private String atmId;
        private String cardNumber;
        private String pin;
    }

    /**
     * Response DTO for successful PIN verification.
     * Creates an ATM session.
     */
    public record PinVerificationResponseDto(String sessionId, Integer expiresIn, String accountId) {
    }
}
