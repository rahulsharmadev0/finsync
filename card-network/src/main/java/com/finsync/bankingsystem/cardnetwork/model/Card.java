package com.finsync.bankingsystem.cardnetwork.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Card entity representing a bank card in the network
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("cards")
public class Card {

    @Id
    private String cardId; // UUID

    private String cardNumber;
    private String cardType; // VISA, MASTERCARD, RUPAY, AMEX
    private LocalDate expiryAt; // Card expiry date
    private String cvvHash; // SHA-256 hash of CVV for secure validation
    private String issuerBankId;
    private String issuerBankName;
    private String accountNumber;
    private String cardholderName;
    private CardStatus status;
    private boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
