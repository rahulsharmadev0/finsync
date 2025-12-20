package com.finsync.reporting.exception;

/**
 * Exception thrown when PDF generation fails.
 */
public class PdfGenerationException extends ReportingException {

    public PdfGenerationException(String message) {
        super(message);
    }

    public PdfGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}
