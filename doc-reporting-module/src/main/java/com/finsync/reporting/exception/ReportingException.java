package com.finsync.reporting.exception;

/**
 * Base exception class for all reporting module errors.
 */
public class ReportingException extends RuntimeException {

    public ReportingException(String message) {
        super(message);
    }

    public ReportingException(String message, Throwable cause) {
        super(message, cause);
    }
}
