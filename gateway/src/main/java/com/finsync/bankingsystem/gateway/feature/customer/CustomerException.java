package com.finsync.bankingsystem.gateway.feature.customer;

import org.springframework.http.HttpStatus;

/**
 * Customer-specific exceptions.
 */
public enum CustomerException implements com.finsync.bankingsystem.gateway.core.exception.ApiException {

    // 404 Not Found
    CUSTOMER_NOT_FOUND(HttpStatus.NOT_FOUND, "Customer not found"),
    CUSTOMERS_NOT_FOUND(HttpStatus.NOT_FOUND, "No customers found"),

    // 400 Bad Request
    INVALID_CUSTOMER_DATA(HttpStatus.BAD_REQUEST, "Invalid customer data provided"),
    INVALID_EMAIL_FORMAT(HttpStatus.BAD_REQUEST, "Invalid email format"),
    INVALID_PHONE_FORMAT(HttpStatus.BAD_REQUEST, "Invalid phone number format"),
    INVALID_DATE_OF_BIRTH(HttpStatus.BAD_REQUEST, "Invalid date of birth"),
    CUSTOMER_UNDERAGE(HttpStatus.BAD_REQUEST, "Customer must be at least 18 years old"),

    // 409 Conflict
    CUSTOMER_ALREADY_EXISTS(HttpStatus.CONFLICT, "Customer already exists with this email or phone"),
    EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT, "Email address already registered"),
    PHONE_ALREADY_REGISTERED(HttpStatus.CONFLICT, "Phone number already registered"),
    CUSTOMER_ALREADY_CLOSED(HttpStatus.CONFLICT, "Customer account is already closed"),
    CUSTOMER_SUSPENDED(HttpStatus.CONFLICT, "Customer account is suspended"),

    // 403 Forbidden
    CUSTOMER_UPDATE_FORBIDDEN(HttpStatus.FORBIDDEN, "Customer update not allowed"),
    KYC_NOT_APPROVED(HttpStatus.FORBIDDEN, "KYC verification not approved"),

    // 422 Unprocessable Entity
    KYC_PENDING(HttpStatus.UNPROCESSABLE_ENTITY, "KYC verification is pending"),
    KYC_REJECTED(HttpStatus.UNPROCESSABLE_ENTITY, "KYC verification was rejected"),
    CUSTOMER_INACTIVE(HttpStatus.UNPROCESSABLE_ENTITY, "Customer account is inactive"),

    // 500 Internal Server Error
    CREATE_CUSTOMER_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to create customer"),
    UPDATE_CUSTOMER_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to update customer"),
    DELETE_CUSTOMER_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to delete customer"),
    RETRIEVE_CUSTOMER_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to retrieve customer details"),
    SEARCH_CUSTOMER_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to search customers");

    private final HttpStatus status;
    private final String message;

    CustomerException(HttpStatus status, String message) {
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
