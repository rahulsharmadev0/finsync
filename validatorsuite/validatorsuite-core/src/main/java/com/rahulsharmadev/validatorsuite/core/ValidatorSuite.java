package com.rahulsharmadev.validatorsuite.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * ValidatorSuite: High-level validation workflow orchestrator.
 * 
 * <p><b>Architecture Layer</b>: ORCHESTRATION LAYER (Facade Pattern + Builder Pattern)</p>
 * 
 * <p><b>Single Responsibility</b>: Build complex, multi-field validation workflows with fluent API.</p>
 * 
 * <p>The ValidatorSuite framework adopts a Pipeline-based validation paradigm, built atop a Functional core engine.
 * Functional validation ensures atomic rule composability,
 * while the Pipeline layer orchestrates contextual, multi-stage validation across business workflows.</p>
 * 
 * <p>Provides a chainable API for complex validation scenarios with:
 * <ul>
 *   <li>Functional core for atomic, composable validation rules</li>
 *   <li>Pipeline orchestration for multi-stage validation workflows</li>
 *   <li>Contextual validation across business processes</li>
 *   <li>Fail-fast and fail-over error handling strategies</li>
 * </ul>
 * </p>
 * 
 * <p><b>When to Use ValidatorSuite</b>:</p>
 * <ul>
 *   <li>✅ Multi-field validation in a single workflow</li>
 *   <li>✅ Conditional validation based on object state</li>
 *   <li>✅ Field-level error tracking with context</li>
 *   <li>✅ One-time, context-specific validation</li>
 * </ul>
 * 
 * <p><b>When NOT to Use ValidatorSuite</b>:</p>
 * <ul>
 *   <li>❌ Simple, reusable validators → Use {@link Validator} instead</li>
 *   <li>❌ Reusable validator pipelines → Use {@link ValidatorChain} instead</li>
 * </ul>
 * 
 * <p><b>Example</b>:</p>
 * <pre>{@code
 * // Complex multi-field workflow validation
 * ValidationResult result = ValidatorSuite.checkAll(user)
 *     .on("username").with(usernameValidator)
 *     .on("email").with(emailValidator)
 *     .whenField(User::getAge, age -> age >= 18, "UNDERAGE", "Must be 18+")
 *     .doValidate(
 *         user -> user.isPremium(),
 *         validator -> validator.on("premiumFields").with(premiumValidator)
 *     )
 *     .result();
 * 
 * // Auto-throw on failure (best practice: use result().validateOrThrow())
 * result.validateOrThrow();
 * }</pre>
 *
 * @param <T> Type of the object being validated
 * @see Validator
 * @see ValidatorChain
 * @see ValidationResult
 */
public class ValidatorSuite<T> {
    
    private final T target;
    private final List<ValidationError> errors;
    private String currentField;
    
    private ValidatorSuite(T target) {
        this.target = target;
        this.errors = new ArrayList<>();
    }
    
    /**
     * Start validation for the given target object.
     */
    public static <T> ValidatorSuite<T> checkAll(T target) {
        return new ValidatorSuite<>(target);
    }
    
    /**
     * Start validation with built-in null-check.
     * Automatically fails with a descriptive error if the target is null.
     * This eliminates the need for manual null-checking boilerplate in validators.
     *
     * @param target The object to validate
     * @param targetName A descriptive name for the target (used in error messages)
     * @param <T> Type of the object being validated
     * @return A ValidatorSuite instance (with null error if target is null)
     */
    public static <T> ValidatorSuite<T> checkAllNonNull(T target, String targetName) {
        if (target == null) {
            ValidatorSuite<T> validator = new ValidatorSuite<>(null);
            validator.errors.add(new ValidationError(
                null, 
                "NULL_" + targetName.toUpperCase().replaceAll("\\s+", "_"), 
                targetName + " cannot be null"
            ));
            return validator;
        }
        return new ValidatorSuite<>(target);
    }
    
    /**
     * Set the current field name for subsequent validations.
     */
    public ValidatorSuite<T> on(String fieldName) {
        this.currentField = fieldName;
        return this;
    }
    
    /**
     * Apply a custom validator to the target object.
     */
    public ValidatorSuite<T> with(Validator<T> validator) {
        if (shouldContinue()) {
            ValidationResult result = validator.validate(target);
            if (result.hasErrors()) {
                errors.addAll(result.getErrors());
            }
        }
        return this;
    }
    
    /**
     * Validate a specific field extracted from the target object.
     */
    public <R> ValidatorSuite<T> onField(String fieldName, Function<T, R> extractor, Validator<R> validator) {
        if (shouldContinue()) {
            this.currentField = fieldName;
            R fieldValue = extractor.apply(target);
            ValidationResult result = validator.validate(fieldValue);
            if (result.hasErrors()) {
                errors.addAll(result.getErrors());
            }
        }
        return this;
    }
    
    /**
     * Apply a predicate-based validation with custom error message.
     */
    public ValidatorSuite<T> when(Predicate<T> condition, String errorCode, String errorMessage) {
        if (shouldContinue() && !condition.test(target)) {
            errors.add(new ValidationError(currentField, errorCode, errorMessage));
        }
        return this;
    }
    
    /**
     * Apply a predicate-based validation on a field.
     */
    public <R> ValidatorSuite<T> whenField(
            Function<T, R> extractor, 
            Predicate<R> condition, 
            String errorCode, 
            String errorMessage) {
        if (shouldContinue()) {
            R fieldValue = extractor.apply(target);
            if (!condition.test(fieldValue)) {
                errors.add(new ValidationError(currentField, errorCode, errorMessage));
            }
        }
        return this;
    }
    
    /**
     * Conditional validation: only execute if condition is true.
     */
    public ValidatorSuite<T> doValidate(Predicate<T> condition, ValidatorCallback<T> callback) {
        if (shouldContinue() && condition.test(target)) {
            callback.validate(this);
        }
        return this;
    }
    
    /**
     * Add a custom error manually.
     */
    public ValidatorSuite<T> putError(String errorCode, String errorMessage) {
        errors.add(new ValidationError(currentField, errorCode, errorMessage));
        return this;
    }
    
    /**
     * Execute the validation and return the result.
     * 
     * <p><b>Best Practice</b>: Use {@code result().validateOrThrow()} for auto-throwing behavior
     * instead of calling validateOrThrow() directly on ValidatorSuite.</p>
     * 
     * <p>Example:</p>
     * <pre>{@code
     * // ✅ RECOMMENDED: Follows single responsibility principle
     * ValidatorSuite.checkAll(user)
     *     .on("email").with(emailValidator)
     *     .result()
     *     .validateOrThrow();
     * 
     * // ValidationResult owns the throwing behavior
     * }</pre>
     */
    public ValidationResult result() {
        if (errors.isEmpty()) {
            return ValidationResult.success();
        }
        return ValidationResult.failure(errors);
    }
    
    /**
     * Get the target object being validated.
     */
    public T getTarget() {
        return target;
    }
    
    /**
     * ValidatorSuite ALWAYS collects all errors (no fail-fast).
     * For fail-fast behavior, use ValidatorChain instead.
     */
    private boolean shouldContinue() {
        return true; // Always continue - collect all errors
    }
    
    /**
     * Callback interface for conditional validation blocks.
     */
    @FunctionalInterface
    public interface ValidatorCallback<T> {
        void validate(ValidatorSuite<T> validator);
    }
}
