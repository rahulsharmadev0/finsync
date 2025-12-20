package com.finsync.bankingsystem.gateway.atm.exception;

import org.springframework.http.HttpStatus;

/**
 * ATM-related exceptions.
 */
public enum AtmException implements com.finsync.bankingsystem.gateway.core.exception.ApiException {

    // 503 Service Unavailable
    ATM_OUT_OF_CASH(HttpStatus.SERVICE_UNAVAILABLE, "Insufficient cash in ATM"),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "ATM service unavailable"),

    // 403 Forbidden
    CARD_BLOCKED(HttpStatus.FORBIDDEN, "Card is blocked"),
    ATM_LOCKED(HttpStatus.FORBIDDEN, "ATM is locked"),

    // 404 Not Found
    CARD_NOT_FOUND(HttpStatus.NOT_FOUND, "Card not found"),
    ATM_NOT_FOUND(HttpStatus.NOT_FOUND, "ATM not found"),

    // 402 Payment Required
    INSUFFICIENT_FUNDS(HttpStatus.PAYMENT_REQUIRED, "Insufficient funds"),

    // 401 Unauthorized
    INVALID_PIN(HttpStatus.UNAUTHORIZED, "Invalid PIN"),
    SESSION_EXPIRED(HttpStatus.UNAUTHORIZED, "Session has expired"),

    // 500 Internal Server Error
    ATM_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "ATM error occurred"),

    // 400 Bad Request
    TRANSACTION_FAILED(HttpStatus.BAD_REQUEST, "Transaction failed"),
    INVALID_AMOUNT(HttpStatus.BAD_REQUEST, "Invalid amount");

    private final HttpStatus status;
    private final String message;

    AtmException(HttpStatus status, String message) {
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
