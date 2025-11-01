package logic.util;

import logic.exception.ValidationException;

/**
 * Validator utility for card and input validation.
 * Follows Single Responsibility Principle.
 */
public class ValidationUtil {
    
    /**
     * Validate card number format
     * @param cardNumber Card number to validate
     * @throws ValidationException if invalid
     */
    public static void validateCardNumber(String cardNumber) throws ValidationException {
        if (cardNumber == null || cardNumber.isEmpty()) {
            throw new ValidationException("Card number is required");
        }
        
        // Remove spaces and dashes
        String digitsOnly = cardNumber.replaceAll("[\\s-]", "");
        
        if (!digitsOnly.matches("\\d{16}")) {
            throw new ValidationException("Card number must be 16 digits");
        }
        
        // Luhn algorithm validation
        if (!isValidLuhn(digitsOnly)) {
            throw new ValidationException("Invalid card number (failed Luhn check)");
        }
    }
    
    /**
     * Validate expiry date format and validity
     * @param expiry Expiry date in MM/YYYY or MMYYYY format
     * @throws ValidationException if invalid
     */
    public static void validateExpiry(String expiry) throws ValidationException {
        if (expiry == null || expiry.isEmpty()) {
            throw new ValidationException("Expiry date is required");
        }
        
        // Remove slash
        String digitsOnly = expiry.replaceAll("/", "");
        
        if (!digitsOnly.matches("\\d{6}")) {
            throw new ValidationException("Expiry date must be in MM/YYYY format");
        }
        
        int month = Integer.parseInt(digitsOnly.substring(0, 2));
        int year = Integer.parseInt(digitsOnly.substring(2));
        
        if (month < 1 || month > 12) {
            throw new ValidationException("Invalid month (must be 01-12)");
        }
        
        // Check if expired
        int currentYear = java.time.Year.now().getValue();
        int currentMonth = java.time.LocalDate.now().getMonthValue();
        
        if (year < currentYear || (year == currentYear && month < currentMonth)) {
            throw new ValidationException("Card has expired");
        }
    }
    
    /**
     * Validate CVV format
     * @param cvv CVV to validate
     * @throws ValidationException if invalid
     */
    public static void validateCvv(String cvv) throws ValidationException {
        if (cvv == null || cvv.isEmpty()) {
            throw new ValidationException("CVV is required");
        }
        
        if (!cvv.matches("\\d{3,4}")) {
            throw new ValidationException("CVV must be 3 or 4 digits");
        }
    }
    
    /**
     * Validate PIN format
     * @param pin PIN to validate
     * @throws ValidationException if invalid
     */
    public static void validatePin(String pin) throws ValidationException {
        if (pin == null || pin.isEmpty()) {
            throw new ValidationException("PIN is required");
        }
        
        if (!pin.matches("\\d{4,6}")) {
            throw new ValidationException("PIN must be 4-6 digits");
        }
    }
    
    /**
     * Luhn algorithm for card number validation
     */
    private static boolean isValidLuhn(String cardNumber) {
        int sum = 0;
        boolean alternate = false;
        
        for (int i = cardNumber.length() - 1; i >= 0; i--) {
            int digit = Character.getNumericValue(cardNumber.charAt(i));
            
            if (alternate) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            
            sum += digit;
            alternate = !alternate;
        }
        
        return (sum % 10 == 0);
    }
    
    /**
     * Format card number with spaces
     * Example: 1234567890123456 -> 1234 5678 9012 3456
     */
    public static String formatCardNumber(String cardNumber) {
        String digitsOnly = cardNumber.replaceAll("[^0-9]", "");
        StringBuilder formatted = new StringBuilder();
        
        for (int i = 0; i < digitsOnly.length(); i++) {
            if (i > 0 && i % 4 == 0) {
                formatted.append(" ");
            }
            formatted.append(digitsOnly.charAt(i));
        }
        
        return formatted.toString();
    }
    
    /**
     * Format expiry date
     * Example: 022027 -> 02/2027
     */
    public static String formatExpiry(String expiry) {
        String digitsOnly = expiry.replaceAll("[^0-9]", "");
        
        if (digitsOnly.length() >= 2) {
            String formatted = digitsOnly.substring(0, 2);
            if (digitsOnly.length() > 2) {
                formatted += "/" + digitsOnly.substring(2);
            }
            return formatted;
        }
        
        return digitsOnly;
    }
}
