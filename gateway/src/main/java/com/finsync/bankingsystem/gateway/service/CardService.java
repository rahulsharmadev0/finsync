package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.Account;
import com.finsync.bankingsystem.gateway.domain.model.Card;
import com.finsync.bankingsystem.gateway.domain.model.Card.CardStatus;
import com.finsync.bankingsystem.gateway.domain.model.Card.CardType;
import com.finsync.bankingsystem.gateway.domain.model.Customer;
import com.finsync.bankingsystem.gateway.domain.model.Transaction;
import com.finsync.bankingsystem.gateway.domain.repository.AccountRepository;
import com.finsync.bankingsystem.gateway.domain.repository.CardRepository;
import com.finsync.bankingsystem.gateway.domain.repository.CustomerRepository;
import com.finsync.bankingsystem.gateway.domain.repository.TransactionRepository;
import com.finsync.bankingsystem.gateway.domain.repository.TransactionRepositoryCustom;
import com.finsync.bankingsystem.gateway.domain.utils.DataModelValidator;
import com.finsync.bankingsystem.gateway.dto.card.CardResponse;
import com.finsync.bankingsystem.gateway.dto.card.IssueCardRequest;
import com.finsync.bankingsystem.gateway.dto.common.PaginatedResponse;
import com.finsync.bankingsystem.gateway.dto.transaction.TransactionResponse;
import com.finsync.bankingsystem.gateway.exception.AccountException;
import com.finsync.bankingsystem.gateway.exception.BusinessException;
import com.finsync.bankingsystem.gateway.exception.CardException;
import com.finsync.bankingsystem.gateway.exception.CustomerException;

