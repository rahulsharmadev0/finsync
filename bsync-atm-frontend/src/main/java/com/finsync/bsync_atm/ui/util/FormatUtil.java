package com.finsync.bsync_atm.ui.util;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Core formatting utility for ATM application.
 * Provides low-level formatting functions (amount, numbers, dates).
 * For input normalization and complex formatting chains, use InputFormatter.
 * 
 * Follows Refraction Guidelines:
 * - Stateless (static methods)
 * - Pure functions (no side effects)
 * - Single responsibility (formatting only, no validation)
 */
public final class FormatUtil {

    private static final Locale INDIAN_LOCALE = new Locale.Builder().setLanguage("en").setRegion("IN").build();
    private static final NumberFormat CURRENCY_FORMAT = NumberFormat.getNumberInstance(INDIAN_LOCALE);

    private FormatUtil() {
        // Prevent instantiation
    }

    /**
     * Removes all non-digit characters from the input string.
     * Delegates to InputFormatter for consistency.
     */
    public static String cleanDigits(String input) {
        return InputFormatter.digitsOnly().format(input);
    }

    /**
     * Formats a long amount into a comma-separated string based on Indian Locale.
     * Example: 50000 -> 50,000
     */
    public static String formatAmount(long amount) {
        return CURRENCY_FORMAT.format(amount);
    }

    /**
     * Formats a string amount (extracts digits and formats)
     */
    public static String formatAmount(String amount) {
        return CURRENCY_FORMAT.format(parseAmount(amount));
    }

    /**
     * Formats a double amount into a comma-separated string based on Indian Locale.
     */
    public static String formatAmount(double amount) {
        return CURRENCY_FORMAT.format(amount);
    }

    /**
     * Parses a string amount (potentially with commas) into a double.
     * Returns 0.0 if parsing fails.
     */
    public static double parseAmount(String amountStr) {
        return InputFormatter.parseNumeric(amountStr, 0.0);
    }

    /**
     * Formats a card number with separators.
     * Uses InputFormatter chaining for composability.
     */
    public static String formatCardNumber(String input) {
        return InputFormatter.cardNumberFormat().format(input);
    }

    /**
     * Formats an account number with separators.
     */
    public static String formatAccountNumber(String input) {
        return InputFormatter.accountNumberFormat().format(input);
    }

    /**
     * Formats an IFSC code.
     */
    public static String formatIfsc(String input) {
        return InputFormatter.ifscFormat().format(input);
    }

    /**
     * Generic formatter for grouping digits with separator.
     */
    public static String formatInGroups(String input, int groupSize, String separator, int maxLength) {
        String digits = cleanDigits(input);
        String truncated = digits.length() > maxLength ? digits.substring(0, maxLength) : digits;
        return truncated.replaceAll("(.{" + groupSize + "})(?!$)", "$1" + separator);
    }

    /**
     * Formats expiry date as MM/YYYY.
     * Input: 122025 -> Output: 12/2025
     */
    public static String formatExpiry(String input) {
        return InputFormatter.expiryDateFormat().format(input);
    }
}
