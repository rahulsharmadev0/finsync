package com.finsync.bsync_atm.logic.exception;

/**
 * Exception for authentication failures
 */
public class AuthenticationException extends AtmException {
    
    public AuthenticationException(String message) {
        super("AUTH_FAILED", message);
    }
    
    public AuthenticationException(String message, Throwable cause) {
        super("AUTH_FAILED", message, cause);
    }
}
