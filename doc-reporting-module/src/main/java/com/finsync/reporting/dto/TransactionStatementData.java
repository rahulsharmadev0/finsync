package com.finsync.reporting.dto;

import java.util.List;

/**
 * DTO representing complete transaction statement data.
 * Immutable record for thread-safety.
 */
public record TransactionStatementData(
        String accountNumber,
        String accountHolderName,
        String accountType,
        String address,
        String periodFrom,
        String periodTo,
        String branchName,
        String branchAddress,
        String branchPhone,
        String branchEmail,
        String ifscCode,
        String currency,
        Boolean nomineeRegistered,
        String generatedDate,
        List<TransactionItemData> transactions) {
    public TransactionStatementData {
        // Validation in compact constructor
        if (accountNumber == null || accountNumber.isBlank()) {
            throw new IllegalArgumentException("Account number cannot be null or blank");
        }
        if (transactions == null) {
            throw new IllegalArgumentException("Transactions list cannot be null (use empty list)");
        }
    }
}
