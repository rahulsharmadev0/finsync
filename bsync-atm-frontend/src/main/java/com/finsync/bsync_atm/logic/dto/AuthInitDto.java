package com.finsync.bsync_atm.logic.dto;

import com.rahulsharmadev.validatorsuite.core.ValidationException;
import com.rahulsharmadev.validatorsuite.core.ValidatorSuite;

import com.finsync.bsync_atm.logic.validation.BankingValidators;

/**
 * DTOs for ATM Authentication Initialization
 */
public class AuthInitDto {

    /**
     * Request DTO for card validation.
     * Immutable record with auto-generated constructor, getters, equals, hashCode, toString.
     */
    public static record AuthInitRequest(
        String atmId,
        String cardNumber,
        String expiry,
        String cvv
    ) {
        public void validate() throws ValidationException {
            ValidatorSuite.checkAllNonNull(this, "AuthInitRequest")
                .onField("atmId", AuthInitRequest::atmId, BankingValidators.ATM_ID)
                .onField("cardNumber", AuthInitRequest::cardNumber, BankingValidators.CARD_NUMBER_VALIDATOR)
                .onField("expiry", AuthInitRequest::expiry, BankingValidators.EXPIRY_DATE)
                .onField("cvv", AuthInitRequest::cvv, BankingValidators.CVV)
                .result().validateOrThrow();
        }
    }

    /**
     * Response DTO for card validation
     */
    public static record AuthInitResponse(
            String cardHolderName,
            String accountType,
            String accountNumber,
            String cardNumber,
            String expiryDate,
            String cardStatus,
            String cardType,
            String status) {
    }
}
