package com.finsync.bankingsystem.gateway.dto.account;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.finsync.bankingsystem.gateway.domain.model.Account;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response DTO for account details.
 * 
 * Contains account information with masked sensitive data for security.
 * 
 * Fields:
 * - accountId: Internal identifier (UUID).
 * - accountNumber: Masked account number (XXXX-XXXX-1234).
 * - customerId: Owner's customer ID.
 * - branchId: Branch where account was opened.
 * - accountType: SAVINGS, CURRENT, or FIXED_DEPOSIT.
 * - accountStatus: ACTIVE, INACTIVE, FROZEN, or CLOSED.
 * - balance: Current account balance (sensitive).
 * - holdAmount: Amount currently on hold.
 * - availableBalance: Balance available for transactions (balance - hold).
 * - currency: Currency code (INR, USD, etc.).
 * - openedAt: Account opening timestamp.
 * - closedAt: Account closure timestamp (null if active).
 * - createdAt, updatedAt: Audit timestamps.
 * 
 * Security:
 * - Account number masked (only last 4 digits shown).
 * - Balance only shown to account owner or authorized personnel.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AccountResponse {
    
    /**
     * Account ID (internal identifier - not exposed to external systems).
     */
    private String accountId;
    
    /**
     * Account number (masked for security: XXXX-XXXX-1234).
     */
    private String accountNumber;
    
    /**
     * Customer ID who owns this account.
     */
    private String customerId;
    
    /**
     * Branch ID where account was opened.
     */
    private String branchId;
    
    /**
     * Type of account.
     */
    private String accountType;
    
    /**
     * Current status of the account.
     */
    private String accountStatus;
    
    /**
     * Available balance (excluding hold amount).
     * Sensitive: Only shown to account owner or authorized personnel.
     */
    private BigDecimal balance;
    
    /**
     * Amount currently on hold.
     */
    private BigDecimal holdAmount;
    
    /**
     * Available balance for transactions.
     */
    private BigDecimal availableBalance;
    
    /**
     * Currency code.
     */
    private String currency;
    
    /**
     * When the account was opened.
     */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime openedAt;
    
    /**
     * When the account was closed (null if active).
     */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime closedAt;
    
    /**
     * Account creation timestamp.
     */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
    
    /**
     * Last update timestamp.
     */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
    
    /**
     * Convert domain Account entity to AccountResponse DTO.
     */
    public static AccountResponse fromEntity(Account account) {
        return AccountResponse.builder()
                .accountId(account.getAccountId())
                .accountNumber(maskAccountNumber(account.getAccountNumber()))
                .customerId(account.getCustomerId())
                .branchId(account.getBranchId())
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
