package com.finsync.bankingsystem.gateway.core.exception;

import org.springframework.http.HttpStatus;

/**
 * Base interface for all API exceptions in the banking system.
 * Implementing enums can define specific error cases with appropriate HTTP
 * status codes.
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

    /**
     * Convert this enum constant to a RuntimeException.
     */
    default RuntimeException toException() {
        return Wrapper.of(this);
    }

    /**
     * Convert this enum constant to a RuntimeException with custom message.
     */
    default RuntimeException toException(String customMessage) {
        return Wrapper.of(this, customMessage);
    }

    /**
     * Convert this enum constant to a RuntimeException with custom message and
     * cause.
     */
    default RuntimeException toException(String customMessage, Throwable cause) {
        return Wrapper.of(this, customMessage, cause);
    }

    /**
     * Generic exception wrapper for any ApiException enum.
     * Eliminates need for nested exception classes.
     */
    class Wrapper extends RuntimeException {
        private final ApiException apiException;

        private Wrapper(ApiException apiException) {
            super(apiException.getMessage());
            this.apiException = apiException;
        }

        private Wrapper(ApiException apiException, String customMessage) {
            super(customMessage);
            this.apiException = apiException;
        }

        private Wrapper(ApiException apiException, String customMessage, Throwable cause) {
            super(customMessage, cause);
            this.apiException = apiException;
        }

        public ApiException getApiException() {
            return apiException;
        }

        public static Wrapper of(ApiException exception) {
            return new Wrapper(exception);
        }

        public static Wrapper of(ApiException exception, String message) {
            return new Wrapper(exception, message);
        }

        public static Wrapper of(ApiException exception, String message, Throwable cause) {
            return new Wrapper(exception, message, cause);
        }
    }
}
