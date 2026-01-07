package com.finsync.bsync_atm.ui.util;

import java.util.function.Function;

/**
 * Generic input formatting and normalization framework.
 * Provides composable formatters for all input types across the application.
 * 
 * Features:
 * - Chainable formatters for multi-step transformations
 * - Predefined formatters for common ATM fields
 * - Custom transformation functions
 * - Safe parsing with fallback values
 */
public class InputFormatter {

    private final Function<String, String> formatter;
    private final String formatterName;

    private InputFormatter(Function<String, String> formatter, String name) {
        this.formatter = formatter;
        this.formatterName = name;
    }

    /**
     * Apply formatter to input
     */
    public String format(String input) {
        if (input == null) {
            return "";
        }
        return formatter.apply(input);
    }

    /**
     * Chain multiple formatters together
     */
    public InputFormatter chain(InputFormatter next) {
        return new InputFormatter(
                input -> next.format(this.format(input)),
                this.formatterName + " -> " + next.formatterName
        );
    }

    /**
     * Predefined formatters for common ATM fields
     */

    /** Extracts only digits from input */
    public static InputFormatter digitsOnly() {
        return new InputFormatter(
                input -> input.replaceAll("[^0-9]", ""),
                "DigitsOnly"
        );
    }

    /** Limits input to specified length */
    public static InputFormatter maxLength(int length) {
        return new InputFormatter(
                input -> input.length() > length ? input.substring(0, length) : input,
                "MaxLength(" + length + ")"
        );
    }

    /** Formats amount with comma separator (1000 -> 1,000) */
    public static InputFormatter amountFormat() {
        return new InputFormatter(
                input -> {
                    String digits = input.replaceAll("[^0-9]", "");
                    if (digits.isEmpty()) return "";
                    try {
                        long amount = Long.parseLong(digits);
                        return FormatUtil.formatAmount(amount);
                    } catch (NumberFormatException e) {
                        return digits;
                    }
                },
                "AmountFormat"
        );
    }

    /** Formats card number with groups and separators */
    public static InputFormatter cardNumberFormat() {
        return digitsOnly()
                .chain(maxLength(16))
                .chain(new InputFormatter(
                        input -> input.replaceAll("(.{4})(?!$)", "$1 - "),
                        "CardFormat"
                ));
    }

    /** Formats account number with groups and separators */
    public static InputFormatter accountNumberFormat() {
        return digitsOnly()
                .chain(maxLength(18))
                .chain(new InputFormatter(
                        input -> input.replaceAll("(.{4})(?!$)", "$1 - "),
                        "AccountFormat"
                ));
    }

    /** Formats IFSC code (uppercase, digits/letters only) */
    public static InputFormatter ifscFormat() {
        return new InputFormatter(
                input -> {
                    String cleaned = input.toUpperCase().replaceAll("[^A-Z0-9]", "");
                    return cleaned.length() > 11 ? cleaned.substring(0, 11) : cleaned;
                },
                "IFSCFormat"
        );
    }

    /** Formats expiry date as MM/YYYY */
    public static InputFormatter expiryDateFormat() {
        return new InputFormatter(
                input -> {
                    String digits = input.replaceAll("[^0-9]", "");
                    if (digits.length() > 6) {
                        digits = digits.substring(0, 6);
                    }
                    if (digits.length() >= 2) {
                        String formatted = digits.substring(0, 2);
                        if (digits.length() > 2) {
                            formatted += "/" + digits.substring(2);
                        }
                        return formatted;
                    }
                    return digits;
                },
                "ExpiryDateFormat"
        );
    }

    /** Converts to uppercase */
    public static InputFormatter uppercase() {
        return new InputFormatter(String::toUpperCase, "Uppercase");
    }

    /** Converts to lowercase */
    public static InputFormatter lowercase() {
        return new InputFormatter(String::toLowerCase, "Lowercase");
    }

    /** Trims whitespace */
    public static InputFormatter trim() {
        return new InputFormatter(String::trim, "Trim");
    }

    /** Custom formatter with lambda */
    public static InputFormatter custom(Function<String, String> fn, String name) {
        return new InputFormatter(fn, name);
    }

    /**
     * Parse formatted input to numeric value with fallback
     */
    public static double parseNumeric(String input, double fallback) {
        try {
            String digits = input.replaceAll("[^0-9]", "");
            return digits.isEmpty() ? fallback : Double.parseDouble(digits);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /**
     * Parse formatted input to long with fallback
     */
    public static long parseLong(String input, long fallback) {
        try {
            String digits = input.replaceAll("[^0-9]", "");
            return digits.isEmpty() ? fallback : Long.parseLong(digits);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    public String toString() {
        return "InputFormatter{" + formatterName + "}";
    }
}
