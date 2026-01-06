package com.finsync.bankingsystem.gateway.core.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

/**
 * Single reusable validator that backs {@link ValidPattern}.
 */
public final class RegexValidator implements ConstraintValidator<ValidPattern, CharSequence> {

    private Pattern pattern;
    private boolean allowNull;
    private boolean allowBlank;

    @Override
    public void initialize(ValidPattern annotation) {
        int flags = annotation.ignoreCase() ? Pattern.CASE_INSENSITIVE : 0;
        this.pattern = Pattern.compile(annotation.regex(), flags);
        this.allowNull = annotation.allowNull();
        this.allowBlank = annotation.allowBlank();
    }

    @Override
    public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
        if (value == null) {
            return allowNull;
        }

        String candidate = value.toString();
        if (!allowBlank && candidate.isBlank()) {
            return false;
        }

        return pattern.matcher(candidate).matches();
    }
}
