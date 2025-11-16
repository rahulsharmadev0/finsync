package com.rahulsharmadev.validatorsuite.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Holds validation results including success status and error messages.
 * 
 * <p><b>Architecture Layer</b>: RESULT LAYER (Value Object Pattern)</p>
 * 
 * <p><b>Single Responsibility</b>: Represent validation outcome with success/failure state and errors.</p>
 * 
 * <p><b>Design Philosophy</b>:</p>
 * <ul>
 *   <li>✅ <b>Immutable</b>: Thread-safe, cannot be modified after creation</li>
 *   <li>✅ <b>Value Object</b>: Represents a value, not an entity</li>
 *   <li>✅ <b>Type-Safe</b>: Boolean flag + errors list</li>
 *   <li>✅ <b>Defensive Copy</b>: Errors list is unmodifiable</li>
 *   <li>✅ <b>Query Methods</b>: Provides convenient accessors</li>
 * </ul>
 * 
 * <p><b>SOLID Principles</b>:</p>
 * <ul>
 *   <li><b>S</b>RP: Only represents validation outcome</li>
 *   <li><b>O</b>CP: Extensible through exception mapping</li>
 *   <li><b>L</b>SP: Not applicable (concrete class)</li>
 *   <li><b>I</b>SP: Minimal query interface</li>
 *   <li><b>D</b>IP: No dependencies</li>
 * </ul>
 * 
 * <p><b>Best Practice - Auto-Throwing</b>:</p>
 * <pre>{@code
 * // ✅ RECOMMENDED: Use validateOrThrow() on ValidationResult
 * ValidatorSuite.checkAll(user)
 *     .on("email").with(emailValidator)
 *     .result()
 *     .validateOrThrow(); // ValidationResult owns the throwing behavior
 * 
 * // Custom exception mapping
 * result.validateOrThrow(r -> new CustomException(r.getAllErrorMessages()));
 * }</pre>
 * 
 * @see ValidationError
 * @see ValidationException
 * @see Validator
 */
public class ValidationResult {
    
    /**
     * Singleton instance for success case to reduce memory allocation.
     * Since success results are immutable and stateless (no errors),
     * we can safely reuse a single instance across all validations.
     * 
     * Memory savings: ~40 bytes per validation (object header + empty list)
     * High-frequency validations benefit significantly from this optimization.
     */
    private static final ValidationResult SUCCESS = new ValidationResult(true, Collections.emptyList());
    
    private final boolean valid;
    private final List<ValidationError> errors;
    
    // Cached error message for lazy computation
    private transient String cachedAllErrorMessages;
    
    private ValidationResult(boolean valid, List<ValidationError> errors) {
        this.valid = valid;
        // Optimization: Avoid defensive copy for empty lists
        if (errors == null || errors.isEmpty()) {
            this.errors = Collections.emptyList();
        } else if (errors.size() == 1) {
            // Single error - use immutable singleton list (saves ArrayList overhead)
            this.errors = Collections.singletonList(errors.get(0));
        } else {
            // Multiple errors - defensive copy required
            this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
        }
    }
    
    /**
     * Returns a singleton success result.
     * Memory-optimized: reuses the same instance for all success cases.
     */
    public static ValidationResult success() {
        return SUCCESS;
    }
    
    /**
     * Creates a failure result with a single error.
     * Memory-optimized: uses Collections.singletonList internally.
     */
    public static ValidationResult failure(ValidationError error) {
        // Pass as singleton list - constructor will optimize this
        return new ValidationResult(false, Collections.singletonList(error));
    }
    
    /**
     * Creates a failure result with multiple errors.
     * Memory-optimized: defensive copy only when necessary.
     */
    public static ValidationResult failure(List<ValidationError> errors) {
        return new ValidationResult(false, errors);
    }
    
    /**
     * Returns success if condition is true, otherwise a failure with the given error.
     *
     * @param condition validation condition
     * @param error error to use when condition is false
     * @return success or failure result
     */
    public static ValidationResult of(boolean condition, ValidationError error) {
        return condition ? SUCCESS : failure(error);
    }

    /**
     * Returns success if condition is true, otherwise a failure created from the provided fields.
     *
     * @param condition validation condition
     * @param field field name (nullable)
     * @param errorCode error code
     * @param message error message
     * @return success or failure result
     */
    public static ValidationResult of(boolean condition, String field, String errorCode, String message) {
        return condition ? SUCCESS : failure(new ValidationError(field, errorCode, message));
    }
    
    public boolean isValid() {
        return valid;
    }
    
    public boolean hasErrors() {
        return !valid;
    }
    
    /**
     * Returns the list of validation errors.
     * Memory-optimized: errors list is already immutable, no wrapping needed.
     */
    public List<ValidationError> getErrors() {
        return errors; // Already immutable from constructor
    }
    
    public String getFirstErrorMessage() {
        return errors.isEmpty() ? null : errors.get(0).getMessage();
    }
    
    /**
     * Returns all error messages concatenated with semicolons.
     * Memory-optimized: caches the result to avoid repeated string concatenation.
     * 
     * Performance: O(1) after first call, O(n) on first call.
     */
    public String getAllErrorMessages() {
        if (cachedAllErrorMessages != null) {
            return cachedAllErrorMessages;
        }
        
        if (errors.isEmpty()) {
            cachedAllErrorMessages = "";
            return cachedAllErrorMessages;
        }
        
        // Single error - no StringBuilder needed
        if (errors.size() == 1) {
            cachedAllErrorMessages = errors.get(0).getMessage();
            return cachedAllErrorMessages;
        }
        
        // Multiple errors - use StringBuilder
        // Pre-size StringBuilder to reduce allocations (average message ~50 chars)
        StringBuilder sb = new StringBuilder(errors.size() * 50);
        for (int i = 0; i < errors.size(); i++) {
            sb.append(errors.get(i).getMessage());
            if (i < errors.size() - 1) {
                sb.append("; ");
            }
        }
        cachedAllErrorMessages = sb.toString();
        return cachedAllErrorMessages;
    }
    
    /**
     * Throws ValidationException if this result has errors.
     * This is a convenience method to eliminate manual error checking.
     *
     * @throws ValidationException if validation failed
     */
    public void validateOrThrow() throws ValidationException {
        if (hasErrors()) {
            throw new ValidationException(this);
        }
    }
    
    /**
     * Throws a custom exception if this result has errors.
     * This allows consumers to map validation errors to their own exception types.
     *
     * @param <E> The exception type
     * @param exceptionMapper Function that maps ValidationResult to an exception
     * @throws E if validation failed
     */
    public <E extends Exception> void validateOrThrow(
            java.util.function.Function<ValidationResult, E> exceptionMapper) throws E {
        if (hasErrors()) {
            throw exceptionMapper.apply(this);
        }
    }
    
    /**
     * Returns a string representation of this validation result.
     * Memory-optimized: efficient string building.
     */
    @Override
    public String toString() {
        if (valid) {
            return "ValidationResult{valid=true, errors=[]}";
        }
        return "ValidationResult{valid=false, errors=" + errors + "}";
    }
}
