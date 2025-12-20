package com.finsync.bankingsystem.gateway.feature.branch;

import org.springframework.http.HttpStatus;

/**
 * Address-specific exceptions.
 */
public enum AddressException implements com.finsync.bankingsystem.gateway.core.exception.ApiException {

    // 404 Not Found
    ADDRESS_NOT_FOUND(HttpStatus.NOT_FOUND, "Address not found"),

    // 400 Bad Request
    INVALID_ADDRESS_DATA(HttpStatus.BAD_REQUEST, "Invalid address data provided"),

    // 409 Conflict
    ADDRESS_IN_USE(HttpStatus.CONFLICT, "Address is currently in use and cannot be deleted"),

    // 500 Internal Server Error
    ADDRESS_CREATION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to create address"),
    ADDRESS_UPDATE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to update address");

    private final HttpStatus status;
    private final String message;

    AddressException(HttpStatus status, String message) {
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