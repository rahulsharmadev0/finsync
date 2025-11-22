package com.finsync.bankingsystem.gateway.exception;

import org.springframework.http.HttpStatus;

/**
 * Card-specific exceptions.
 */
public enum CardException implements ApiException {
    
    // 404 Not Found
    CARD_NOT_FOUND(HttpStatus.NOT_FOUND, "Card not found"),
    NO_CARDS_FOUND(HttpStatus.NOT_FOUND, "No cards found for the account"),
    
    // 400 Bad Request
    INVALID_CARD_TYPE(HttpStatus.BAD_REQUEST, "Invalid card type"),
    INVALID_CARD_NUMBER(HttpStatus.BAD_REQUEST, "Invalid card number format"),
    INVALID_CREDIT_LIMIT(HttpStatus.BAD_REQUEST, "Invalid credit limit"),
    INVALID_PIN_FORMAT(HttpStatus.BAD_REQUEST, "PIN must be 4 digits"),
    INVALID_NETWORK(HttpStatus.BAD_REQUEST, "Invalid card network"),
    ACCOUNT_ID_REQUIRED(HttpStatus.BAD_REQUEST, "Account ID is required"),
    CARD_TYPE_REQUIRED(HttpStatus.BAD_REQUEST, "Card type is required"),
    CREDIT_LIMIT_REQUIRED_FOR_CREDIT_CARD(HttpStatus.BAD_REQUEST, "Credit limit is required for credit cards"),
    
    // 409 Conflict
    CARD_ALREADY_EXISTS(HttpStatus.CONFLICT, "Card already exists for this account"),
    CARD_ALREADY_BLOCKED(HttpStatus.CONFLICT, "Card is already blocked"),
    CARD_ALREADY_CLOSED(HttpStatus.CONFLICT, "Card is already closed"),
    CARD_EXPIRED(HttpStatus.CONFLICT, "Card has expired"),
    MAX_CARDS_REACHED(HttpStatus.CONFLICT, "Maximum number of cards reached for this account"),
    
    // 403 Forbidden
    CARD_NOT_ACTIVE(HttpStatus.FORBIDDEN, "Card is not active"),
    CARD_BLOCKED(HttpStatus.FORBIDDEN, "Card is blocked"),
    CARD_SUSPENDED(HttpStatus.FORBIDDEN, "Card is suspended"),
    CARD_PENDING_ACTIVATION(HttpStatus.FORBIDDEN, "Card is pending activation"),
    CARD_UPDATE_FORBIDDEN(HttpStatus.FORBIDDEN, "Card update not allowed"),
    INTERNATIONAL_TRANSACTIONS_DISABLED(HttpStatus.FORBIDDEN, "International transactions are disabled for this card"),
    
    // 401 Unauthorized
    INCORRECT_PIN(HttpStatus.UNAUTHORIZED, "Incorrect PIN"),
    MAX_PIN_ATTEMPTS_EXCEEDED(HttpStatus.UNAUTHORIZED, "Maximum PIN attempts exceeded. Card blocked."),
    PIN_CHANGE_NOT_ALLOWED(HttpStatus.UNAUTHORIZED, "PIN change not allowed for this card"),
    OLD_PIN_INCORRECT(HttpStatus.UNAUTHORIZED, "Old PIN is incorrect"),
    
    // 422 Unprocessable Entity
    ACCOUNT_NOT_ELIGIBLE_FOR_CARD(HttpStatus.UNPROCESSABLE_ENTITY, "Account is not eligible for card issuance"),
    ACCOUNT_NOT_ACTIVE_FOR_CARD(HttpStatus.UNPROCESSABLE_ENTITY, "Account must be active to issue a card"),
    CUSTOMER_KYC_NOT_APPROVED(HttpStatus.UNPROCESSABLE_ENTITY, "Customer KYC must be approved to issue a card"),
    INSUFFICIENT_CREDIT_LIMIT(HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient credit limit available"),
    NEW_PIN_SAME_AS_OLD(HttpStatus.UNPROCESSABLE_ENTITY, "New PIN cannot be same as old PIN"),
    
    // 500 Internal Server Error
    CARD_ISSUANCE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to issue card"),
    CARD_RETRIEVAL_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to retrieve card details"),
    CARD_UPDATE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to update card"),
    PIN_CHANGE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to change PIN"),
    PIN_ENCRYPTION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to encrypt PIN"),
    PIN_DECRYPTION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to decrypt PIN"),
    PIN_VERIFICATION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to verify PIN"),
    CARD_NUMBER_GENERATION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate card number");
    
    private final HttpStatus status;
    private final String message;
    
    CardException(HttpStatus status, String message) {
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

    // Custom Exception Classes for HSM Operations
    public static class PinEncryptionFailedException extends BusinessException {
        public PinEncryptionFailedException() {
            super(PIN_ENCRYPTION_FAILED);
        }
    }

    public static class PinDecryptionFailedException extends BusinessException {
        public PinDecryptionFailedException() {
            super(PIN_DECRYPTION_FAILED);
        }
    }

    public static class PinVerificationFailedException extends BusinessException {
        public PinVerificationFailedException() {
            super(PIN_VERIFICATION_FAILED);
        }
    }
}
