package com.finsync.bankingsystem.gateway.core.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.math.BigDecimal;

/**
 * Validator implementation for transaction amounts.
 * Validates amount is positive, has max 2 decimal places, and within limits.
 */
public class TransactionAmountValidator implements ConstraintValidator<ValidTransactionAmount, BigDecimal> {
    
    private BigDecimal min;
    private BigDecimal max;
    
    @Override
    public void initialize(ValidTransactionAmount annotation) {
        this.min = BigDecimal.valueOf(annotation.min());
        this.max = BigDecimal.valueOf(annotation.max());
    }
    
    @Override
    public boolean isValid(BigDecimal value, ConstraintValidatorContext context) {
        if (value == null) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate("Amount is required")
                   .addConstraintViolation();
            return false;
        }
        
        // Must be positive
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate("Amount must be positive")
                   .addConstraintViolation();
            return false;
        }
        
        // Max 2 decimal places
        if (value.scale() > 2) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate("Amount can have maximum 2 decimal places")
                   .addConstraintViolation();
            return false;
        }
        
        // Within limits
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(
                String.format("Amount must be between %.2f and %.2f", min, max))
                   .addConstraintViolation();
            return false;
        }
        
        return true;
    }
}
