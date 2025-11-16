package com.rahulsharmadev.validatorsuite.core;

import java.util.function.Function;

/**
 * Validator that can transform/clean the input value after successful validation.
 * 
 * <p><b>Architecture Layer</b>: TRANSFORMATION LAYER (Decorator Pattern)</p>
 * 
 * <p><b>Single Responsibility</b>: Validate then transform data in a single operation.</p>
 * 
 * <p><b>Design Philosophy</b>:</p>
 * <ul>
 *   <li>✅ <b>Separation of Concerns</b>: Validation + Transformation decoupled</li>
 *   <li>✅ <b>Type-Safe</b>: Preserves type information</li>
 *   <li>✅ <b>Composable</b>: Can wrap any Validator</li>
 *   <li>✅ <b>Functional</b>: Immutable transformation pipeline</li>
 *   <li>✅ <b>Safe</b>: Only transforms valid data</li>
 * </ul>
 * 
 * <p><b>SOLID Principles</b>:</p>
 * <ul>
 *   <li><b>S</b>RP: Only responsible for validated transformation</li>
 *   <li><b>O</b>CP: Extends Validator behavior without modifying it</li>
 *   <li><b>L</b>SP: Not applicable (different interface)</li>
 *   <li><b>I</b>SP: Minimal interface (validate, validateAndTransform)</li>
 *   <li><b>D</b>IP: Depends on Validator abstraction</li>
 * </ul>
 * 
 * <p><b>When to Use ValidatingTransformer</b>:</p>
 * <ul>
 *   <li>✅ Input sanitization after validation</li>
 *   <li>✅ Format normalization (trim, uppercase, remove special chars)</li>
 *   <li>✅ Data enrichment (add computed fields)</li>
 *   <li>✅ Combining validation + transformation in service layer</li>
 * </ul>
 * 
 * <p><b>Example - Card Number Cleaning</b>:</p>
 * <pre>{@code
 * // Create a validator with a cleaner
 * ValidatingTransformer<String> cardValidator = 
 *     cardNumber16DigitsValidator
 *         .withCleaner(card -> card.replaceAll("[\\s-]", ""));
 * 
 * // Validate and get the cleaned value
 * ValidatingTransformer.Result<String> result = 
 *     cardValidator.validateAndTransform("4532-1111-2222-3333");
 * 
 * if (result.isValid()) {
 *     String cleanCard = result.getValue(); // "4532111122223333"
 *     // Use cleanCard in DTO
 * }
 * 
 * // Or use auto-throw for cleaner code
 * String cleanCard = cardValidator
 *     .validateAndTransform("4532-1111-2222-3333")
 *     .getValueOrThrow(); // Throws ValidationException if invalid
 * }</pre>
 * 
 * <p><b>Before/After Comparison</b>:</p>
 * <pre>{@code
 * // ❌ BEFORE: Manual cleaning (2 steps, 6 lines)
 * String cleanCard = cardNumber.replaceAll("[\\s-]", "");
 * ValidationResult result = cardValidator.validate(cleanCard);
 * if (result.hasErrors()) {
 *     throw new ValidationException(result);
 * }
 * processPayment(cleanCard);
 * 
 * // ✅ AFTER: Integrated cleaning (1 step, 3 lines) - 50% reduction
 * String cleanCard = cardValidator
 *     .withCleaner(card -> card.replaceAll("[\\s-]", ""))
 *     .validateAndTransform(cardNumber)
 *     .getValueOrThrow();
 * processPayment(cleanCard);
 * }</pre>
 *
 * @param <T> Type of the value being validated and transformed
 * @see Validator
 * @see ValidationResult
 */
public class ValidatingTransformer<T> {
    
    private final Validator<T> validator;
    private final Function<T, T> transformer;
    
    /**
     * Creates a ValidatingTransformer with the given validator and transformer.
     *
     * @param validator The validator to apply before transformation
     * @param transformer The transformation function to apply on valid values
     */
    public ValidatingTransformer(Validator<T> validator, Function<T, T> transformer) {
        this.validator = validator;
        this.transformer = transformer;
    }
    
    /**
     * Validates the value without transformation.
     * This is useful when you only want to check validity.
     *
     * @param value The value to validate
     * @return ValidationResult indicating success or failure
     */
    public ValidationResult validate(T value) {
        return validator.validate(value);
    }
    
    /**
     * Validates the value and returns the transformed result if valid.
     * If validation fails, returns a Result containing the validation errors.
     *
     * @param value The value to validate and transform
     * @return Result containing either the transformed value or validation errors
     */
    public Result<T> validateAndTransform(T value) {
        ValidationResult result = validator.validate(value);
        if (result.hasErrors()) {
            return Result.failure(result);
        }
        T transformedValue = transformer.apply(value);
        return Result.success(transformedValue);
    }
    
    /**
     * Result of validation and transformation.
     * Contains either a transformed value (on success) or validation errors (on failure).
     *
     * @param <T> Type of the transformed value
     */
    public static class Result<T> {
        private final T value;
        private final ValidationResult validationResult;
        
        private Result(T value, ValidationResult result) {
            this.value = value;
            this.validationResult = result;
        }
        
        /**
         * Creates a successful result with the transformed value.
         *
         * @param value The transformed value
         * @param <T> Type of the value
         * @return A successful Result
         */
        public static <T> Result<T> success(T value) {
            return new Result<>(value, ValidationResult.success());
        }
        
        /**
         * Creates a failed result with validation errors.
         *
         * @param result The validation result containing errors
         * @param <T> Type of the value
         * @return A failed Result
         */
        public static <T> Result<T> failure(ValidationResult result) {
            return new Result<>(null, result);
        }
        
        /**
         * Checks if the validation was successful.
         *
         * @return true if validation passed, false otherwise
         */
        public boolean isValid() {
            return validationResult.isValid();
        }
        
        /**
         * Gets the transformed value.
         * Only available if validation was successful.
         *
         * @return The transformed value, or null if validation failed
         */
        public T getValue() {
            return value;
        }
        
        /**
         * Gets the validation result.
         *
         * @return The ValidationResult
         */
        public ValidationResult getValidationResult() {
            return validationResult;
        }
        
        /**
         * Throws ValidationException if the result is invalid.
         * Otherwise, returns the transformed value.
         *
         * @return The transformed value
         * @throws ValidationException if validation failed
         */
        public T getValueOrThrow() throws ValidationException {
            if (!isValid()) {
                throw new ValidationException(validationResult);
            }
            return value;
        }
    }
}
