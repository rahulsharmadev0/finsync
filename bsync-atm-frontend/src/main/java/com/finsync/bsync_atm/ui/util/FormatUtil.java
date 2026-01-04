package com.finsync.bsync_atm.ui.util;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Utility class for common formatting operations in the UI.
 * Follows the Refraction Guidelines:
 * - Stateless (static methods)
 * - Pure functions (no side effects)
 * - Single responsibility
 */
public final class FormatUtil {

    private static final Locale INDIAN_LOCALE = new Locale.Builder().setLanguage("en").setRegion("IN").build();
    private static final NumberFormat CURRENCY_FORMAT = NumberFormat.getNumberInstance(INDIAN_LOCALE);

    private FormatUtil() {
        // Prevent instantiation
    }

    /**
     * Removes all non-digit characters from the input string.
     * Use this for cleaning Account Numbers, Card Numbers, etc.
     */
    public static String cleanDigits(String input) {
        if (input == null) {
            return "";
        }
        return input.replaceAll("[^0-9]", "");
    }

    /**
     * Formats a long amount into a comma-separated string based on Indian Locale.
     * Example: 50000 -> 50,000
     */
    public static String formatAmount(long amount) {
        return CURRENCY_FORMAT.format(amount);
    }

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
        if (amountStr == null || amountStr.isEmpty()) {
            return 0.0;
        }
        try {
            String clean = amountStr.replaceAll(",", "");
            return Double.parseDouble(clean);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * Formats a card number with spaces every 4 digits.
     * Input: 1234567812345678 -> Output: 1234 - 5678 - 1234 - 5678
     * Max length: 16 digits.
     */
    public static String formatCardNumber(String input) {
        return formatInGroups(input, 4, " - ", 16);
    }

    public static String formatAccountNumber(String input) {
        return formatInGroups(input, 4, " - ", 18);
    }

    public static String formatIfsc(String input) {
        return formatInGroups(input, 4, " ", 11);
    }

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
        String digits = cleanDigits(input);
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
    }
}
