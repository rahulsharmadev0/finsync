package com.finsync.bankingsystem.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

public class SessionEndDto {

    /**
     * Request DTO for session end.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionEndRequest {
        private String sessionToken;
        private String atmId;
    }

    /**
     * Response DTO for session end.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionEndResponse {
        private String status;
        private String message;
    }
}
