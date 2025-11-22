package com.finsync.bankingsystem.gateway.service.atm;

import com.finsync.bankingsystem.gateway.domain.model.*;
import com.finsync.bankingsystem.gateway.domain.repository.*;
import com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitRequestDto;
import com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitResponseDto;
import com.finsync.bankingsystem.gateway.dto.PinVerificationDto.PinVerificationRequestDto;
import com.finsync.bankingsystem.gateway.dto.PinVerificationDto.PinVerificationResponseDto;
import com.finsync.bankingsystem.gateway.exception.AtmException;
import com.finsync.bankingsystem.gateway.exception.AtmException.*;
import com.finsync.bankingsystem.gateway.service.HsmService;
import org.springframework.http.HttpStatus;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Service for ATM authentication and session management.
 * Handles card validation, PIN verification, and session lifecycle.
 */
@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class AtmAuthService {
    
    private final CardRepository cardRepository;
    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final AtmRepository atmRepository;
    private final AtmSessionRepository sessionRepository;
    private final HsmService hsmService;
    
    private static final int SESSION_TIMEOUT_SECONDS = 180; // 3 minutes
    
    /**
     * Initialize ATM authentication by validating card details AND creating session.
     * NEW FLOW: This now combines the old initAuth + verifyPin logic.
     * Session is created immediately upon successful card validation.
     */
    @Transactional(readOnly = false)
    public AuthInitResponseDto initAuth(@Valid AuthInitRequestDto request, String certSerial) {
        log.info("Auth init request: atmId={}, cardNumber=***{}", 
            request.getAtmId(), 
            request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));
        
        // Validate ATM exists and is online
        atmRepository.findByAtmIdAndAtmStatus(request.getAtmId(), Atm.AtmStatus.ONLINE)
            .orElseThrow(() -> new AtmException(HttpStatus.SERVICE_UNAVAILABLE, "ATM is offline"));
        
        // Find card by card number
        Card card = cardRepository.findByCardNumber(request.getCardNumber())
            .orElseThrow(() -> new CardNotFoundException());
        
        // Validate card status
        if (card.getCardStatus() != Card.CardStatus.ACTIVE) {
            if (card.getCardStatus() == Card.CardStatus.BLOCKED) {
                throw new CardBlockedException();
            }
            throw new AtmException(HttpStatus.FORBIDDEN, "Card is not active: " + card.getCardStatus());
        }
        
        // Validate expiry
        if (card.getExpiryAt().isBefore(java.time.LocalDate.now())) {
            throw new AtmException(HttpStatus.FORBIDDEN, "Card has expired");
        }
        
        // Validate CVV hash via direct comparison
        if (request.getCvvHash() == null || request.getCvvHash().isEmpty()) {
            throw new AtmException(HttpStatus.UNAUTHORIZED, "Invalid CVV");
        }
        
        if (!card.getCvvHash().equals(request.getCvvHash())) {
            log.warn("CVV hash validation failed for card: ***{}", 
                card.getCardNumber().substring(Math.max(0, card.getCardNumber().length() - 4)));
            throw new AtmException(HttpStatus.UNAUTHORIZED, "Invalid CVV");
        }
        
        // Get account details
        Account account = accountRepository.findById(card.getAccountId())
            .orElseThrow(() -> new AtmException(HttpStatus.NOT_FOUND, "Account not found"));
        
        if (account.getAccountStatus() != Account.AccountStatus.ACTIVE) {
            throw new AtmException(HttpStatus.FORBIDDEN, "Account is not active");
        }
        
        // Get customer details
        Customer customer = customerRepository.findById(account.getCustomerId())
            .orElseThrow(() -> new RuntimeException("Customer not found"));
        
        // NEW: Create session immediately (no separate VerifyPin step)
        String sessionId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusSeconds(SESSION_TIMEOUT_SECONDS);
        
        AtmSession session = AtmSession.builder()
            .sessionId(sessionId)
            .atmId(request.getAtmId())
            .cardNumber(card.getCardNumber())
            .cardExpiryDate(card.getExpiryAt().format(DateTimeFormatter.ofPattern("MM/yyyy")))
            .createdAt(now)
            .lastAccessTime(now)
            .expiresAt(expiresAt)
            .build();
        
        sessionRepository.save(session);
        
        log.info("Session created in InitAuth: sessionId={}, atmId={}, accountId={}", 
            sessionId, request.getAtmId(), account.getAccountId());
        
        // Build response with session token
        return AuthInitResponseDto.builder()
            .sessionToken(sessionId)
            .sessionExpiresAt(expiresAt.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
            .cardHolderName(maskName(customer.getFirstName(), customer.getLastName()))
            .accountType(account.getAccountType().name())
            .accountNumber(account.getAccountNumber())
            .maskedCardNumber(maskCardNumber(card.getCardNumber()))
            .expiryDate(card.getExpiryAt().format(DateTimeFormatter.ofPattern("MM/yyyy")))
            .cardStatus(card.getCardStatus().name())
            .cardType(card.getCardType().name())
            .status("APPROVED")
            .build();
    }
    
    /**
     * Verify PIN and create ATM session.
     * 
     * @deprecated This method is deprecated. Use InitAuth flow which validates PIN during session creation.
     * Keeping for backward compatibility with existing ATM clients.
     */
    @Deprecated
    @Transactional
    public PinVerificationResponseDto verifyPin(PinVerificationRequestDto request, String tlsSessionId, String certThumbprint) {
        log.info("PIN verification request: atmId={}, cardNumber=***{}", 
            request.getAtmId(),
            request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));
        
        // Find card
        Card card = cardRepository.findByCardNumberAndCardStatus(request.getCardNumber(), Card.CardStatus.ACTIVE)
            .orElseThrow(() -> new CardNotFoundException());
        
        // Validate PIN using HSM
        boolean validPin = hsmService.verifyAtmTransactionPin(
            request.getPin(),               // Encrypted PIN from ATM
            request.getAtmId(),             // ATM ID for AAD
            card.getEncryptedPin(),         // Stored encrypted PIN
            card.getCardNumber(),           // Card number for AAD
            card.getKeyVersion()            // Key version for AAD
        );

        if (!validPin) {
            // Increment failed attempts
            card.setFailedPinAttempts((card.getFailedPinAttempts() == null ? 0 : card.getFailedPinAttempts()) + 1);
            
            if (card.getFailedPinAttempts() >= 3) {
                card.setCardStatus(Card.CardStatus.BLOCKED);
                card.setBlockedAt(LocalDateTime.now());
                log.warn("Card blocked due to too many failed PIN attempts: cardNumber=***{}", 
                    card.getCardNumber().substring(Math.max(0, card.getCardNumber().length() - 4)));
            }
            
            card.markPersisted(); // Mark as existing entity before update
            cardRepository.save(card);
            throw new InvalidPinException();
        }
        
        // Reset failed attempts on success
        card.setFailedPinAttempts(0);
        card.setLastUsedAt(LocalDateTime.now());
        card.markPersisted(); // Mark as existing entity before update
        cardRepository.save(card);
        
        // Get account
        Account account = accountRepository.findById(card.getAccountId())
            .orElseThrow(() -> new AtmException(HttpStatus.NOT_FOUND, "Account not found"));
        
        // Create session
        String sessionId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        
        AtmSession session = AtmSession.builder()
            .sessionId(sessionId)
            .atmId(request.getAtmId())
            .cardNumber(card.getCardNumber())
            // Card expiry stored for downstream services (format from Card entity)
            .cardExpiryDate(card.getExpiryAt().format(DateTimeFormatter.ofPattern("MM/yyyy")))
            .tlsSessionId(tlsSessionId)
            .deviceCertThumbprint(certThumbprint)
            .createdAt(now)
            .lastAccessTime(now)
            .expiresAt(now.plusSeconds(SESSION_TIMEOUT_SECONDS))
            .build();
        
        sessionRepository.save(session);
        
        log.info("Session created: sessionId={}, atmId={}, accountId={}", 
            sessionId, request.getAtmId(), account.getAccountId());
        
        return PinVerificationResponseDto.builder()
            .sessionId(sessionId)
            .expiresIn(SESSION_TIMEOUT_SECONDS)
            .accountId(account.getAccountId())
            .build();
    }
    
    /**
     * Validate session and return it if valid.
     */
    public AtmSession validateSession(String sessionToken, String atmId) {
        AtmSession session = sessionRepository.findBySessionId(sessionToken)
            .orElseThrow(() -> new SessionExpiredException());
        
        if (!session.getAtmId().equals(atmId)) {
            throw new AtmException(HttpStatus.FORBIDDEN, "Session ATM mismatch");
        }
        
        if (!session.isValid()) {
            sessionRepository.delete(sessionToken);
            throw new SessionExpiredException();
        }
        
        // Update last access time
        session.setLastAccessTime(LocalDateTime.now());
        sessionRepository.updateLastAccessTime(session);
        
        return session;
    }
    
    /**
     * Validate session with PIN for transaction operations.
     * NEW FLOW: All transactions require PIN validation using HSM.
     * 
     * PIN Verification Process:
     * 1. Decrypt encrypted_pin from ATM using masterTransactionDemoKey + atm_id (AAD)
     * 2. Verify decrypted PIN against card's stored encrypted PIN using masterKey + card_number|key_version (AAD)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AtmSession validateSessionWithPin(String sessionToken, String atmId, String encryptedPin) {
        // First validate the session
        AtmSession session = validateSession(sessionToken, atmId);
        
        // Get card from session
        Card card = cardRepository.findByCardNumberAndCardStatus(session.getCardNumber(), Card.CardStatus.ACTIVE)
                .orElseThrow(() -> new CardNotFoundException());
        
        // Validate PIN using HSM: decrypt from ATM transaction then verify against card storage
        boolean validPin = hsmService.verifyAtmTransactionPin(
            encryptedPin,                  // Encrypted PIN from ATM (using masterTransactionDemoKey + atm_id)
            atmId,                          // ATM ID for AAD binding
            card.getEncryptedPin(),         // Stored encrypted PIN (using masterKey + card_number|key_version)
            card.getCardNumber(),           // Card number for AAD binding
            card.getKeyVersion()            // Key version for AAD binding
        );

        if (!validPin) {
            // Increment failed attempts
            card.setFailedPinAttempts((card.getFailedPinAttempts() == null ? 0 : card.getFailedPinAttempts()) + 1);
            
            if (card.getFailedPinAttempts() >= 3) {
                card.setCardStatus(Card.CardStatus.BLOCKED);
                card.setBlockedAt(LocalDateTime.now());
                log.warn("Card blocked due to too many failed PIN attempts: cardNumber=***{}", 
                    card.getCardNumber().substring(Math.max(0, card.getCardNumber().length() - 4)));
                
                // Invalidate session
                sessionRepository.delete(sessionToken);
            }
            
            card.markPersisted();
            cardRepository.save(card);
            throw new InvalidPinException();
        }
        
        // Reset failed attempts on success
        card.setFailedPinAttempts(0);
        card.setLastUsedAt(LocalDateTime.now());
        card.markPersisted();
        cardRepository.save(card);
        
        return session;
    }    /**
     * End ATM session.
     * NEW FLOW: No longer requires atmId parameter - retrieved from session.
     */
    public void endSession(String sessionToken) {
        AtmSession session = sessionRepository.findBySessionId(sessionToken)
            .orElse(null);
        
        if (session != null) {
            sessionRepository.delete(sessionToken);
            log.info("Session ended: sessionId={}, atmId={}", sessionToken, session.getAtmId());
        } else {
            log.warn("Attempted to end non-existent or expired session: sessionId={}", sessionToken);
        }
    }
    
    // Helper methods
    
    private String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 8) {
            return cardNumber;
        }
        String first6 = cardNumber.substring(0, 6);
        String last4 = cardNumber.substring(cardNumber.length() - 4);
        return first6 + "******" + last4;
    }
    
    private String maskName(String firstName, String lastName) {
        if (firstName == null || firstName.isEmpty()) {
            return "CUSTOMER";
        }
        return firstName.charAt(0) + ". " + (lastName != null ? lastName : "");
    }
}
