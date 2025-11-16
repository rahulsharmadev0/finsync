package com.rahulsharmadev.validatorsuite.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Composable validator chain that combines multiple atomic validators into a reusable pipeline.
 * 
 * <p><b>Architecture Layer</b>: ORCHESTRATION LAYER (Composite Pattern + Strategy Pattern)</p>
 * 
 * <p><b>Single Responsibility</b>: Sequential execution of atomic validators with fail-fast/fail-over control.</p>
 * 
 * <p><b>Design Philosophy</b>:</p>
 * <ul>
 *   <li>✅ <b>Composable</b>: Chains validators into a single unit</li>
 *   <li>✅ <b>Reusable</b>: Define once, use multiple times</li>
 *   <li>✅ <b>Configurable</b>: Supports fail-fast/fail-over modes</li>
 *   <li>✅ <b>Type-Safe</b>: Generics ensure type correctness</li>
 *   <li>✅ <b>Implements Validator</b>: Can be used anywhere a Validator is expected</li>
 * </ul>
 * 
 * <p><b>SOLID Principles</b>:</p>
 * <ul>
 *   <li><b>S</b>RP: Only responsible for orchestrating validators</li>
 *   <li><b>O</b>CP: Add new validators without modifying existing code</li>
 *   <li><b>L</b>SP: Substitutable for Validator interface</li>
 *   <li><b>I</b>SP: Exposes only necessary methods (add, failFast, failOver)</li>
 *   <li><b>D</b>IP: Depends on Validator abstraction, not concrete implementations</li>
 * </ul>
 * 
 * <p><b>When to Use ValidatorChain</b>:</p>
 * <ul>
 *   <li>✅ Creating reusable validator pipelines</li>
 *   <li>✅ Need fail-fast/fail-over control</li>
 *   <li>✅ Composing 3+ validators</li>
 *   <li>✅ Building domain-specific validator libraries</li>
 * </ul>
 * 
 * <p><b>When NOT to Use ValidatorChain</b>:</p>
 * <ul>
 *   <li>❌ Simple 2-validator composition → Use {@code Validator.and()} instead</li>
 *   <li>❌ Multi-field workflow validation → Use {@link ValidatorSuite} instead</li>
 * </ul>
 * 
 * <p><b>Example - Reusable Pipeline</b>:</p>
 * <pre>{@code
 * // Define a reusable validator pipeline
 * Validator<String> strictPasswordValidator = ValidatorChain.<String>of()
 *     .add(notEmptyValidator)
 *     .add(minLength8Validator)
 *     .add(hasUpperCaseValidator)
 *     .add(hasSpecialCharValidator)
 *     .failFast();  // Stop on first error
 * 
 * // Use the pipeline multiple times
 * ValidationResult result1 = strictPasswordValidator.validate(password1);
 * ValidationResult result2 = strictPasswordValidator.validate(password2);
 * 
 * // Can be used anywhere Validator<String> is expected
 * ValidatorSuite.checkAll(user)
 *     .on("password")
 *     .with(strictPasswordValidator) // ValidatorChain IS a Validator!
 *     .result();
 * }</pre>
 * 
 * <p><b>Fail-Fast vs Fail-Over</b>:</p>
 * <pre>{@code
 * // Fail-Fast: Stop on first error (default behavior for chains)
 * Validator<String> failFast = ValidatorChain.<String>of()
 *     .add(validator1)
 *     .add(validator2)
 *     .failFast();
 * 
 * // Fail-Over: Collect all errors
 * Validator<String> failOver = ValidatorChain.<String>of()
 *     .add(validator1)
 *     .add(validator2)
 *     .failOver();
 * }</pre>
 *
 * @param <T> Type of the value being validated
 * @see Validator
 * @see ValidatorSuite
 * @see ValidationResult
 */
public class ValidatorChain<T> implements Validator<T> {
    
    private final List<Validator<T>> validators = new ArrayList<>();
    private boolean failFast = false;
    
    /**
     * Creates an empty validator chain.
     */
    private ValidatorChain() {
    }
    
    /**
     * Creates a new validator chain.
     *
     * @param <T> Type of the value being validated
     * @return A new ValidatorChain instance
     */
    public static <T> ValidatorChain<T> of() {
        return new ValidatorChain<>();
    }
    
    /**
     * Adds a validator to the chain.
     *
     * @param validator The validator to add
     * @return This chain for method chaining
     */
    public ValidatorChain<T> add(Validator<T> validator) {
        if (validator != null) {
            validators.add(validator);
        }
        return this;
    }
    
    /**
     * Configures the chain to stop on the first validation error (fail-fast mode).
     * When fail-fast is enabled, the chain stops executing as soon as any validator fails.
     *
     * @return This chain for method chaining
     */
    public ValidatorChain<T> failFast() {
        this.failFast = true;
        return this;
    }
    
    /**
     * Configures the chain to collect all validation errors (fail-over mode).
     * When fail-over is enabled, all validators are executed even if some fail.
     *
     * @return This chain for method chaining
     */
    public ValidatorChain<T> failOver() {
        this.failFast = false;
        return this;
    }
    
    /**
     * Validates the value by executing all validators in the chain.
     * Behavior depends on fail-fast/fail-over configuration.
     *
     * @param value The value to validate
     * @return ValidationResult containing all errors (if any)
     */
    @Override
    public ValidationResult validate(T value) {
        List<ValidationError> allErrors = new ArrayList<>();
        
        for (Validator<T> validator : validators) {
            ValidationResult result = validator.validate(value);
            if (result.hasErrors()) {
                allErrors.addAll(result.getErrors());
                if (failFast) {
                    break;
                }
            }
        }
        
        return allErrors.isEmpty() 
            ? ValidationResult.success() 
            : ValidationResult.failure(allErrors);
    }
    
    /**
     * Gets the number of validators in this chain.
     *
     * @return The number of validators
     */
    public int size() {
        return validators.size();
    }
    
    /**
     * Checks if this chain is empty (has no validators).
     *
     * @return true if the chain has no validators, false otherwise
     */
    public boolean isEmpty() {
        return validators.isEmpty();
    }
}
