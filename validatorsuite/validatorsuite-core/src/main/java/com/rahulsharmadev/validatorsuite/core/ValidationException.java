package com.rahulsharmadev.validatorsuite.core;

/**
 * Exception thrown when validation fails.
 * 
 * <p><b>Architecture Layer</b>: RESULT LAYER (Exception Translation Pattern)</p>
 * 
 * <p><b>Single Responsibility</b>: Wrap ValidationResult in exception form.</p>
 * 
 * <p><b>Design Philosophy</b>:</p>
 * <ul>
 *   <li>✅ <b>Unchecked</b>: Runtime exception for validation errors</li>
 *   <li>✅ <b>Rich Context</b>: Preserves ValidationResult</li>
 *   <li>✅ <b>Message Aggregation</b>: Combines all error messages</li>
 *   <li>✅ <b>Retrievable</b>: Can extract ValidationResult from exception</li>
 *   <li>✅ <b>Standard</b>: Follows Java exception conventions</li>
 * </ul>
 * 
 * <p><b>Example - Auto-Throwing</b>:</p>
 * <pre>{@code
 * // Throw from ValidationResult
 * ValidationResult result = validator.validate(value);
 * result.validateOrThrow(); // Throws ValidationException if has errors
 * 
 * // Catch and extract
 * try {
 *     result.validateOrThrow();
 * } catch (ValidationException e) {
 *     ValidationResult result = e.getValidationResult();
 *     List<ValidationError> errors = result.getErrors();
 * }
 * }</pre>
 * 
 * @see ValidationResult
 * @see ValidationError
 */
public class ValidationException extends RuntimeException {
    
    private final ValidationResult validationResult;
    
    /**
     * Creates a ValidationException with a simple message.
     *
     * @param message The error message
     */
    public ValidationException(String message) {
        super(message);
        this.validationResult = null;
    }
    
    /**
     * Creates a ValidationException with a message and cause.
     *
     * @param message The error message
     * @param cause The underlying cause
     */
    public ValidationException(String message, Throwable cause) {
        super(message, cause);
        this.validationResult = null;
    }
    
    /**
     * Creates a ValidationException from a ValidationResult.
     *
     * @param result The validation result containing errors
     */
    public ValidationException(ValidationResult result) {
        super(result.getAllErrorMessages());
        this.validationResult = result;
    }
    
    /**
     * Gets the validation result that caused this exception.
     *
     * @return The validation result, or null if not available
     */
    public ValidationResult getValidationResult() {
        return validationResult;
    }
}
