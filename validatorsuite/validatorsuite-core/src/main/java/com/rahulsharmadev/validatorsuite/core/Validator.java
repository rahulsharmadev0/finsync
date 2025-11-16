package com.rahulsharmadev.validatorsuite.core;

/**
 * Functional interface for atomic validation rules.
 * 
 * <p><b>Architecture Layer</b>: VALIDATION LAYER (Strategy Pattern)</p>
 * 
 * <p><b>Single Responsibility</b>: Check ONE specific validation rule.</p>
 * 
 * <p><b>Design Philosophy</b>:</p>
 * <ul>
 *   <li>✅ <b>Atomic</b>: Each validator checks exactly ONE condition</li>
 *   <li>✅ <b>Pure Function</b>: No side effects, same input → same output</li>
 *   <li>✅ <b>Composable</b>: Can be combined with other validators</li>
 *   <li>✅ <b>Reusable</b>: Used across multiple validation workflows</li>
 *   <li>✅ <b>Testable</b>: Easy to unit test in isolation</li>
 * </ul>
 * 
 * <p><b>SOLID Principles</b>:</p>
 * <ul>
 *   <li><b>S</b>RP: One rule per validator</li>
 *   <li><b>O</b>CP: Open for extension (via composition), closed for modification</li>
 *   <li><b>L</b>SP: All validators are interchangeable</li>
 *   <li><b>I</b>SP: Minimal interface (single method)</li>
 *   <li><b>D</b>IP: Depends on abstraction (Validator interface)</li>
 * </ul>
 * 
 * <p><b>When to Use Validator</b>:</p>
 * <ul>
 *   <li>✅ Defining atomic, reusable validation rules</li>
 *   <li>✅ Unit testing individual rules</li>
 *   <li>✅ Composing 2 validators with {@code .and()} / {@code .or()}</li>
 * </ul>
 * 
 * <p><b>When to Use ValidatorChain Instead</b>:</p>
 * <ul>
 *   <li>✅ Composing 3+ validators into reusable pipeline</li>
 *   <li>✅ Need fail-fast/fail-over control</li>
 *   <li>✅ Building domain-specific validator libraries</li>
 * </ul>
 * 
 * <p><b>Example - Atomic Validator (GOOD)</b>:</p>
 * <pre>{@code
 * // ✅ NEW CONCISE API - Recommended! (1 line per validator)
 * Validator<String> notEmpty = value -> ValidationResult.of(
 *     value != null && !value.isEmpty(),
 *     "value", "EMPTY", "Value cannot be empty"
 * );
 * 
 * Validator<String> minLength8 = value -> ValidationResult.of(
 *     value != null && value.length() >= 8,
 *     "value", "MIN_LENGTH", "Must be at least 8 characters"
 * );
 * 
 * // ✅ ALTERNATIVE - Traditional verbose style (5 lines per validator)
 * Validator<String> notEmptyVerbose = value -> 
 *     value != null && !value.isEmpty() 
 *         ? ValidationResult.success() 
 *         : ValidationResult.failure(
 *             new ValidationError("value", "EMPTY", "Value cannot be empty")
 *         );
 * }</pre>
 * 
 * <p><b>Anti-Pattern - God Validator (BAD)</b>:</p>
 * <pre>{@code
 * // ❌ Multiple responsibilities: Checks everything!
 * Validator<String> validateEverything = value -> {
 *     // Checks: not empty, min length, format, blacklist, etc.
 *     // Too many responsibilities - violates SRP!
 * };
 * }</pre>
 * 
 * <p><b>Composition Options</b>:</p>
 * <pre>{@code
 * // Option 1: Simple composition with .and() (2-3 validators)
 * Validator<String> simple = notEmpty.and(minLength8);
 * 
 * // Option 2: ValidatorChain for complex pipelines (3+ validators, reusable)
 * Validator<String> complex = ValidatorChain.<String>of()
 *     .add(notEmpty)
 *     .add(minLength8)
 *     .add(hasUpperCase)
 *     .add(hasSpecialChar)
 *     .failFast();
 * }</pre>
 *
 * @param <T> Type of the object being validated
 * @see ValidatorChain
 * @see ValidatorSuite
 * @see ValidationResult
 */
@FunctionalInterface
public interface Validator<T> {
    
    /**
     * Validates the given value.
     *
     * @param value The value to validate
     * @return ValidationResult indicating success or failure with errors
     */
    ValidationResult validate(T value);
    
