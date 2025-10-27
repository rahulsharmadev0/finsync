package com.finsync.bankingsystem.gateway.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Standardized success response wrapper for API responses.
 *
 * @param <T> Type of the response data
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SuccessResponse<T> {
    
    /**
     * The actual response data.
     */
    private T data;
    
    /**
     * Metadata about the response (request ID, timestamp, pagination, etc.).
     */
    private MetaData metadata;
    
    /**
     * Convenience method to create a success response with data.
     */
    public static <T> SuccessResponse<T> of(T data) {
        return SuccessResponse.<T>builder()
                .data(data)
                .metadata(MetaData.builder().build())
                .build();
    }
    
    /**
     * Convenience method to create a success response with data and request ID.
     */
    public static <T> SuccessResponse<T> of(T data, String requestId) {
        return SuccessResponse.<T>builder()
                .data(data)
                .metadata(MetaData.builder()
                        .requestId(requestId)
                        .build())
                .build();
    }
    
    /**
     * Convenience method to create a success response with data and metadata.
     */
    public static <T> SuccessResponse<T> of(T data, MetaData metadata) {
        return SuccessResponse.<T>builder()
                .data(data)
                .metadata(metadata)
                .build();
    }
}
