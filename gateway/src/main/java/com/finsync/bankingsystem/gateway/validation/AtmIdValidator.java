package com.finsync.bankingsystem.gateway.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Validator implementation for ATM ID format.
 * ATM ID format: ATM followed by 7-10 digits
 */
public class AtmIdValidator implements ConstraintValidator<ValidAtmId, String> {
    
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return false;
        }
        return value.matches("^ATM[0-9]{7,10}$");
    }
}
