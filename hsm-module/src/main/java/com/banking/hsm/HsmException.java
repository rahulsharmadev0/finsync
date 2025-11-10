package com.banking.hsm;

/**
 * Exception thrown by HSM operations.
 * This exception indicates errors during HSM cryptographic operations.
 */
public class HsmException extends Exception {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * Creates a new HSM exception with a message.
     * 
     * @param message Error message
     */
    public HsmException(String message) {
        super(message);
    }
    
    /**
     * Creates a new HSM exception with a message and cause.
     * 
     * @param message Error message
     * @param cause Underlying cause
     */
    public HsmException(String message, Throwable cause) {
        super(message, cause);
    }
}
