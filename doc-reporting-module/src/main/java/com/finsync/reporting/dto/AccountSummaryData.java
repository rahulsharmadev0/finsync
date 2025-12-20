package com.finsync.reporting.dto;

import java.math.BigDecimal;

/**
 * DTO representing account summary data for PDF generation.
 * Immutable record for thread-safety.
 */
public record AccountSummaryData(
        String accountNumber,
        String accountHolderName,
        String accountType,
        String accountStatus,
        String address,
        BigDecimal currentBalance,
        BigDecimal holdAmount,
        BigDecimal availableBalance,
        String currency,
        String openedAt,
        String closedAt,
        String branchName,
        String ifscCode,
        String branchAddress,
        String branchPhone,
        String branchEmail,
        Boolean nomineeRegistered,
        Integer linkedCardsCount,
        String generatedDate) {
    public AccountSummaryData {
        // Validation
        if (accountNumber == null || accountNumber.isBlank()) {
            throw new IllegalArgumentException("Account number cannot be null or blank");
        }
    }
}
