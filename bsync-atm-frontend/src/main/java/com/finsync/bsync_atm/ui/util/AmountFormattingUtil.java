package com.finsync.bsync_atm.ui.util;

/**
 * Amount formatting and validation utility - now built on generic InputValidator & InputFormatter.
 * Provides amount-specific operations while leveraging reusable validation/formatting patterns.
 */
public class AmountFormattingUtil {
    
    private static final InputValidator AMOUNT_VALIDATOR = InputValidator.amountValidator();
    private static final InputFormatter AMOUNT_FORMATTER = InputFormatter.digitsOnly()
            .chain(InputFormatter.amountFormat());
    
    /**
     * Normalize amount input using generic formatter
     * - Extracts digits
     * - Formats with comma separator
     */
    public static String normalizeAmountInput(String value) {
        return AMOUNT_FORMATTER.format(value);
    }
    
    /**
     * Parse formatted amount string back to numeric value
     * Validates amount > 0
     */
    public static double parseAmountOrThrow(String formattedAmount) throws IllegalArgumentException {
        String digitsOnly = InputFormatter.digitsOnly().format(formattedAmount);
        
        if (digitsOnly.isEmpty()) {
            throw new IllegalArgumentException("Please enter an amount");
        }
        
        try {
            double amount = Double.parseDouble(digitsOnly);
            if (amount <= 0) {
                throw new IllegalArgumentException("Amount must be greater than zero");
            }
            return amount;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid amount format", e);
        }
    }
    
    /**
     * Validate amount without throwing, returns true if valid
     */
    public static boolean isValidAmount(String formattedAmount) {
        try {
            parseAmountOrThrow(formattedAmount);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
