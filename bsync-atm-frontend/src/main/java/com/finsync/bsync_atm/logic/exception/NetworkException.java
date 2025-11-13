package com.finsync.bsync_atm.logic.exception;

/**
 * Exception for network/API communication failures
 */
public class NetworkException extends AtmException {
    
    public NetworkException(String message) {
        super("NETWORK_ERROR", message);
    }
    
    public NetworkException(String message, Throwable cause) {
        super("NETWORK_ERROR", message, cause);
    }
}
