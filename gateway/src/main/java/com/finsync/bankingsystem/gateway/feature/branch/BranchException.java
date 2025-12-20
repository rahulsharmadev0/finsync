package com.finsync.bankingsystem.gateway.feature.branch;

import org.springframework.http.HttpStatus;

/**
 * Branch-specific exceptions.
 */
public enum BranchException implements com.finsync.bankingsystem.gateway.core.exception.ApiException {

    // 404 Not Found
    BRANCH_NOT_FOUND(HttpStatus.NOT_FOUND, "Branch not found"),

    // 400 Bad Request
    INVALID_BRANCH_DATA(HttpStatus.BAD_REQUEST, "Invalid branch data provided"),
    INVALID_IFSC_CODE(HttpStatus.BAD_REQUEST, "Invalid IFSC code format"),

    // 409 Conflict
    BRANCH_ALREADY_EXISTS(HttpStatus.CONFLICT, "Branch with this IFSC code already exists"),
    BRANCH_ALREADY_CLOSED(HttpStatus.CONFLICT, "Branch is already closed"),

    // 422 Unprocessable Entity
    BRANCH_INACTIVE(HttpStatus.UNPROCESSABLE_ENTITY, "Branch is inactive"),

    // 500 Internal Server Error
    CREATE_BRANCH_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to create branch"),
    UPDATE_BRANCH_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to update branch"),
    DELETE_BRANCH_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to delete branch");

    private final HttpStatus status;
    private final String message;

    BranchException(HttpStatus status, String message) {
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
