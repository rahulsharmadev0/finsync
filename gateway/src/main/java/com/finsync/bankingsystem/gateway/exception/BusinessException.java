package com.finsync.bankingsystem.gateway.exception;

import lombok.Getter;

import java.util.Map;

/**
 * Runtime exception that wraps ApiException for use in business logic.
 */
@Getter
public class BusinessException extends RuntimeException {
    
    private final ApiException apiException;
    private final Map<String, Object> details;
    
    public BusinessException(ApiException apiException) {
        super(apiException.getMessage());
        this.apiException = apiException;
        this.details = null;
    }
    
    public BusinessException(ApiException apiException, Map<String, Object> details) {
        super(apiException.getMessage());
        this.apiException = apiException;
        this.details = details;
    }
    
    public BusinessException(ApiException apiException, String customMessage) {
        super(customMessage);
        this.apiException = apiException;
        this.details = null;
    }
    
    public BusinessException(ApiException apiException, String customMessage, Map<String, Object> details) {
        super(customMessage);
        this.apiException = apiException;
        this.details = details;
    }
}
