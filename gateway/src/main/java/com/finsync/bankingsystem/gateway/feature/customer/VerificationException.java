package com.finsync.bankingsystem.gateway.feature.customer;

import org.springframework.http.HttpStatus;

/**
 * Identity verification-specific exceptions.
 */
public enum VerificationException implements com.finsync.bankingsystem.gateway.core.exception.ApiException {

    // 404 Not Found
    VERIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "Verification record not found"),

    // 400 Bad Request
    VERIFICATION_ALREADY_PROCESSED(HttpStatus.BAD_REQUEST, "Verification has already been processed"),
    VERIFICATION_NOT_EXPIRED(HttpStatus.BAD_REQUEST, "Verification is still valid and does not need renewal"),
    INVALID_VERIFICATION_DATA(HttpStatus.BAD_REQUEST, "Invalid verification data provided"),

    // 409 Conflict
    VERIFICATION_ALREADY_EXISTS(HttpStatus.CONFLICT, "Active verification already exists for this entity and type"),

    // 500 Internal Server Error
    VERIFICATION_CREATION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to create verification record");

    private final HttpStatus status;
    private final String message;

    VerificationException(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    @Override
    public HttpStatus getHttpStatus() {
        return status;
    }

    @Override
    public String getMessage() {
        return message;
    }

    @Override
    public int getCode() {
        return status.value();
    }
    
    // ===== Nested RuntimeException Classes =====
    
    public static class VerificationNotFoundException extends RuntimeException {
        public VerificationNotFoundException() {
            super(VERIFICATION_NOT_FOUND.getMessage());
        }
        public VerificationNotFoundException(String customMessage) {
            super(customMessage);
        }
    }
    
    public static class VerificationAlreadyProcessedException extends RuntimeException {
        public VerificationAlreadyProcessedException() {
            super(VERIFICATION_ALREADY_PROCESSED.getMessage());
        }
        public VerificationAlreadyProcessedException(String customMessage) {
            super(customMessage);
        }
    }
    
    public static class VerificationNotExpiredException extends RuntimeException {
        public VerificationNotExpiredException() {
            super(VERIFICATION_NOT_EXPIRED.getMessage());
        }
    }
    
    public static class InvalidVerificationDataException extends RuntimeException {
        public InvalidVerificationDataException() {
            super(INVALID_VERIFICATION_DATA.getMessage());
        }
    }
    
    public static class VerificationAlreadyExistsException extends RuntimeException {
        public VerificationAlreadyExistsException() {
            super(VERIFICATION_ALREADY_EXISTS.getMessage());
        }
    }
    
    public static class VerificationCreationFailedException extends RuntimeException {
        public VerificationCreationFailedException() {
            super(VERIFICATION_CREATION_FAILED.getMessage());
        }
    }
}
