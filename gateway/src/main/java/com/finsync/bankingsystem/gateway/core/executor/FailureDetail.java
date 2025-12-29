package com.finsync.bankingsystem.gateway.core.executor;

public class FailureDetail {
    private final String code;
    private final String message;
    private final Exception exception;

    public FailureDetail(String code, String message, Exception exception) {
        this.code = code;
        this.message = message;
        this.exception = exception;
    }

    public static FailureDetail fromException(Exception e) {
        return new FailureDetail("UNKNOWN_ERROR", e.getMessage(), e);
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public Exception getException() {
        return exception;
    }
}
