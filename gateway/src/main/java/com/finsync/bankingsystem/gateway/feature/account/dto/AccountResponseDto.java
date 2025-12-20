package com.finsync.bankingsystem.gateway.feature.account.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.finsync.bankingsystem.gateway.domain.entity.Account;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Builder.Default;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response DTO for account information.
 * 
 * Returns account details in API responses.
 * 
 * Fields:
 * - accountId: Unique account identifier (UUID).
 * - accountNumber: Account number displayed to user.
 * - customerId: Associated customer ID.
 * - customerName: Customer's full name (joined from Customer entity).
 * - ifscCode: IFSC code of the branch (format: AAAA0BBBBBB).
 * - accountType: SAVINGS, CURRENT, or FIXED_DEPOSIT.
 * - accountStatus: ACTIVE, INACTIVE, FROZEN, or CLOSED.
 * - balance: Current account balance.
 * - holdAmount: Amount on hold for pending transactions.
 * - availableBalance: balance - holdAmount.
 * - currency: Currency code (INR, USD, etc.).
 * - openedAt: Account opening date.
 * - closedAt: Account closure date (null if active).
 * 
 * Used in:
 * - GET /accounts/{accountId}
 * - GET /accounts (list response)
 * - POST /accounts (creation response)
 * - PUT /accounts/{accountId} (update response)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AccountResponseDto {
    private String accountId;
    
    private String accountNumber;
    
    private String customerId;
    
    private String ifscCode;
    
    private String accountType;
    
    private String accountStatus;
    
    private BigDecimal balance;
    
    private BigDecimal holdAmount;
    
    private BigDecimal availableBalance;
    
    private String currency;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime openedAt;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime closedAt;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
    
    /**
     * Convert domain Account entity to AccountResponse DTO.
     */
    public static AccountResponseDto fromEntity(Account account) {
        return AccountResponseDto.builder()
                .accountId(account.getAccountId())
                .accountNumber(maskAccountNumber(account.getAccountNumber()))
                .customerId(account.getCustomerId())
                .ifscCode(account.getIfscCode())
                .accountType(account.getAccountType() != null ? account.getAccountType().name() : null)
                .accountStatus(account.getAccountStatus() != null ? account.getAccountStatus().name() : null)
                .balance(account.getBalance())
                .holdAmount(account.getHoldAmount())
                .availableBalance(calculateAvailableBalance(account))
                .currency(account.getCurrency())
                .openedAt(account.getOpenedAt())
                .closedAt(account.getClosedAt())
                .createdAt(account.getCreatedAt())
                .updatedAt(account.getUpdatedAt())
                .build();
    }
    
    /**
     * Mask account number for security (show last 4 digits).
     */
    private static String maskAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.length() < 4) {
            return "XXXX";
        }
        int length = accountNumber.length();
        String masked = "X".repeat(length - 4);
        String lastFour = accountNumber.substring(length - 4);
        return masked + lastFour;
    }
    
    /**
     * Calculate available balance (balance - hold amount).
     */
    private static BigDecimal calculateAvailableBalance(Account account) {
        if (account.getBalance() == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal holdAmount = account.getHoldAmount() != null ? account.getHoldAmount() : BigDecimal.ZERO;
        return account.getBalance().subtract(holdAmount);
    }
}
