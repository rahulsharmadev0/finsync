package com.finsync.bankingsystem.gateway.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

/**
 * Validator implementation for IFSC code format.
 * IFSC code format: AAAA0BBBBBB (4 letters, 1 zero, 6 alphanumeric)
 */
public class IfscCodeValidator implements ConstraintValidator<ValidIfscCode, String> {
    
    private static final Pattern IFSC_PATTERN = Pattern.compile("^[A-Z]{4}0[A-Z0-9]{6}$");
    
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return false;
        }
        return IFSC_PATTERN.matcher(value).matches();
    }
}
