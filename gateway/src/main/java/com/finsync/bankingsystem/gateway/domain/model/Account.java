package com.finsync.bankingsystem.gateway.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import com.finsync.bankingsystem.gateway.domain.utils.DataModelValidator;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Account entity mapped to the `account` table.
 * 
 * Represents a bank account with balance, status, and transaction tracking.
 * 
 * Fields:
 * - accountId: Primary key (UUID).
 * - accountNumber: Unique account number (16 digits).
 * - customerId: Foreign key to customer table.
 * - ifscCode: IFSC code of the branch (format: AAAA0BBBBBB).
 * - accountType: SAVINGS, CURRENT, or FIXED_DEPOSIT.
 * - accountStatus: ACTIVE, INACTIVE, FROZEN, or CLOSED.
 * - balance: Current account balance.
 * - holdAmount: Amount on hold (pending transactions).
 * - currency: Currency code (INR, USD, etc.).
 * - openedAt: Account opening timestamp.
 * - closedAt: Account closure timestamp (null if active).
 * - createdAt, updatedAt: Audit timestamps.
 * 
 * Minimum Balance Requirements:
 * - SAVINGS: ₹1,000
 * - CURRENT: ₹5,000
 * - FIXED_DEPOSIT: ₹10,000
 * 
 * Uses Spring Data JDBC with nested static enums (AccountType, AccountStatus).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("account")
public class Account implements Persistable<String> {
    // Primary Key
    @Id
    @Column("account_id")
    private String accountId;
    
    @Builder.Default
    @Transient
    private boolean isNew = true;

    // Identifiers & FKs (kept as scalar IDs for JDBC)
    @Column("account_number")
    private String accountNumber;

    @Column("customer_id")
    private String customerId;

    @Column("ifsc_code")
    private String ifscCode;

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
    
    // Implement Persistable interface to control insert vs update
    @Override
    public String getId() {
        return accountId;
    }
    
    @Override
    public boolean isNew() {
        return isNew || createdAt == null;
    }

    public void markPersisted() {
        this.isNew = false;
    }

}
