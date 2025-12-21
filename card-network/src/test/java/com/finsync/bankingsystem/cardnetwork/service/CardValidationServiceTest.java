package com.finsync.bankingsystem.cardnetwork.service;

import com.finsync.bankingsystem.cardnetwork.grpc.CardValidationResponse;
import com.finsync.bankingsystem.cardnetwork.model.Card;
import com.finsync.bankingsystem.cardnetwork.model.CardStatus;
import com.finsync.bankingsystem.cardnetwork.repository.CardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CardValidationServiceTest {

    @Mock
    private CardRepository cardRepository;

    @InjectMocks
    private CardValidationService cardValidationService;

    private Card validCard;

    @BeforeEach
    void setUp() {
        // SHA-256 hash of "123"
        String cvvHash = "a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3";

        validCard = Card.builder()
                .cardId("550e8400-e29b-41d4-a716-446655440000")
                .cardNumber("4532123456789012")
                .cardType("VISA")
                .expiryAt(java.time.LocalDate.of(2025, 12, 31))
                .cvvHash(cvvHash)
                .issuerBankId("BANK001")
                .issuerBankName("FinSync Bank")
                .accountNumber("1234567890")
                .cardholderName("John Doe")
                .status(CardStatus.ACTIVE)
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void testValidateCard_Success() {
        when(cardRepository.findByCardNumber(anyString())).thenReturn(Optional.of(validCard));

        // SHA-256 hash of "123"
        String cvvHash = "a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3";

        CardValidationResponse response = cardValidationService.validateCard(
                "4532123456789012", "12/25", cvvHash, "ATM001", "REQ001");

        assertTrue(response.getIsValid());
        assertEquals("SUCCESS", response.getResponseCode());
        assertEquals("VISA", response.getCardType());
        assertEquals("BANK001", response.getIssuerBankId());
    }

    @Test
    void testValidateCard_CardNotFound() {
        when(cardRepository.findByCardNumber(anyString())).thenReturn(Optional.empty());

        CardValidationResponse response = cardValidationService.validateCard(
                "1111222233334444", "12/25", "123", "ATM001", "REQ001");

        assertFalse(response.getIsValid());
        assertEquals("CARD_NOT_FOUND", response.getResponseCode());
    }

    @Test
    void testValidateCard_InactiveCard() {
        validCard.setActive(false);
        when(cardRepository.findByCardNumber(anyString())).thenReturn(Optional.of(validCard));

        // SHA-256 hash of "123"
        String cvvHash = "a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3";

        CardValidationResponse response = cardValidationService.validateCard(
                "4532123456789012", "12/25", cvvHash, "ATM001", "REQ001");

        assertFalse(response.getIsValid());
        assertEquals("CARD_INACTIVE", response.getResponseCode());
    }

    @Test
    void testValidateCard_InvalidCVV() {
        when(cardRepository.findByCardNumber(anyString())).thenReturn(Optional.of(validCard));

        // SHA-256 hash of "999" - different from "123"
        String invalidCvvHash = "c4b1ecf05b0602ff5a753e8c91ba3307c217b5b35d18e7f84e9ecb5ba22c3e5f";

        CardValidationResponse response = cardValidationService.validateCard(
                "4532123456789012", "12/25", invalidCvvHash, "ATM001", "REQ001");

        assertFalse(response.getIsValid());
        assertEquals("INVALID_CVV", response.getResponseCode());
    }

    @Test
    void testValidateCard_InvalidExpiry() {
        when(cardRepository.findByCardNumber(anyString())).thenReturn(Optional.of(validCard));

        // SHA-256 hash of "123"
        String cvvHash = "a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3";

        CardValidationResponse response = cardValidationService.validateCard(
                "4532123456789012", "06/26", cvvHash, "ATM001", "REQ001");

        assertFalse(response.getIsValid());
        assertEquals("INVALID_EXPIRY", response.getResponseCode());
    }
}
