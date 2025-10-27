package com.finsync.bankingsystem.gateway.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Standardized error response wrapper for API responses.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {
    
    /**
     * Error details.
     */
    private ApiError error;
    
    /**
     * Metadata about the response (request ID, timestamp, etc.).
     */
    private MetaData metadata;
    
    /**
     * Convenience method to create an error response.
     */
    public static ErrorResponse of(ApiError error) {
        return ErrorResponse.builder()
                .error(error)
                .metadata(MetaData.builder().build())
                .build();
    }
    
    /**
     * Convenience method to create an error response with request ID.
     */
    public static ErrorResponse of(ApiError error, String requestId) {
        return ErrorResponse.builder()
                .error(error)
                .metadata(MetaData.builder()
                        .requestId(requestId)
                        .build())
                .build();
    }
}
