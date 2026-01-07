package com.finsync.bsync_atm.ui.util;

import java.util.function.Predicate;

/**
 * Generic input validation framework for all ATM input types.
 * Provides a single, composable validation interface that eliminates
 * duplicate validation logic across the application.
 * 
 * Features:
 * - Rule-based validation (single or multiple rules)
 * - Exception throwing for controlled error handling
 * - Silent validation for conditional logic
 * - Chainable validators for complex rules
 * - Supports custom validation predicates
 */
public class InputValidator {

    private final String fieldName;
    private final int maxLength;
    private final Predicate<String> customRule;
    private final String errorMessage;

    private InputValidator(String fieldName, int maxLength, Predicate<String> customRule, String errorMessage) {
        this.fieldName = fieldName;
        this.maxLength = maxLength;
        this.customRule = customRule;
        this.errorMessage = errorMessage;
    }

    /**
     * Builder pattern for flexible validator creation
     */
    public static class Builder {
        private String fieldName = "Input";
        private int maxLength = Integer.MAX_VALUE;
        private Predicate<String> customRule = s -> true;
        private String errorMessage = "Invalid input";

        public Builder fieldName(String name) {
            this.fieldName = name;
            return this;
        }

        public Builder maxLength(int length) {
            this.maxLength = length;
            return this;
        }

        public Builder rule(Predicate<String> rule) {
            this.customRule = rule;
            return this;
        }

        public Builder errorMessage(String message) {
            this.errorMessage = message;
            return this;
        }

        public InputValidator build() {
            return new InputValidator(fieldName, maxLength, customRule, errorMessage);
        }
    }

    /**
     * Validate and throw exception if invalid
     */
    public String validateOrThrow(String input) throws IllegalArgumentException {
        if (input == null) {
            throw new IllegalArgumentException(errorMessage);
        }

        if (input.length() > maxLength) {
            throw new IllegalArgumentException(errorMessage);
        }

        if (!customRule.test(input)) {
            throw new IllegalArgumentException(errorMessage);
        }

        return input;
    }

    /**
     * Silent validation - returns true if valid
     */
    public boolean isValid(String input) {
        try {
            validateOrThrow(input);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Validate with custom error handler
     */
    public String validateWithHandler(String input, InputErrorHandler handler) {
        try {
            return validateOrThrow(input);
        } catch (IllegalArgumentException e) {
            handler.handleError(fieldName, e.getMessage());
            throw e;
        }
    }

    /**
     * Predefined validators for common ATM fields
     */

    public static InputValidator pinValidator() {
        return new Builder()
                .fieldName("PIN")
                .maxLength(4)
                .rule(s -> !s.isEmpty() && s.length() == 4 && s.matches("\\d{4}"))
                .errorMessage("Please enter a valid 4-digit PIN")
                .build();
    }

    public static InputValidator amountValidator() {
        return new Builder()
                .fieldName("Amount")
                .maxLength(15)
                .rule(s -> !s.isEmpty() && s.matches("\\d+") && Long.parseLong(s) > 0)
                .errorMessage("Amount must be greater than zero")
                .build();
    }

    public static InputValidator accountValidator() {
        return new Builder()
                .fieldName("Account")
                .maxLength(18)
                .rule(s -> !s.isEmpty() && s.matches("\\d+"))
                .errorMessage("Please enter a valid account number")
                .build();
    }

    public static InputValidator cardValidator() {
        return new Builder()
                .fieldName("Card")
                .maxLength(16)
                .rule(s -> !s.isEmpty() && s.length() >= 13 && s.matches("\\d+"))
                .errorMessage("Please enter a valid card number")
                .build();
    }

    public static InputValidator ifscValidator() {
        return new Builder()
                .fieldName("IFSC")
                .maxLength(11)
                .rule(s -> !s.isEmpty() && s.length() == 11 && s.matches("[A-Z0-9]+"))
                .errorMessage("Please enter a valid 11-character IFSC code")
                .build();
    }

    public static InputValidator digitOnlyValidator(int maxLen, String fieldName) {
        return new Builder()
                .fieldName(fieldName)
                .maxLength(maxLen)
                .rule(s -> s.matches("\\d*"))
                .errorMessage(fieldName + " must contain only digits")
                .build();
    }

    public static InputValidator notEmptyValidator(String fieldName) {
        return new Builder()
                .fieldName(fieldName)
                .rule(s -> !s.trim().isEmpty())
                .errorMessage(fieldName + " cannot be empty")
                .build();
    }

    /**
     * Error handler interface for custom error processing
     */
    @FunctionalInterface
    public interface InputErrorHandler {
        void handleError(String fieldName, String errorMessage);
    }
}
