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
    
    private final boolean valid;
    private final List<ValidationError> errors;
    
    private ValidationResult(boolean valid, List<ValidationError> errors) {
        this.valid = valid;
        this.errors = errors != null ? new ArrayList<>(errors) : new ArrayList<>();
    }
    
    public static ValidationResult success() {
        return new ValidationResult(true, Collections.emptyList());
    }
    
    public static ValidationResult failure(ValidationError error) {
        List<ValidationError> errors = new ArrayList<>();
        errors.add(error);
        return new ValidationResult(false, errors);
    }
    
    public static ValidationResult failure(List<ValidationError> errors) {
        return new ValidationResult(false, errors);
    }
    
    public boolean isValid() {
        return valid;
    }
    
    public boolean hasErrors() {
        return !valid;
    }
    
    public List<ValidationError> getErrors() {
        return Collections.unmodifiableList(errors);
    }
    
    public String getFirstErrorMessage() {
        return errors.isEmpty() ? null : errors.get(0).getMessage();
    }
    
    public String getAllErrorMessages() {
        if (errors.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < errors.size(); i++) {
            sb.append(errors.get(i).getMessage());
            if (i < errors.size() - 1) {
                sb.append("; ");
            }
        }
        return sb.toString();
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
    
    @Override
    public String toString() {
        return "ValidationResult{valid=" + valid + ", errors=" + errors + "}";
    }
}
