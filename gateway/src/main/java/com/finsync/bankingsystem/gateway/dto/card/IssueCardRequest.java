package com.finsync.bankingsystem.gateway.dto.card;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import com.finsync.bankingsystem.gateway.domain.model.Card.CardType;

/**
 * Request DTO for issuing a new card.
 * 
 * Contains account link, card type, and configuration details.
 * 
 * Fields:
 * - accountId: Required - Account to link the card with.
 * - cardType: Required - DEBIT or CREDIT.
 * - network: Optional - Card network (VISA, MASTERCARD, RUPAY, AMEX). Defaults: RUPAY for debit, VISA for credit.
 * - creditLimit: Required for CREDIT cards - Maximum credit limit (ignored for DEBIT).
 * - isInternationalAllowed: Optional - Enable international transactions (default: false).
 * - twoFactorEnabled: Optional - Enable 2FA (default: true).
 * - isVirtual: Optional - Issue as virtual card, no physical card (default: false).
 * 
 * Business Rules:
 * - Account must exist and be ACTIVE.
 * - Customer KYC must be APPROVED.
 * - Maximum 5 cards per account.
 * - Credit cards require valid credit limit.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IssueCardRequest {
    
    private String accountId;
    
    private CardType cardType;
    
    private String network;
    
    private String creditLimit;
    
    @Builder.Default
    private Boolean isInternationalAllowed = false;
    
    @Builder.Default
    private Boolean twoFactorEnabled = true;
    
    @Builder.Default
    private Boolean isVirtual = false;
}
