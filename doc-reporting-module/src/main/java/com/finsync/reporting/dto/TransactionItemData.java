package com.finsync.reporting.dto;

import java.math.BigDecimal;

/**
 * DTO representing a single transaction item in a transaction statement.
 * Immutable record for thread-safety and clarity.
 */
public record TransactionItemData(
        String date,
        String narration,
        String referenceNumber,
        String transactionType,
        BigDecimal amount,
        BigDecimal balance) {
    public TransactionItemData {
        // Compact constructor for validation if needed
        if (date == null || date.isBlank()) {
            throw new IllegalArgumentException("Date cannot be null or blank");
        }
    }

    // JavaBean Getters for JasperReports compatibility
    public String getDate() {
        return date;
    }

    public String getNarration() {
        return narration;
    }

    public String getReferenceNumber() {
        return referenceNumber;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getBalance() {
        return balance;
    }
}
