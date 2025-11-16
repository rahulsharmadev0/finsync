package com.finsync.bankingsystem.cardnetwork.service;

import com.finsync.bankingsystem.cardnetwork.grpc.CardValidationResponse;
import com.finsync.bankingsystem.cardnetwork.model.Card;
import com.finsync.bankingsystem.cardnetwork.model.CardStatus;
import com.finsync.bankingsystem.cardnetwork.repository.CardRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Service for validating card details
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CardValidationService {

    private final CardRepository cardRepository;
    private static final DateTimeFormatter EXPIRY_FORMATTER = DateTimeFormatter.ofPattern("MM/yy");

    @Cacheable(value = "cardValidation", key = "#cardNumber + '_' + #requestId")
    public CardValidationResponse validateCard(String cardNumber, String expiryDate, 
                                               String cvvHash, String atmId, String requestId) {
        log.info("Validating card: {} for ATM: {}", maskCardNumber(cardNumber), atmId);
        
        // Check if card exists
        Optional<Card> cardOpt = cardRepository.findByCardNumber(cardNumber);
        
        if (cardOpt.isEmpty()) {
            return buildValidationResponse(false, "CARD_NOT_FOUND", 
                "Card not found in network", null, null, requestId);
        }
        
        Card card = cardOpt.get();
        
        // Check if card is active
        if (!card.isActive() || card.getStatus() != CardStatus.ACTIVE) {
            return buildValidationResponse(false, "CARD_INACTIVE", 
                "Card is not active", card.getCardType(), card.getIssuerBankId(), requestId);
        }
        
        // Validate expiry date
        if (!validateExpiryDate(card.getExpiryDate())) {
            return buildValidationResponse(false, "CARD_EXPIRED", 
                "Card has expired", card.getCardType(), card.getIssuerBankId(), requestId);
        }
        
        // Validate CVV using SHA-256 hash comparison (direct hash comparison)
        if (card.getCvvHash() != null && !card.getCvvHash().isEmpty()) {
            // Direct hash comparison - client already sent hashed CVV
            if (!card.getCvvHash().equals(cvvHash)) {
                log.warn("CVV hash validation failed for card: {}", maskCardNumber(cardNumber));
                return buildValidationResponse(false, "INVALID_CVV", 
                    "CVV validation failed", card.getCardType(), card.getIssuerBankId(), requestId);
            }
        } else if (card.getCvv() != null) {
            // Fallback: validate against plaintext CVV by hashing it first (backward compatibility)
            if (!validateCvvHash(cvvHash, card.getCvv())) {
                log.warn("CVV validation failed for card: {}", maskCardNumber(cardNumber));
                return buildValidationResponse(false, "INVALID_CVV", 
                    "CVV validation failed", card.getCardType(), card.getIssuerBankId(), requestId);
            }
        } else {
            // No CVV validation data available
            log.error("No CVV validation data available for card: {}", maskCardNumber(cardNumber));
            return buildValidationResponse(false, "CVV_VALIDATION_ERROR", 
                "CVV validation not possible", card.getCardType(), card.getIssuerBankId(), requestId);
        }
        
        // Validate expiry date format
        if (!card.getExpiryDate().equals(expiryDate)) {
            return buildValidationResponse(false, "INVALID_EXPIRY", 
                "Expiry date mismatch", card.getCardType(), card.getIssuerBankId(), requestId);
        }
        
        // All validations passed
        log.info("Card validation successful for: {}", maskCardNumber(cardNumber));
        return buildValidationResponse(true, "SUCCESS", 
            "Card validation successful", card.getCardType(), card.getIssuerBankId(), requestId);
    }

    private boolean validateExpiryDate(String expiryDate) {
        try {
            LocalDate expiry = LocalDate.parse("01/" + expiryDate, 
                DateTimeFormatter.ofPattern("dd/MM/yy"));
            LocalDate now = LocalDate.now();
            
            return expiry.isAfter(now) || expiry.isEqual(now);
        } catch (Exception e) {
            log.error("Error parsing expiry date: {}", expiryDate, e);
            return false;
        }
    }

    private CardValidationResponse buildValidationResponse(boolean isValid, String responseCode,
                                                           String message, String cardType, 
                                                           String issuerBankId, String requestId) {
        CardValidationResponse.Builder builder = CardValidationResponse.newBuilder()
            .setIsValid(isValid)
            .setResponseCode(responseCode)
            .setResponseMessage(message)
            .setRequestId(requestId);
        
        if (cardType != null) {
            builder.setCardType(cardType);
        }
        
        if (issuerBankId != null) {
            builder.setIssuerBankId(issuerBankId);
        }
        
        return builder.build();
    }

    private String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 8) {
            return "****";
        }
        return cardNumber.substring(0, 4) + "****" + 
               cardNumber.substring(cardNumber.length() - 4);
    }
    
    /**
     * Validate CVV hash against plaintext CVV (backward compatibility).
     * 
     * @param receivedHash CVV hash received from client
     * @param plaintextCvv Plaintext CVV from database (legacy)
     * @return true if hash matches plaintext CVV
     */
    private boolean validateCvvHash(String receivedHash, String plaintextCvv) {
        if (receivedHash == null || plaintextCvv == null) {
            return false;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(plaintextCvv.getBytes(StandardCharsets.UTF_8));
            
            // Convert byte array to hex string
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            String cvvHash = hexString.toString();
            return cvvHash.equals(receivedHash);
        } catch (NoSuchAlgorithmException e) {
            log.error("SHA-256 algorithm not available", e);
            return false;
        }
    }
}
