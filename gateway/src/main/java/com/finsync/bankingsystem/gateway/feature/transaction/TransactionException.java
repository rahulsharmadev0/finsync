package com.finsync.bankingsystem.gateway.feature.transaction;

import org.springframework.http.HttpStatus;

/**
 * Transaction-specific exceptions.
 * 
 * Defines error cases for transaction operations including retrieval, search, and status checks.
 */
public enum TransactionException implements com.finsync.bankingsystem.gateway.core.exception.ApiException {
    
    // 404 Not Found
    TRANSACTION_NOT_FOUND(HttpStatus.NOT_FOUND, "Transaction not found"),
    NO_TRANSACTIONS_FOUND(HttpStatus.NOT_FOUND, "No transactions found matching the criteria"),
    
    // 400 Bad Request
    INVALID_TRANSACTION_ID(HttpStatus.BAD_REQUEST, "Invalid transaction ID format"),
    INVALID_SEARCH_CRITERIA(HttpStatus.BAD_REQUEST, "Invalid search criteria"),
    INVALID_DATE_RANGE(HttpStatus.BAD_REQUEST, "Invalid date range: start date must be before end date"),
    INVALID_AMOUNT_RANGE(HttpStatus.BAD_REQUEST, "Invalid amount range: minimum must be less than maximum"),
    INVALID_PAGE_SIZE(HttpStatus.BAD_REQUEST, "Page size must be between 1 and 100"),
    INVALID_PAGE_NUMBER(HttpStatus.BAD_REQUEST, "Page number must be non-negative"),
    DATE_RANGE_TOO_LARGE(HttpStatus.BAD_REQUEST, "Date range cannot exceed 1 year"),
    
    // 403 Forbidden
    TRANSACTION_ACCESS_DENIED(HttpStatus.FORBIDDEN, "You do not have permission to access this transaction"),
    ACCOUNT_ACCESS_DENIED(HttpStatus.FORBIDDEN, "You do not have permission to access transactions for this account"),
    
    // 422 Unprocessable Entity
    TRANSACTION_CANNOT_BE_MODIFIED(HttpStatus.UNPROCESSABLE_ENTITY, "Transaction cannot be modified"),
    TRANSACTION_ALREADY_REVERSED(HttpStatus.UNPROCESSABLE_ENTITY, "Transaction has already been reversed"),
    TRANSACTION_ALREADY_APPROVED(HttpStatus.UNPROCESSABLE_ENTITY, "Transaction is already approved"),
    TRANSACTION_ALREADY_DECLINED(HttpStatus.UNPROCESSABLE_ENTITY, "Transaction is already declined"),
    
    // 500 Internal Server Error
    TRANSACTION_PROCESSING_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Error processing transaction"),
    SEARCH_QUERY_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Transaction search query failed");
    
    private final HttpStatus status;
    private final String message;
    
    TransactionException(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }
    
    @Override
    public HttpStatus getHttpStatus() {
        return status;
    }
    
    @Override
    public String getMessage() {
        return message;
    }
    
    @Override
    public int getCode() {
        return status.value();
    }
}
