package com.finsync.bankingsystem.gateway.exception;

import org.springframework.http.HttpStatus;

/**
 * Base interface for all API exceptions in the banking system.
 * Implementing enums can define specific error cases with appropriate HTTP status codes.
 */
public interface ApiException {
    
    /**
     * Get the HTTP status code for this exception.
     */
    HttpStatus getHttpStatus();
    
    /**
     * Get the error message.
     */
    String getMessage();
    
    /**
     * Get the numeric error code (typically the HTTP status value).
     */
    int getCode();
    
    /**
     * Get the error status/category name (defaults to enum name).
     */
    default String getStatus() {
        return this.toString();
    }
    
    /**
     * Whether this error is retryable.
     */
    default boolean isRetryable() {
        return getHttpStatus().is5xxServerError();
    }
}
