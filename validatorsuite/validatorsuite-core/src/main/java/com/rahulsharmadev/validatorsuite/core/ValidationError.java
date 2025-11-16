package com.rahulsharmadev.validatorsuite.core;

/**
 * Represents a single validation error with field, error code, and message.
 * 
 * <p><b>Architecture Layer</b>: RESULT LAYER (Value Object Pattern)</p>
 * 
 * <p><b>Single Responsibility</b>: Hold field, error code, and message for a single error.</p>
 * 
 * <p><b>Design Philosophy</b>:</p>
 * <ul>
 *   <li>✅ <b>Immutable</b>: Cannot be modified after creation</li>
 *   <li>✅ <b>Self-Contained</b>: All error information in one object</li>
 *   <li>✅ <b>Structured</b>: Separates code from message</li>
 *   <li>✅ <b>Optional Field</b>: Supports field-level and object-level errors</li>
 *   <li>✅ <b>String Representation</b>: Human-readable toString()</li>
 * </ul>
 * 
 * <p><b>Example - Field-Level Error</b>:</p>
 * <pre>{@code
 * ValidationError fieldError = new ValidationError(
 *     "email", 
 *     "INVALID_FORMAT", 
 *     "Email format is invalid"
 * );
 * }</pre>
 * 
 * <p><b>Example - Object-Level Error</b>:</p>
 * <pre>{@code
 * ValidationError objectError = new ValidationError(
 *     "BUSINESS_RULE_VIOLATION", 
 *     "User cannot have premium features without subscription"
 * );
 * }</pre>
 * 
 * @see ValidationResult
 * @see ValidationException
 */
public class ValidationError {
    
    private final String field;
    private final String errorCode;
    private final String message;
    
    public ValidationError(String field, String errorCode, String message) {
        this.field = field;
        this.errorCode = errorCode;
        this.message = message;
    }
    
    public ValidationError(String errorCode, String message) {
        this(null, errorCode, message);
    }
    
    public String getField() {
        return field;
    }
    
    public String getErrorCode() {
        return errorCode;
    }
    
    public String getMessage() {
        return message;
    }
    
    @Override
    public String toString() {
        if (field != null) {
            return String.format("[%s] %s: %s", errorCode, field, message);
        }
        return String.format("[%s] %s", errorCode, message);
    }
}
