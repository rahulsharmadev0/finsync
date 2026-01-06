package com.finsync.reporting.exception;

/**
 * Exception thrown when input data is invalid or missing required fields.
 */
public class InvalidDataException extends ReportingException {

    public InvalidDataException(String message) {
        super(message);
    }
}
