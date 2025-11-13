



package com.finsync.bsync_atm.logic.validation;

import com.rahulsharmadev.validatorsuite.core.*;
import com.finsync.bsync_atm.logic.dto.AuthInitDto;
import com.finsync.bsync_atm.logic.dto.PinVerificationDto;
import com.finsync.bsync_atm.logic.dto.SessionEndDto;import java.time.LocalDate;
import java.time.Year;

/**
 * Banking Validators using ValidatorSuite Framework
 * Follows SOLID principles with atomic, reusable validators
 * Reduces validation code by 60-70% compared to traditional approach
 */
public class BankingValidators {

    // ========== ATOMIC VALIDATORS (Single Responsibility) ==========
    
    /**
     * Validates string is not null or empty
     */
    public static final Validator<String> NOT_EMPTY = value ->
        value != null && !value.trim().isEmpty()
            ? ValidationResult.success()
            : ValidationResult.failure(
                new ValidationError("value", "EMPTY", "Value cannot be empty")
            );
    
    /**
     * Validates string contains only digits
     */
    public static final Validator<String> DIGITS_ONLY = value ->
        value != null && value.matches("\\d+")
            ? ValidationResult.success()
            : ValidationResult.failure(
                new ValidationError("value", "NOT_DIGITS", "Must contain only digits")
            );
    
    /**
     * Validates exact length
     */
    public static Validator<String> exactLength(int length, String fieldName) {
        return value -> {
            String digitsOnly = value != null ? value.replaceAll("[^0-9]", "") : "";
            return digitsOnly.length() == length
                ? ValidationResult.success()
                : ValidationResult.failure(
                    new ValidationError(fieldName, "INVALID_LENGTH", 
                        fieldName + " must be " + length + " digits")
                );
        };
    }
    
    /**
     * Validates length range
     */
    public static Validator<String> lengthRange(int min, int max, String fieldName) {
        return value -> {
            int len = value != null ? value.length() : 0;
            return len >= min && len <= max
                ? ValidationResult.success()
                : ValidationResult.failure(
                    new ValidationError(fieldName, "INVALID_LENGTH",
                        fieldName + " must be " + min + "-" + max + " characters")
                );
        };
    }
    
    // ========== BANKING-SPECIFIC VALIDATORS ==========
    
    /**
     * Validates card number using Luhn algorithm
     */
    public static final Validator<String> CARD_NUMBER_LUHN = value -> {
        String digitsOnly = value != null ? value.replaceAll("[\\s-]", "") : "";
        
        if (digitsOnly.length() != 16) {
            return ValidationResult.failure(
                new ValidationError("cardNumber", "INVALID_LENGTH", "Card number must be 16 digits")
            );
        }
        
        if (!isValidLuhn(digitsOnly)) {
            return ValidationResult.failure(
                new ValidationError("cardNumber", "INVALID_LUHN", "Invalid card number (failed Luhn check)")
            );
        }
        
        return ValidationResult.success();
    };
    
    /**
     * Validates expiry date format and validity
     */
    public static final Validator<String> EXPIRY_DATE = value -> {
        if (value == null || value.isEmpty()) {
            return ValidationResult.failure(
                new ValidationError("expiry", "EMPTY", "Expiry date is required")
            );
        }
        
        String digitsOnly = value.replaceAll("/", "");
        
        if (!digitsOnly.matches("\\d{6}")) {
            return ValidationResult.failure(
                new ValidationError("expiry", "INVALID_FORMAT", "Expiry must be in MM/YYYY format")
            );
        }
        
        int month = Integer.parseInt(digitsOnly.substring(0, 2));
        int year = Integer.parseInt(digitsOnly.substring(2));
        
        if (month < 1 || month > 12) {
            return ValidationResult.failure(
                new ValidationError("expiry", "INVALID_MONTH", "Invalid month (must be 01-12)")
            );
        }
        
        int currentYear = Year.now().getValue();
        int currentMonth = LocalDate.now().getMonthValue();
        
        if (year < currentYear || (year == currentYear && month < currentMonth)) {
            return ValidationResult.failure(
                new ValidationError("expiry", "EXPIRED", "Card has expired")
            );
        }
        
        return ValidationResult.success();
    };
    
    // ========== REUSABLE VALIDATOR CHAINS ==========
    
    /**
     * Card number validator (without transformation)
     */
    public static final Validator<String> CARD_NUMBER_VALIDATOR = ValidatorChain.<String>of()
        .add(NOT_EMPTY)
        .add(CARD_NUMBER_LUHN)
        .failFast();
    
    /**
     * Complete card number validator with cleaning
     * Removes spaces/dashes and validates 16 digits + Luhn
     */
    public static final ValidatingTransformer<String> CARD_NUMBER = 
        CARD_NUMBER_VALIDATOR.withCleaner(card -> card != null ? card.replaceAll("[\\s-]", "") : "");
    
    /**
     * CVV validator (3-4 digits)
     */
    public static final Validator<String> CVV = ValidatorChain.<String>of()
        .add(NOT_EMPTY)
        .add(value -> value.matches("\\d{3,4}")
            ? ValidationResult.success()
            : ValidationResult.failure(
                new ValidationError("cvv", "INVALID_FORMAT", "CVV must be 3-4 digits")
            ))
        .failFast();
    
    /**
     * PIN validator (4-6 digits)
     */
    public static final Validator<String> PIN = ValidatorChain.<String>of()
        .add(NOT_EMPTY)
        .add(value -> value.matches("\\d{4,6}")
            ? ValidationResult.success()
            : ValidationResult.failure(
                new ValidationError("pin", "INVALID_FORMAT", "PIN must be 4-6 digits")
            ))
        .failFast();
    
    /**
     * ATM ID validator (alphanumeric, 5-20 chars)
     */
    public static final Validator<String> ATM_ID = ValidatorChain.<String>of()
        .add(NOT_EMPTY)
        .add(lengthRange(5, 20, "ATM ID"))
        .add(value -> value.matches("[A-Za-z0-9-_]+")
            ? ValidationResult.success()
            : ValidationResult.failure(
                new ValidationError("atmId", "INVALID_FORMAT", "ATM ID must be alphanumeric")
            ))
        .failOver(); // Collect all errors
    
    /**
     * Session token validator (JWT-like format)
     */
    public static final Validator<String> SESSION_TOKEN = ValidatorChain.<String>of()
        .add(NOT_EMPTY)
        .add(lengthRange(20, 500, "Session token"))
        .failFast();
    
    
    // ========== HELPER METHODS ==========
    
    /**
     * Luhn algorithm implementation for card validation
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
     * Format card number with spaces (for display)
     * Example: 1234567890123456 -> 1234 5678 9012 3456
     */
    public static String formatCardNumber(String cardNumber) {
        String digitsOnly = cardNumber != null ? cardNumber.replaceAll("[^0-9]", "") : "";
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
     * Format expiry date (for display)
     * Example: 022027 -> 02/2027
     */
    public static String formatExpiry(String expiry) {
        String digitsOnly = expiry != null ? expiry.replaceAll("[^0-9]", "") : "";
        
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