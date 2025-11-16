package com.finsync.bankingsystem.gateway.dto;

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
    public static class PinChangeRequest {
        private String sessionToken;
        private String atmId;
        private String encryptedOldPin;  // Changed from oldPin to encryptedOldPin
        private String encryptedNewPin;  // Changed from newPin to encryptedNewPin
    }

    /**
     * Response DTO for PIN change.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PinChangeResponse {
        private String status;
        private String message;
    }
}
