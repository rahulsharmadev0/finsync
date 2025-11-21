package com.finsync.bankingsystem.gateway.validation;

import jakarta.validation.Constraint;
import jakarta.validation.OverridesAttribute;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Collection of reusable validation annotations built on top of {@link ValidPattern}.
 */
public final class Valids {

    private static final String ATM_ID_REGEX = "^ATM[0-9]{7,10}$";
    private static final String IFSC_REGEX = "^[A-Z]{4}0[A-Z0-9]{6}$";
    private static final String MOBILE_REGEX = "^[6-9][0-9]{9}$";
    private static final String PAN_REGEX = "^[A-Z]{5}[0-9]{4}[A-Z]$";
    private static final String AADHAAR_REGEX = "^[2-9][0-9]{11}$";
    private static final String EMAIL_REGEX = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$";
    private static final String PIN4_REGEX = "^\\d{4}$";
    private static final String STRONG_PASSWORD_REGEX =
            "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[@#$%^&+=!*()_\\-])(?=\\S+$).{8,}$";

    private Valids() {
        // utility holder
    }

    @Target({ElementType.FIELD, ElementType.PARAMETER})
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @Constraint(validatedBy = {})
    @ReportAsSingleViolation
    @ValidPattern(regex = ATM_ID_REGEX, message = "Invalid ATM ID format (expected ATM followed by 7-10 digits)")
    public @interface AtmId {
        @OverridesAttribute(constraint = ValidPattern.class, name = "message")
        String message() default "Invalid ATM ID format (expected ATM followed by 7-10 digits)";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @Target({ElementType.FIELD, ElementType.PARAMETER})
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @Constraint(validatedBy = {})
    @ReportAsSingleViolation
    @ValidPattern(regex = IFSC_REGEX, message = "Invalid IFSC code format (expected AAAA0BBBBBB)")
    public @interface Ifsc {
        @OverridesAttribute(constraint = ValidPattern.class, name = "message")
        String message() default "Invalid IFSC code format (expected AAAA0BBBBBB)";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @Target({ElementType.FIELD, ElementType.PARAMETER})
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @Constraint(validatedBy = {})
    @ReportAsSingleViolation
    @ValidPattern(regex = MOBILE_REGEX, message = "Invalid mobile number")
    public @interface Mobile {
        @OverridesAttribute(constraint = ValidPattern.class, name = "message")
        String message() default "Invalid mobile number";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @Target({ElementType.FIELD, ElementType.PARAMETER})
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @Constraint(validatedBy = {})
    @ReportAsSingleViolation
    @ValidPattern(regex = PAN_REGEX, message = "Invalid PAN number")
    public @interface Pan {
        @OverridesAttribute(constraint = ValidPattern.class, name = "message")
        String message() default "Invalid PAN number";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @Target({ElementType.FIELD, ElementType.PARAMETER})
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @Constraint(validatedBy = {})
    @ReportAsSingleViolation
    @ValidPattern(regex = AADHAAR_REGEX, message = "Invalid Aadhaar number")
    public @interface Aadhaar {
        @OverridesAttribute(constraint = ValidPattern.class, name = "message")
        String message() default "Invalid Aadhaar number";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @Target({ElementType.FIELD, ElementType.PARAMETER})
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @Constraint(validatedBy = {})
    @ReportAsSingleViolation
    @ValidPattern(regex = EMAIL_REGEX, message = "Invalid email address", ignoreCase = true)
    public @interface Email {
        @OverridesAttribute(constraint = ValidPattern.class, name = "message")
        String message() default "Invalid email address";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @Target({ElementType.FIELD, ElementType.PARAMETER})
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @Constraint(validatedBy = {})
    @ReportAsSingleViolation
    @ValidPattern(regex = PIN4_REGEX, message = "PIN must be exactly 4 digits")
    public @interface Pin4 {
        @OverridesAttribute(constraint = ValidPattern.class, name = "message")
        String message() default "PIN must be exactly 4 digits";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    @Target({ElementType.FIELD, ElementType.PARAMETER})
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @Constraint(validatedBy = {})
    @ReportAsSingleViolation
    @ValidPattern(regex = STRONG_PASSWORD_REGEX,
            message = "Password must be 8+ chars with upper, lower, digit, special")
    public @interface StrongPassword {
        @OverridesAttribute(constraint = ValidPattern.class, name = "message")
        String message() default "Password must be 8+ chars with upper, lower, digit, special";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }
}
