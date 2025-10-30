package com.finsync.bankingsystem.gateway.dto.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Generic paginated response wrapper.
 * 
 * Provides a strongly-typed container for paginated data with metadata.
 * Replaces the use of Map<String, Object> for better type safety.
 * 
 * @param <T> Type of the data items in the response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaginatedResponse<T> {
    
    /**
     * The list of items for the current page.
     */
    private List<T> data;
    
    /**
     * Total number of items across all pages.
     */
    private Long totalRecords;
    
    /**
     * Current page number (0-based).
     */
    private Integer page;
    
    /**
     * Number of items per page.
     */
    private Integer pageSize;
    
    /**
     * Total number of pages.
     */
    private Integer totalPages;
    
    /**
     * Whether there is a next page.
     */
    public boolean hasNext() {
        return page != null && totalPages != null && page < totalPages - 1;
    }
    
    /**
     * Whether there is a previous page.
     */
    public boolean hasPrevious() {
        return page != null && page > 0;
    }
    
    /**
     * Whether this is the first page.
     */
    public boolean isFirst() {
        return page != null && page == 0;
    }
    
    /**
     * Whether this is the last page.
     */
    public boolean isLast() {
        return page != null && totalPages != null && page == totalPages - 1;
    }
}
