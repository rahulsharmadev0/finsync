package com.finsync.bankingsystem.gateway.feature.card;

import org.springframework.http.HttpStatus;

/**
 * Card Network related exceptions.
 */
public enum CardNetworkException implements com.finsync.bankingsystem.gateway.core.exception.ApiException {

    // 504 Gateway Timeout
    CONNECTION_FAILED(HttpStatus.GATEWAY_TIMEOUT, "Connection to card network failed"),
    TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "Card network request timed out"),

    // 400 Bad Request
    DECLINED(HttpStatus.BAD_REQUEST, "Transaction declined by card network"),

    // 502 Bad Gateway
    INVALID_RESPONSE(HttpStatus.BAD_GATEWAY, "Invalid response from card network"),

    // 503 Service Unavailable
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Card network service unavailable");

    private final HttpStatus status;
    private final String message;

    CardNetworkException(HttpStatus status, String message) {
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
