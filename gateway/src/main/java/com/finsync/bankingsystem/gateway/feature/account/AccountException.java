package com.finsync.bankingsystem.gateway.feature.account;

import org.springframework.http.HttpStatus;

/**
 * Account-specific exceptions.
 */
public enum AccountException implements com.finsync.bankingsystem.gateway.core.exception.ApiException {

    // 404 Not Found
    ACCOUNT_NOT_FOUND(HttpStatus.NOT_FOUND, "Account not found"),
    ACCOUNTS_NOT_FOUND(HttpStatus.NOT_FOUND, "No accounts found"),

    // 400 Bad Request
    INVALID_ACCOUNT_TYPE(HttpStatus.BAD_REQUEST, "Invalid account type"),
    INVALID_ACCOUNT_STATUS(HttpStatus.BAD_REQUEST, "Invalid account status"),
    INVALID_INITIAL_DEPOSIT(HttpStatus.BAD_REQUEST, "Initial deposit must be greater than minimum balance"),
    INVALID_ACCOUNT_DATA(HttpStatus.BAD_REQUEST, "Invalid account data provided"),

    // 409 Conflict
    ACCOUNT_ALREADY_CLOSED(HttpStatus.CONFLICT, "Account is already closed"),
    ACCOUNT_NOT_ACTIVE(HttpStatus.CONFLICT, "Account is not active"),
    ACCOUNT_FROZEN(HttpStatus.CONFLICT, "Account is frozen"),
    ACCOUNT_HAS_BALANCE(HttpStatus.CONFLICT, "Cannot close account with remaining balance"),
    ACCOUNT_HAS_PENDING_TRANSACTIONS(HttpStatus.CONFLICT, "Cannot close account with pending transactions"),

    // 403 Forbidden
    ACCOUNT_UPDATE_FORBIDDEN(HttpStatus.FORBIDDEN, "Account update not allowed"),
    ACCOUNT_CLOSURE_FORBIDDEN(HttpStatus.FORBIDDEN, "Account closure not allowed"),

    // 500 Internal Server Error
    CREATE_ACCOUNT_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to create account"),
    UPDATE_ACCOUNT_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to update account"),
    CLOSE_ACCOUNT_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to close account"),
    RETRIEVE_ACCOUNT_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to retrieve account details"),

    // 422 Unprocessable Entity
    INSUFFICIENT_BALANCE(HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient account balance"),
    MINIMUM_BALANCE_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, "Minimum balance requirement not met");

    private final HttpStatus status;
    private final String message;

    AccountException(HttpStatus status, String message) {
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
