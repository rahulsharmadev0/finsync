package com.finsync.bankingsystem.gateway.exception;

import org.springframework.http.HttpStatus;

/**
 * Base exception for all ATM-related operations.
 * Implements ApiException directly for type-safe error handling.
 */
public class AtmException extends RuntimeException {
    public AtmException(HttpStatus httpStatus, String message) {
        super(message);
    }

    public AtmException(HttpStatus httpStatus, String message, Throwable cause) {
        super(message, cause);
    }

    //--------------------------------------------------------------
    // Nested Exceptions
    //--------------------------------------------------------------

    /**
     * Thrown when an ATM does not have sufficient cash.
     */
    public static class AtmOutOfCashException extends AtmException {
        public AtmOutOfCashException() {
            super(HttpStatus.SERVICE_UNAVAILABLE, "Insufficient cash in ATM");
        }
        
        public AtmOutOfCashException(String customMessage) {
            super(HttpStatus.SERVICE_UNAVAILABLE, customMessage);
        }
    }

    /**
     * Thrown when a card is blocked.
     */
    public static class CardBlockedException extends AtmException {
        public CardBlockedException() {
            super(HttpStatus.FORBIDDEN, "Card is blocked");
        }
        
        public CardBlockedException(String customMessage) {
            super(HttpStatus.FORBIDDEN, customMessage);
        }
    }

    /**
     * Thrown when a card is not found.
     */
    public static class CardNotFoundException extends AtmException {
        public CardNotFoundException() {
            super(HttpStatus.NOT_FOUND, "Card not found");
        }
        
        public CardNotFoundException(String customMessage) {
            super(HttpStatus.NOT_FOUND, customMessage);
        }
    }

    /**
     * Thrown when an account has insufficient funds for a transaction.
     */
    public static class InsufficientFundsException extends AtmException {
        public InsufficientFundsException() {
            super(HttpStatus.PAYMENT_REQUIRED, "Insufficient funds");
        }
        
        public InsufficientFundsException(String customMessage) {
            super(HttpStatus.PAYMENT_REQUIRED, customMessage);
        }
    }

    /**
     * Thrown when an invalid PIN is provided.
     */
    public static class InvalidPinException extends AtmException {
        public InvalidPinException() {
            super(HttpStatus.UNAUTHORIZED, "Invalid PIN");
        }
        
        public InvalidPinException(String customMessage) {
            super(HttpStatus.UNAUTHORIZED, customMessage);
        }
    }

    /**
     * Thrown when an ATM session has expired.
     */
    public static class SessionExpiredException extends AtmException {
        public SessionExpiredException() {
            super(HttpStatus.UNAUTHORIZED, "Session has expired");
        }
        
        public SessionExpiredException(String customMessage) {
            super(HttpStatus.UNAUTHORIZED, customMessage);
        }
    }
}