import com.rahulsharmadev.validatorsuite.core.ValidationResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Service for managing debit and credit cards.
 * Handles card issuance, retrieval, and PIN management.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CardService {
    
    private final CardRepository cardRepository;
    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final TransactionRepositoryCustom transactionRepositoryCustom;
    private final PasswordEncoder passwordEncoder;
    
    private static final int MAX_CARDS_PER_ACCOUNT = 5;
    private static final int CARD_VALIDITY_YEARS = 5;
    private static final int MAX_PIN_ATTEMPTS = 3;
    
    /**
     * Issue a new card for an account.
     * 
     * Business Rules:
     * - Account must exist and be active
     * - Customer KYC must be approved
     * - Maximum 5 cards per account
     * - Credit cards require credit limit
     * - Default PIN is generated and stored securely (in real system, sent separately)
     * 
     * @param request Card issuance request
     * @return Newly issued card details
     * @throws BusinessException if validation fails
     */
    @Transactional
    public CardResponse issueCard(IssueCardRequest request) {
        log.info("Issuing new {} card for account: {}", request.getCardType(), request.getAccountId());
        
        // Validate request using ValidationResult pattern
        DataModelValidator.validateIssueCardRequest(request).validateOrThrow();
        validateIssueCardRequest(request);
        
        // Fetch account and validate
        Account account = accountRepository.findById(request.getAccountId())
                .orElseThrow(() -> new BusinessException(AccountException.ACCOUNT_NOT_FOUND));
        
        if (account.getAccountStatus() != Account.AccountStatus.ACTIVE) {
            throw new BusinessException(CardException.ACCOUNT_NOT_ACTIVE_FOR_CARD);
        }
        
        // Validate customer KYC
        Customer customer = customerRepository.findById(account.getCustomerId())
                .orElseThrow(() -> new BusinessException(CustomerException.CUSTOMER_NOT_FOUND));
        
        if (customer.getKycStatus() != Customer.KycStatus.APPROVED) {
            throw new BusinessException(CardException.CUSTOMER_KYC_NOT_APPROVED);
        }
        
        // Check max cards limit
        List<Card> existingCards = cardRepository.findByAccountId(request.getAccountId());
        long activeCards = existingCards.stream()
                .filter(card -> card.getCardStatus() != CardStatus.CLOSED)
                .count();
        
        if (activeCards >= MAX_CARDS_PER_ACCOUNT) {
            throw new BusinessException(CardException.MAX_CARDS_REACHED);
        }
        
        // Generate card number (simplified - in real system, use BIN ranges from card networks)
        String cardNumber = generateCardNumber(request.getCardType(), request.getNetwork());
        
        // Generate and encrypt default PIN (in real system, PIN is set by user via ATM/app)
        String defaultPin = generateDefaultPin();
        String encryptedPinRef = passwordEncoder.encode(defaultPin);
        
        // Generate CVV and hash it (in real system, CVV is generated by card network)
        String cvv = generateCvv();
        String cvvHash = hashCvv(cvv);
        
        // Determine network
        String network = determineNetwork(request.getCardType(), request.getNetwork());
        
        // Parse credit limit for credit cards
        BigDecimal creditLimit = BigDecimal.ZERO;
        BigDecimal availableCredit = BigDecimal.ZERO;
        
        if (request.getCardType() == CardType.CREDIT) {
            if (request.getCreditLimit() == null || request.getCreditLimit().isBlank()) {
                throw new BusinessException(CardException.CREDIT_LIMIT_REQUIRED_FOR_CREDIT_CARD);
            }
            try {
                creditLimit = new BigDecimal(request.getCreditLimit());
                availableCredit = creditLimit;
                
                if (creditLimit.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BusinessException(CardException.INVALID_CREDIT_LIMIT);
                }
            } catch (NumberFormatException e) {
                throw new BusinessException(CardException.INVALID_CREDIT_LIMIT);
            }
        }
        
        // Build card entity
        Card card = Card.builder()
                .cardId(UUID.randomUUID().toString())
                .accountId(request.getAccountId())
                .cardNumber(cardNumber)
                .cardType(request.getCardType())
                .cardStatus(CardStatus.PENDING_ACTIVATION) // Requires activation via ATM/app
                .network(network)
                .creditLimit(creditLimit)
                .availableCredit(availableCredit)
                .isVirtual(request.getIsVirtual())
                .isKycVerified(true) // Since customer KYC is approved
                .isInternationalAllowed(request.getIsInternationalAllowed())
                .twoFactorEnabled(request.getTwoFactorEnabled())
                .fraudFlag(false)
                .failedPinAttempts(0)
                .vaultPinRef(encryptedPinRef) // In production, store in HSM
                .encryptedPin(encryptedPinRef) // HSM PIN reference for secure PIN storage
                .cvvHash(cvvHash) // SHA-256 hash of CVV
                .issuedAt(LocalDate.now())
                .expiryAt(LocalDate.now().plusYears(CARD_VALIDITY_YEARS))
                .createdAt(LocalDateTime.now())
                .build();
        
        // Validate card model
        ValidationResult validationResult = DataModelValidator.validateCard(card);
        if (!validationResult.isValid()) {
            throw new BusinessException(CardException.CARD_ISSUANCE_FAILED, 
                validationResult.toString());
        }
        
        // Save card
        try {
            Card savedCard = cardRepository.save(card);
            log.info("Card issued successfully: cardId={}, cardNumber={}, accountId={}", 
                     savedCard.getCardId(), maskCardNumber(savedCard.getCardNumber()), savedCard.getAccountId());
            
            // Note: In production, default PIN should be sent via secure channel (SMS/Email/Physical letter)
            log.info("Default PIN for card {} is: {} (Send via secure channel in production)", 
                     maskCardNumber(savedCard.getCardNumber()), defaultPin);
            
            // Note: CVV should be sent via separate secure channel (physical mail for security)
            log.info("CVV for card {} is: {} (Send via separate secure channel in production)", 
                     maskCardNumber(savedCard.getCardNumber()), cvv);
            
            return toCardResponse(savedCard);
        } catch (Exception e) {
            log.error("Failed to issue card for account: {}", request.getAccountId(), e);
            throw new BusinessException(CardException.CARD_ISSUANCE_FAILED);
        }
    }
    
    /**
     * Get card details by card ID.
     * 
     * @param cardId Card ID
     * @return Card details with masked card number
     * @throws BusinessException if card not found
     */
    @Transactional(readOnly = true)
    public CardResponse getCardById(String cardId) {
        log.info("Fetching card details: cardId={}", cardId);
        
        if (cardId == null || cardId.isBlank()) {
            throw new BusinessException(CardException.CARD_NOT_FOUND);
        }
        
        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new BusinessException(CardException.CARD_NOT_FOUND));
        
        log.info("Card details retrieved: cardId={}, cardNumber={}, status={}", 
                 card.getCardId(), maskCardNumber(card.getCardNumber()), card.getCardStatus());
        
        return toCardResponse(card);
    }
    
    /**
     * Get all cards for an account.
     * 
     * @param accountId Account ID
     * @return List of cards
     * @throws BusinessException if account not found
     */
    @Transactional(readOnly = true)
    public List<CardResponse> getCardsByAccountId(String accountId) {
        log.info("Fetching all cards for account: {}", accountId);
        
        // Validate account exists
        if (!accountRepository.existsById(accountId)) {
            throw new BusinessException(AccountException.ACCOUNT_NOT_FOUND);
        }
        
        List<Card> cards = cardRepository.findByAccountId(accountId);
        
        if (cards.isEmpty()) {
            log.info("No cards found for account: {}", accountId);
            throw new BusinessException(CardException.NO_CARDS_FOUND);
        }
        
        log.info("Found {} cards for account: {}", cards.size(), accountId);
        
        return cards.stream()
                .map(this::toCardResponse)
                .toList();
    }
    
    /**
     * Get all transactions for a card.
     * 
     * Retrieves transaction history for the account associated with the card.
     * Returns the last 50 transactions by default.
     * 
     * Business Rules:
     * - Card must exist
     * - Transactions include both sent and received for the card's account
     * - Returns transactions in descending order (most recent first)
     * 
     * @param cardId Card ID
     * @return List of transactions for the card's account
     * @throws BusinessException if card not found
     */
    @Transactional(readOnly = true)
    public List<TransactionResponse> getCardTransactions(String cardId) {
        log.info("Fetching transactions for card: {}", cardId);
        
        if (cardId == null || cardId.isBlank()) {
            throw new BusinessException(CardException.CARD_NOT_FOUND);
        }
        
        // Fetch card to get account ID
        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new BusinessException(CardException.CARD_NOT_FOUND));
        
        String accountId = card.getAccountId();
        log.info("Card {} is linked to account: {}", maskCardNumber(card.getCardNumber()), accountId);
        
        // Delegate to custom repository for data access
        List<Transaction> transactions = transactionRepositoryCustom.findByAccount(accountId, 50);
        
        if (transactions.isEmpty()) {
            log.info("No transactions found for card: {}", cardId);
            return List.of();
        }
        
        log.info("Found {} transactions for card: {}", transactions.size(), cardId);
        
        return transactions.stream()
                .map(TransactionResponse::fromEntity)
                .toList();
    }
    
    /**
     * Get card transactions with filtering and pagination.
     * 
     * Retrieves transaction history for the account associated with the card,
     * applying filters and pagination parameters.
     * 
     * Business Rules:
     * - Card must exist
     * - Transactions include both sent and received for the card's account
     * - All filters are optional and can be combined
     * - Returns transactions in descending order (most recent first)
     * - Pagination prevents memory overflow for large datasets
     * 
     * @param cardId Card ID
     * @param filterRequest Filter and pagination parameters
     * @return Paginated response with transactions and metadata
     * @throws BusinessException if card not found or filters invalid
     */
    @Transactional(readOnly = true)
    public PaginatedResponse<TransactionResponse> getCardTransactionsWithFilters(
            String cardId, 
            com.finsync.bankingsystem.gateway.dto.card.CardTransactionFilterRequest filterRequest) {
        
        log.info("Fetching filtered transactions for card: {} with filters: {}", cardId, filterRequest);
        
        if (cardId == null || cardId.isBlank()) {
            throw new BusinessException(CardException.CARD_NOT_FOUND);
        }
        
        // Fetch card to get account ID
        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new BusinessException(CardException.CARD_NOT_FOUND));
        
        String accountId = card.getAccountId();
        log.info("Card {} is linked to account: {}", maskCardNumber(card.getCardNumber()), accountId);
        
        // Delegate to custom repository for complex query
        PaginatedResponse<Transaction> transactionPage = transactionRepositoryCustom.findByAccountWithFilters(
                accountId,
                filterRequest.getTransactionType(),
                filterRequest.getTransactionStatus(),
                filterRequest.getChannelType(),
                filterRequest.getMinAmount(),
                filterRequest.getMaxAmount(),
                filterRequest.getStartDate(),
                filterRequest.getEndDate(),
                filterRequest.getPage(),
                filterRequest.getSize()
        );
        
        // Convert to DTOs
        List<TransactionResponse> responses = transactionPage.getData().stream()
                .map(TransactionResponse::fromEntity)
                .toList();
        
        log.info("Found {} transactions out of {} total for card: {}", 
                 responses.size(), transactionPage.getTotalRecords(), cardId);
        
        // Return strongly-typed paginated response
        return PaginatedResponse.<TransactionResponse>builder()
                .data(responses)
                .totalRecords(transactionPage.getTotalRecords())
                .page(transactionPage.getPage())
                .pageSize(transactionPage.getPageSize())
                .totalPages(transactionPage.getTotalPages())
                .build();
    }
    
    /**
     * Change card PIN (called from ATM).
     * 
     * Business Rules:
     * - Card must be active
     * - Old PIN must match
     * - New PIN must be 4 digits
     * - New PIN cannot be same as old PIN
     * - Failed attempts are tracked (max 3 attempts before blocking)
     * 
     * @param cardNumber Card number
     * @param oldPin Current PIN
     * @param newPin New PIN
     * @throws BusinessException if validation fails
     */
    @Transactional
    public void changePin(String cardNumber, String oldPin, String newPin) {
        log.info("Processing PIN change request for card: {}", maskCardNumber(cardNumber));
        
        // Validate input
        if (cardNumber == null || cardNumber.isBlank()) {
            throw new BusinessException(CardException.INVALID_CARD_NUMBER);
        }
        
        if (oldPin == null || !oldPin.matches("\\d{4}")) {
            throw new BusinessException(CardException.INVALID_PIN_FORMAT);
        }
        
        if (newPin == null || !newPin.matches("\\d{4}")) {
            throw new BusinessException(CardException.INVALID_PIN_FORMAT);
        }
        
        if (oldPin.equals(newPin)) {
            throw new BusinessException(CardException.NEW_PIN_SAME_AS_OLD);
        }
        
        // Fetch card
        Card card = cardRepository.findByCardNumber(cardNumber)
                .orElseThrow(() -> new BusinessException(CardException.CARD_NOT_FOUND));
        
        // Check card status
        if (card.getCardStatus() == CardStatus.BLOCKED) {
            throw new BusinessException(CardException.CARD_BLOCKED);
        }
        
        if (card.getCardStatus() == CardStatus.CLOSED) {
            throw new BusinessException(CardException.CARD_ALREADY_CLOSED);
        }
        
        if (card.getCardStatus() == CardStatus.SUSPENDED) {
            throw new BusinessException(CardException.CARD_SUSPENDED);
        }
        
        if (card.getCardStatus() == CardStatus.EXPIRED) {
            throw new BusinessException(CardException.CARD_EXPIRED);
        }
        
        // Mark as persisted for update operations
        card.markPersisted();
        
        // Verify old PIN
        if (!passwordEncoder.matches(oldPin, card.getVaultPinRef())) {
            // Increment failed attempts
            int failedAttempts = (card.getFailedPinAttempts() == null ? 0 : card.getFailedPinAttempts()) + 1;
            card.setFailedPinAttempts(failedAttempts);
            
            if (failedAttempts >= MAX_PIN_ATTEMPTS) {
                // Block card after max attempts
                card.setCardStatus(CardStatus.BLOCKED);
                card.setBlockedAt(LocalDateTime.now());
                cardRepository.save(card);
                
                log.warn("Card blocked due to max PIN attempts: cardNumber={}", maskCardNumber(cardNumber));
                throw new BusinessException(CardException.MAX_PIN_ATTEMPTS_EXCEEDED);
            }
            
            cardRepository.save(card);
            log.warn("Incorrect old PIN. Failed attempts: {}/{}", failedAttempts, MAX_PIN_ATTEMPTS);
            throw new BusinessException(CardException.OLD_PIN_INCORRECT);
        }
        
        // Reset failed attempts on successful verification
        card.setFailedPinAttempts(0);
        
        // Encrypt new PIN
        String encryptedNewPin = passwordEncoder.encode(newPin);
        card.setVaultPinRef(encryptedNewPin);
        card.setEncryptedPin(encryptedNewPin); // Update HSM PIN reference
        card.setUpdatedAt(LocalDateTime.now());
        
        try {
            cardRepository.save(card);
            log.info("PIN changed successfully for card: {}", maskCardNumber(cardNumber));
        } catch (Exception e) {
            log.error("Failed to change PIN for card: {}", maskCardNumber(cardNumber), e);
            throw new BusinessException(CardException.PIN_CHANGE_FAILED);
        }
    }
    
    // ========== Private Helper Methods ==========
    
    private void validateIssueCardRequest(IssueCardRequest request) {
        if (request.getAccountId() == null || request.getAccountId().isBlank()) {
            throw new BusinessException(CardException.ACCOUNT_ID_REQUIRED);
        }
        
        if (request.getCardType() == null) {
            throw new BusinessException(CardException.CARD_TYPE_REQUIRED);
        }
    }
    
    private String generateCardNumber(CardType cardType, String requestedNetwork) {
        // Simplified card number generation
        // In production, use proper BIN (Bank Identification Number) ranges from card networks
        
        String bin;
        
        if (cardType == CardType.CREDIT) {
            // Credit card BINs
            if (requestedNetwork != null && "AMEX".equalsIgnoreCase(requestedNetwork)) {
                bin = "3782"; // American Express starts with 34 or 37
            } else if (requestedNetwork != null && "MASTERCARD".equalsIgnoreCase(requestedNetwork)) {
                bin = "5234"; // Mastercard starts with 51-55 or 2221-2720
            } else {
                bin = "4532"; // VISA starts with 4 (default)
            }
        } else {
            // Debit card BINs
            if (requestedNetwork != null && "VISA".equalsIgnoreCase(requestedNetwork)) {
                bin = "4532";
            } else if (requestedNetwork != null && "MASTERCARD".equalsIgnoreCase(requestedNetwork)) {
                bin = "5234";
            } else {
                bin = "6011"; // RuPay starts with 60, 65, 81, 82 (default)
            }
        }
        
        // Generate random 12 digits (16 total with BIN)
        Random random = new Random();
        StringBuilder cardNumber = new StringBuilder(bin);
        for (int i = 0; i < 12; i++) {
            cardNumber.append(random.nextInt(10));
        }
        
        return cardNumber.toString();
    }
    
    private String generateDefaultPin() {
        // Generate random 4-digit PIN
        Random random = new Random();
        return String.format("%04d", random.nextInt(10000));
    }
    
    private String generateCvv() {
        // Generate random 3-digit CVV (for AMEX, it's 4 digits but we'll use 3 for simplicity)
        Random random = new Random();
        return String.format("%03d", random.nextInt(1000));
    }
    
    private String hashCvv(String cvv) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(cvv.getBytes(StandardCharsets.UTF_8));
            
            // Convert byte array to hex string
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            log.error("SHA-256 algorithm not available", e);
            throw new BusinessException(CardException.CARD_ISSUANCE_FAILED);
        }
    }
    
    /**
     * Validate CVV against stored hash.
     * 
     * @param cvv CVV to validate
     * @param storedHash Stored CVV hash from database
     * @return true if CVV matches the hash
     */
    public boolean validateCvv(String cvv, String storedHash) {
        if (cvv == null || storedHash == null) {
            return false;
        }
        String cvvHash = hashCvv(cvv);
        return cvvHash.equals(storedHash);
    }
    
    private String determineNetwork(CardType cardType, String requestedNetwork) {
        if (requestedNetwork != null && !requestedNetwork.isBlank()) {
            String network = requestedNetwork.toUpperCase();
            
            // Validate network for card type
            if (cardType == CardType.CREDIT && "RUPAY".equals(network)) {
                // RuPay doesn't issue credit cards (as of now)
                return "VISA";
            }
            
            return network;
        }
        
        // Default networks
        return cardType == CardType.CREDIT ? "VISA" : "RUPAY";
    }
    
    private String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 4) {
            return "XXXX";
        }
        
        // Show only last 4 digits (e.g., "XXXX-XXXX-XXXX-1234")
        String lastFour = cardNumber.substring(cardNumber.length() - 4);
        return "XXXX-XXXX-XXXX-" + lastFour;
    }
    
    private CardResponse toCardResponse(Card card) {
        return CardResponse.builder()
                .cardId(card.getCardId())
                .accountId(card.getAccountId())
                .maskedCardNumber(maskCardNumber(card.getCardNumber()))
                .cardType(card.getCardType())
                .cardStatus(card.getCardStatus())
                .network(card.getNetwork())
                .creditLimit(card.getCreditLimit())
                .availableCredit(card.getAvailableCredit())
                .twoFactorEnabled(card.getTwoFactorEnabled())
                .isVirtual(card.getIsVirtual())
                .isKycVerified(card.getIsKycVerified())
                .isInternationalAllowed(card.getIsInternationalAllowed())
                .issuedAt(card.getIssuedAt())
                .expiryAt(card.getExpiryAt())
                .activatedAt(card.getActivatedAt())
                .lastUsedAt(card.getLastUsedAt())
                .createdAt(card.getCreatedAt())
                .build();
    }
    
}
