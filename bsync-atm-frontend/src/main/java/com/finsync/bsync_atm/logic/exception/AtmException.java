package com.finsync.bsync_atm.logic.exception;

/**
 * Base exception for all ATM operations
 */
public class AtmException extends Exception {
    
    private String errorCode;
    
    public AtmException(String message) {
        super(message);
    }
    
    public AtmException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
    
    public AtmException(String message, Throwable cause) {
        super(message, cause);
    }
    
    public AtmException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
    
    public String getErrorCode() {
        return errorCode;
    }
}
