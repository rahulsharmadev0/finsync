package com.finsync.bankingsystem.gateway.feature.card.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.finsync.bankingsystem.gateway.domain.entity.Card.CardStatus;
import com.finsync.bankingsystem.gateway.domain.entity.Card.CardType;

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
public class CardResponseDto {
    
    private String cardId;
    
    private String accountId;
    
    private String maskedCardNumber;
    
    private CardType cardType;
    
    private CardStatus cardStatus;
    
    private String network;
    
    private BigDecimal creditLimit;
    
    private BigDecimal availableCredit;
    
    private Boolean twoFactorEnabled;
    
    private Boolean isVirtual;
    
    private Boolean isKycVerified;
    
    private Boolean isInternationalAllowed;
    
    private LocalDate issuedAt;
    
    private LocalDate expiryAt;
    
    private LocalDateTime activatedAt;
    
    private LocalDateTime lastUsedAt;
    
    private LocalDateTime createdAt;
}
