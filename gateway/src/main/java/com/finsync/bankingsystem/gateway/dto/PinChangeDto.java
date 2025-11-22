package com.finsync.bankingsystem.gateway.dto;

import com.finsync.bankingsystem.gateway.validation.Valids;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

public class PinChangeDto {

    /**
     * Request DTO for PIN change.
     * NEW FLOW: Uses encrypted PINs instead of plain text
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PinChangeRequestDto {

        @NotBlank(message = "Session token is required")
        @Pattern(regexp = "^[A-Za-z0-9_-]{20,50}$", message = "Invalid session token format")
        private String sessionToken;

        @NotBlank(message = "ATM ID is required")
        @Valids.AtmId
        private String atmId;

        @Valids.EncryptedPin
        private String encryptedOldPin; // Changed from oldPin to encryptedOldPin

        @Valids.EncryptedPin
        private String encryptedNewPin; // Changed from newPin to encryptedNewPin
    }

    /**
     * Response DTO for PIN change.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PinChangeResponseDto {
        private String status;
        private String message;
    }
}
