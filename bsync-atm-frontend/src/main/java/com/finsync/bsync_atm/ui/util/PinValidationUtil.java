package com.finsync.bsync_atm.ui.util;

/**
 * PIN validation utility - now built on generic InputValidator framework.
 * Provides PIN-specific validation while leveraging reusable validation patterns.
 */
public class PinValidationUtil {
    
    private static final int MAX_PIN_LENGTH = 4;
    private static final InputValidator PIN_VALIDATOR = InputValidator.pinValidator();

    /**
     * Normalize PIN input using generic formatter
     * - Extracts only digits
     * - Limits to MAX_PIN_LENGTH
     */
    public static String normalizePinInput(String value) {
        return InputFormatter.digitsOnly()
                .chain(InputFormatter.maxLength(MAX_PIN_LENGTH))
                .format(value);
    }
    
    /**
     * Validate if PIN meets requirements (4 digits)
     */
    public static boolean isValidPin(String pin) {
        return PIN_VALIDATOR.isValid(pin);
    }
    
    /**
     * Validate and throw exception if invalid
     */
    public static void validatePinOrThrow(String pin) throws IllegalArgumentException {
        PIN_VALIDATOR.validateOrThrow(pin);
    }
}
