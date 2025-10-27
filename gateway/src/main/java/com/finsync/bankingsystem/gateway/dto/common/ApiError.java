package com.finsync.bankingsystem.gateway.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Standardized error representation for API responses.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiError {
    
    /**
     * HTTP status code.
     */
    private int code;
    
    /**
     * Error status/category (e.g., "VALIDATION_ERROR", "NOT_FOUND", "UNAUTHORIZED").
     */
    private String status;
    
    /**
     * Human-readable error message.
     */
    private String message;
    
    /**
     * Additional error details (field-level errors, debug info, etc.).
     */
    private Map<String, Object> details;
    
    /**
     * Whether the request can be retried.
     */
    @Builder.Default
    private boolean retryable = false;
    
    /**
     * Support contact information for critical errors.
     */
    private String supportContact;
}
