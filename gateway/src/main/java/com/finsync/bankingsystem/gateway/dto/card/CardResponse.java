package com.finsync.bankingsystem.gateway.dto.card;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.finsync.bankingsystem.gateway.domain.model.Card.CardStatus;
import com.finsync.bankingsystem.gateway.domain.model.Card.CardType;

/**
 * Response DTO for card details.
 * 
 * Contains card information with masked sensitive data for security.
 * 
 * Fields:
 * - cardId: Internal identifier (UUID).
 * - accountId: Linked account ID.
 * - maskedCardNumber: Masked card number (XXXX-XXXX-XXXX-1234).
 * - cardType: DEBIT or CREDIT.
 * - cardStatus: ACTIVE, SUSPENDED, CLOSED, EXPIRED, BLOCKED, or PENDING_ACTIVATION.
 * - network: Card network (VISA, MASTERCARD, RUPAY, AMEX).
 * - creditLimit: Total credit limit (CREDIT cards only).
 * - availableCredit: Remaining credit available (CREDIT cards only).
 * - twoFactorEnabled: Is 2FA enabled.
 * - isVirtual: Is this a virtual card.
 * - isKycVerified: Is customer KYC verified.
 * - isInternationalAllowed: Are international transactions allowed.
 * - issuedAt: Card issue date.
 * - expiryAt: Card expiry date.
 * - activatedAt: Card activation timestamp.
 * - lastUsedAt: Last transaction timestamp.
 * - createdAt: Record creation timestamp.
 * 
 * Security:
 * - Card number always masked (only last 4 digits shown).
 * - PIN never returned in API response.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CardResponse {
    
    /**
     * Card ID (internal identifier).
     */
    private String cardId;
    
    /**
     * Account ID linked to this card.
     */
    private String accountId;
    
    /**
     * Masked card number (e.g., "XXXX-XXXX-XXXX-1234").
     */
    private String maskedCardNumber;
    
    /**
     * Card type (DEBIT or CREDIT).
     */
    private CardType cardType;
    
    /**
     * Current status of the card.
     */
    private CardStatus cardStatus;
    
    /**
     * Card network (VISA, MASTERCARD, RUPAY, AMEX).
     */
    private String network;
    
    /**
     * Total credit limit (for CREDIT cards only).
     */
    private BigDecimal creditLimit;
    
    /**
     * Available credit remaining (for CREDIT cards only).
     */
    private BigDecimal availableCredit;
    
    /**
     * Is two-factor authentication enabled.
     */
    private Boolean twoFactorEnabled;
    
    /**
     * Is this a virtual card.
     */
    private Boolean isVirtual;
    
    /**
     * Is KYC verified for this card.
     */
    private Boolean isKycVerified;
    
    /**
     * Are international transactions allowed.
     */
    private Boolean isInternationalAllowed;
    
    /**
     * Card issue date.
     */
    private LocalDate issuedAt;
    
    /**
     * Card expiry date.
     */
    private LocalDate expiryAt;
    
    /**
     * When the card was activated.
     */
    private LocalDateTime activatedAt;
    
    /**
     * Last time the card was used for a transaction.
     */
    private LocalDateTime lastUsedAt;
    
    /**
     * When the card was created in the system.
     */
    private LocalDateTime createdAt;
}
