package com.finsync.bankingsystem.gateway.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Metadata for API responses containing request tracking and pagination information.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MetaData {
    
    /**
     * Unique identifier for request tracking and debugging.
     */
    private String requestId;
    
    /**
     * Timestamp when the response was generated.
     */
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
    
    /**
     * Token for fetching the next page of results (for paginated responses).
     */
    private String nextPageToken;
    
    /**
     * API version.
     */
    @Builder.Default
    private String version = "v1";
    
    /**
     * Current page number (for paginated responses).
     */
    private Integer page;
    
    /**
     * Page size (for paginated responses).
     */
    private Integer pageSize;
    
    /**
     * Total number of records available.
     */
    private Long totalRecords;
    
    /**
     * Total number of pages.
     */
    private Integer totalPages;
}