    /**
     * Chains this validator with another validator using AND logic.
     * Both validators must pass for the result to be valid.
     * 
     * <p><b>⚠️ FAIL-FAST BEHAVIOR</b>: This method stops on the first error.
     * If this validator fails, the {@code other} validator is NOT executed.</p>
     * 
     * <p><b>When to Use</b>:</p>
     * <ul>
     *   <li>✅ Simple 2-validator composition</li>
     *   <li>✅ Performance-critical paths (stop early)</li>
     *   <li>✅ Dependent validations (second depends on first passing)</li>
     * </ul>
     * 
     * <p><b>When NOT to Use</b>:</p>
     * <ul>
     *   <li>❌ Need to collect ALL errors → Use {@link ValidatorChain#failOver()} instead</li>
     *   <li>❌ 3+ validators → Use {@link ValidatorChain} for clarity</li>
     *   <li>❌ Multi-field validation → Use {@link ValidatorSuite} instead</li>
     * </ul>
     * 
     * <p><b>Example</b>:</p>
     * <pre>{@code
     * // ✅ GOOD: Simple 2-validator chain (fail-fast)
     * Validator<String> notEmptyAndMinLength = 
     *     notEmpty.and(minLength8);
     * 
     * // If notEmpty fails, minLength8 is NOT executed
     * ValidationResult result = notEmptyAndMinLength.validate(""); // Only "EMPTY" error
     * 
     * // ❌ BAD: Need all errors? Use ValidatorChain instead
     * Validator<String> collectAll = ValidatorChain.<String>of()
     *     .add(notEmpty)
     *     .add(minLength8)
     *     .failOver(); // Collects both errors
     * }</pre>
     * 
     * @param other The validator to chain with
     * @return A new validator combining both with fail-fast AND logic
     * @see ValidatorChain#failOver()
     * @see ValidatorSuite
     */
    default Validator<T> and(Validator<T> other) {
        return value -> {
            ValidationResult first = this.validate(value);
            if (first.hasErrors()) {
                return first; // ⚠️ FAIL-FAST: Stop here
            }
            return other.validate(value);
        };
    }
    
    /**
     * Chains this validator with another validator using OR logic.
     * At least one validator must pass for the result to be valid.
     * 
     * <p><b>⚠️ SHORT-CIRCUIT BEHAVIOR</b>: This method stops on the first success.
     * If this validator succeeds, the {@code other} validator is NOT executed.</p>
     * 
     * <p><b>Use Case</b>: Alternative validation paths (e.g., email OR phone required).</p>
     * 
     * <p><b>Example</b>:</p>
     * <pre>{@code
     * // ✅ At least one must be present
     * Validator<User> hasContact = hasEmail.or(hasPhone);
     * 
     * // If hasEmail succeeds, hasPhone is NOT checked
     * ValidationResult result = hasContact.validate(user);
     * }</pre>
     * 
     * @param other The alternative validator
     * @return A new validator combining both with short-circuit OR logic
     */
    default Validator<T> or(Validator<T> other) {
        return value -> {
            ValidationResult first = this.validate(value);
            if (first.isValid()) {
                return first; // ⚠️ SHORT-CIRCUIT: Stop here
            }
            return other.validate(value);
        };
    }
    
    /**
     * Creates a validator that transforms the input before validation.
     * This is useful when you need to pre-process values before applying validation logic.
     *
     * @param <R> Type of the original input
     * @param transformer Function that transforms R to T
     * @return A new validator that applies the transformation before validation
     */
    default <R> Validator<R> transform(java.util.function.Function<R, T> transformer) {
        return value -> this.validate(transformer.apply(value));
    }
    
    /**
     * Creates a ValidatingTransformer that cleans/transforms the value after successful validation.
     * This eliminates the need for manual cleaning steps in the service layer.
     *
     * <p>Example usage:</p>
     * <pre>{@code
     * ValidatingTransformer<String> cardValidator = 
     *     CardValidators.cardNumber16Digits()
     *         .withCleaner(card -> card.replaceAll("[\\s-]", ""));
     * 
     * ValidatingTransformer.Result<String> result = 
     *     cardValidator.validateAndTransform("4532-1111-2222-3333");
     * 
     * if (result.isValid()) {
     *     String cleanCard = result.getValue(); // "4532111122223333"
     * }
     * }</pre>
     *
     * @param cleaner Function that cleans/transforms valid values
     * @return A ValidatingTransformer that applies the cleaning function
     */
    default ValidatingTransformer<T> withCleaner(java.util.function.Function<T, T> cleaner) {
        return new ValidatingTransformer<>(this, cleaner);
    }
}
