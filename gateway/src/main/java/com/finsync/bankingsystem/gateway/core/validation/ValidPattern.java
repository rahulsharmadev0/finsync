package com.finsync.bankingsystem.gateway.core.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Generic constraint that validates a {@link CharSequence} against a supplied regular expression.
 * Designed to be used directly or as a meta-annotation for domain specific constraints.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = RegexValidator.class)
@Documented
public @interface ValidPattern {

    /** Regular expression that must fully match the value. */
    String regex();

    /** Optional custom violation message. */
    String message() default "Value does not match the required pattern";

    /** Whether to treat the match as case-insensitive. */
    boolean ignoreCase() default false;

    /** Allows the value to be {@code null}. */
    boolean allowNull() default false;

    /** Allows blank strings (after trimming) to pass validation. */
    boolean allowBlank() default false;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
