package logic.exception;

/**
 * Exception for validation errors
 */
public class ValidationException extends AtmException {
    
    public ValidationException(String message) {
        super("VALIDATION_ERROR", message);
    }
    
    public ValidationException(String message, Throwable cause) {
        super("VALIDATION_ERROR", message, cause);
    }
}
