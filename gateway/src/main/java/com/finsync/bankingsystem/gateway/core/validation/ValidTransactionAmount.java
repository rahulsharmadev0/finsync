package com.finsync.bankingsystem.gateway.core.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/**
 * Custom validator for transaction amounts with business rules.
 * Validates amount is positive, has max 2 decimal places, and within configured limits.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TransactionAmountValidator.class)
@Documented
public @interface ValidTransactionAmount {
    String message() default "Invalid transaction amount";
    double min() default 0.0;
    double max() default Double.MAX_VALUE;
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
