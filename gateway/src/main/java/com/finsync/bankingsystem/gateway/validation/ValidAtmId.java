package com.finsync.bankingsystem.gateway.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/**
 * Custom validator for ATM ID format validation.
 * ATM ID format: ATM followed by 7-10 digits
 */
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = AtmIdValidator.class)
@Documented
public @interface ValidAtmId {
    String message() default "Invalid ATM ID format (expected: ATM followed by 7-10 digits)";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
