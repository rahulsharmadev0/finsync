package com.finsync.bankingsystem.gateway.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Card entity mapped to the `cards` table.
 * 
 * Represents a debit or credit card linked to an account.
 * 
 * Fields:
 * - cardId: Primary key (UUID).
 * - accountId: Foreign key to account table.
 * - cardNumber: Unique card number (16 digits).
 * - cardType: DEBIT or CREDIT.
 * - cardStatus: ACTIVE, SUSPENDED, CLOSED, EXPIRED, BLOCKED, or
 * PENDING_ACTIVATION.
 * - creditLimit: Maximum credit limit (CREDIT cards only).
 * - availableCredit: Remaining credit available (CREDIT cards only).
 * - twoFactorEnabled: Is 2FA enabled.
 * - isVirtual: Is this a virtual card (no physical card).
 * - isKycVerified: Is customer KYC verified.
 * - isInternationalAllowed: Are international transactions allowed.
 * - fraudFlag: Fraud detection flag.
 * - failedPinAttempts: Failed PIN attempt counter (max 3).
 * - vaultPinRef: PIN hash reference (BCrypt hash, stored in HSM in production).
 * - encryptedPin: Hardware Security Module PIN reference for secure PIN
 * storage.
 * - riskScore: Risk assessment score.
 * - network: Card network (VISA, MASTERCARD, RUPAY, AMEX).
 * - activatedAt: Card activation timestamp.
 * - blockedAt: Card blocking timestamp.
 * - lastUsedAt: Last transaction timestamp.
 * - issuedAt: Card issue date.
 * - expiryAt: Card expiry date (5 years from issue).
 * - createdAt, updatedAt: Audit timestamps.
 * 
 * Security:
 * - Card number should be masked in logs and API responses.
 * - PIN stored as BCrypt hash, never in plain text.
 * - Card automatically blocked after 3 failed PIN attempts.
 * 
 * Uses Spring Data JDBC with nested static enums (CardType, CardStatus).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("cards")
public class Card implements Persistable<String> {
    // Primary Key
    @Id
    @Column("card_id")
    private String cardId;

    @Builder.Default
    @Transient
    private boolean isNew = true;

    // Account Link
    @Column("account_id")
    private String accountId;

    // Card Identifiers
    @Column("card_number")
    private String cardNumber;

    @Column("card_type")
    private CardType cardType;

    // Status
    @Column("card_status")
    @Builder.Default
    private CardStatus cardStatus = CardStatus.PENDING_ACTIVATION;

    // Maximum allowed credit for the card
    @Column("credit_limit")
    @Builder.Default
    private BigDecimal creditLimit = BigDecimal.ZERO;

    // Remaining credit available to spend
    @Column("available_credit")
    @Builder.Default
    private BigDecimal availableCredit = BigDecimal.ZERO;

    @Builder.Default
    @Column("two_factor_enabled")
    private Boolean twoFactorEnabled = Boolean.FALSE;

    @Builder.Default
    @Column("is_virtual")
    private Boolean isVirtual = Boolean.FALSE;

    @Builder.Default
    @Column("is_kyc_verified")
    private Boolean isKycVerified = Boolean.FALSE;

    @Builder.Default
    @Column("is_international_allowed")
    private Boolean isInternationalAllowed = Boolean.FALSE;

    @Builder.Default
    @Column("fraud_flag")
    private Boolean fraudFlag = Boolean.FALSE;

    @Column("failed_pin_attempts")
    private Integer failedPinAttempts;
    
    @Column("hsm_pin")
    private String encryptedPin; // HSM-encrypted PIN block (Base64 IV||ciphertext from HsmModule)
    
    @Column("key_version")
    @Builder.Default
    private Integer keyVersion = 1; // Key version for PIN encryption key rotation
    
    @Column("master_key_id")
    @Builder.Default
    private String masterKeyId = "MASTER_KEY_V1"; // Master key identifier

    @Column("cvv_hash")
    private String cvvHash; // SHA-256 hash of CVV for validation

    @Column("risk_score")
    private Integer riskScore;

    @Column("network")
    private String network; // VISA, MASTERCARD, RUPAY, AMEX

    @Column("activated_at")
    private LocalDateTime activatedAt;

    @Column("blocked_at")
    private LocalDateTime blockedAt;

    @Column("last_used_at")
    private LocalDateTime lastUsedAt;

    @Column("issued_at")
    private LocalDate issuedAt;

    @Column("expiry_at")
    private LocalDate expiryAt;

    @CreatedDate
    @Column("created_at")
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column("updated_at")
    private LocalDateTime updatedAt;

    @Override
    public String getId() {
        return cardId;
    }

    @Override
    public boolean isNew() {
        return isNew || createdAt == null;
    }

    public void markPersisted() {
        this.isNew = false;
    }

    // Nested static enums for ENUM columns
    public static enum CardType {
        CREDIT, DEBIT
    }

    public static enum CardStatus {
        ACTIVE, SUSPENDED, CLOSED, EXPIRED, BLOCKED, PENDING_ACTIVATION
    }
}
