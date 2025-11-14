package com.finsync.bsync_atm.logic.dto;

import com.rahulsharmadev.validatorsuite.core.ValidationError;
import com.rahulsharmadev.validatorsuite.core.ValidationException;
import com.rahulsharmadev.validatorsuite.core.ValidatorSuite;

import javax.swing.Spring;

import com.finsync.bsync_atm.logic.validation.BankingValidators;

/**
 * DTOs for PIN Verification
 */
public class PinVerificationDto {

    /**
     * Request DTO for PIN verification.
     * Immutable record with auto-generated constructor, getters, equals, hashCode,
     * toString.
     */
    public static record PinVerificationRequest(
            String atmId,
            String cardNumber,
            Spring expiry,
            String pin) {

        public void validate() throws ValidationException {
            ValidatorSuite.checkAllNonNull(this, "PinVerificationRequest")
                    .onField("atmId", PinVerificationRequest::atmId, BankingValidators.ATM_ID)
                    .onField("cardNumber", PinVerificationRequest::cardNumber, BankingValidators.CARD_NUMBER_VALIDATOR)
                    .onField("pin", PinVerificationRequest::pin, BankingValidators.PIN)
                    .result().validateOrThrow();
        }
    }

    /**
     * Response DTO for PIN verification.
     * Immutable record with auto-generated constructor, getters, equals, hashCode,
     * toString.
     */
    public static record PinVerificationResponse(
            String sessionToken,
            String accountId,
            String cardHolderName,
            String status,
            long expiresAt) {
    }
}
