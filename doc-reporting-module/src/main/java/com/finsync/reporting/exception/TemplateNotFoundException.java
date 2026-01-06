package com.finsync.reporting.exception;

/**
 * Exception thrown when a requested template cannot be found.
 */
public class TemplateNotFoundException extends ReportingException {

    public TemplateNotFoundException(String documentType, String version) {
        super(String.format("Template not found: %s version %s", documentType, version));
    }

    public TemplateNotFoundException(String message) {
        super(message);
    }
}
