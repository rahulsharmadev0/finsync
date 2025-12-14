package com.finsync.bsync_atm.ui.util;

import java.text.NumberFormat;
import java.util.Locale;

public class FormatUtil {

    private static final NumberFormat CURRENCY_FORMATTER;

    static {
        // Use Indian Locale for ₹ and formatting (1,00,000.00)
        Locale indiaLocale = new Locale("en", "IN");
        CURRENCY_FORMATTER = NumberFormat.getCurrencyInstance(indiaLocale);
    }

    /**
     * Formats the amount with the currency symbol and proper commas.
     * Example: ₹ 1,23,456.00
     * 
     * @param amount the double value to format
     * @return formatted string
     */
    public static String formatAmount(double amount) {
        return CURRENCY_FORMATTER.format(amount);
    }
}
