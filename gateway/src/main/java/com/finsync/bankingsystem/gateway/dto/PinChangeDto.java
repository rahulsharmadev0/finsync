package com.finsync.bankingsystem.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

public class PinChangeDto {

    /**
     * Request DTO for PIN change.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PinChangeRequest {
        private String sessionToken;
        private String atmId;
        private String oldPin;
        private String newPin;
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
