package com.finsync.bankingsystem.gateway.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Account entity mapped to the `account` table.
 *
 * Notes:
 * - Uses Spring Data JDBC annotations (not JPA) based on current project deps.
 * - Enums are stored as their String names to fit MySQL ENUM columns.
 * - DATE maps to LocalDate, TIMESTAMP maps to LocalDateTime.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("account")
public class Account {
    // Primary Key
    @Id
    @Column("account_id")
    private String accountId;

    // Identifiers & FKs (kept as scalar IDs for JDBC)
    @Column("account_number")
    private String accountNumber;

    @Column("customer_id")
    private String customerId;

    @Column("branch_id")
    private String branchId;

    // Account Type and Status
    @Column("account_type")
    private AccountType accountType;

    @Column("account_status")
    private AccountStatus accountStatus;

    // Balance Information
    @Column("balance")
    @Builder.Default
    private BigDecimal balance = BigDecimal.ZERO;

    @Column("hold_amount")
    @Builder.Default
    private BigDecimal holdAmount = BigDecimal.ZERO;

    // Account Metadata
    @Column("currency")
    @Builder.Default
    private String currency = "INR";

    @Column("opened_at")
    private LocalDateTime openedAt;

    @Column("closed_at")
    private LocalDateTime closedAt;

    @CreatedDate
    @Column("created_at")
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column("updated_at")
    private LocalDateTime updatedAt;

    /**
     * Enum representing account status. Stored as String in DB to align with MySQL
     * ENUM.
     */
    public static enum AccountStatus {
        ACTIVE,
        INACTIVE,
        FROZEN,
        CLOSED
    }

    /**
     * Enum representing account types. Stored as String in DB to align with MySQL
     * ENUM.
     */
    public static enum AccountType {
        SAVINGS,
        CURRENT,
        FIXED_DEPOSIT
    }

}
