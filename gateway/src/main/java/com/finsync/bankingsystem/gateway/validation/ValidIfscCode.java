package com.finsync.bankingsystem.gateway.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/**
 * Custom validator for IFSC code format validation.
 * IFSC code format: AAAA0BBBBBB (4 letters, 1 zero, 6 alphanumeric)
 */
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = IfscCodeValidator.class)
@Documented
public @interface ValidIfscCode {
    String message() default "Invalid IFSC code format (expected: AAAA0BBBBBB)";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
