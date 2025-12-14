package com.finsync.bsync_atm.logic.service;

import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;

/**
 * Session manager for ATM authentication state.
 * Stores authentication context during the ATM session.
 * Uses proto classes directly.
 */
public class AtmSessionManager {

    private static AtmSessionManager instance;

    private AuthInitResponse authResponse; // Store full auth response from proto
    private String cardNumber;
    private String cardExpiry;
    private String cardCvv;
    private String encryptedPin; // Encrypted PIN for transaction operations
    private Object lastTransactionResponse; // Store last transaction response for receipt

    private Double cachedBalance; // Cache for available balance

    private AtmSessionManager() {
        // Private constructor for singleton
    }

    public static synchronized AtmSessionManager getInstance() {
        if (instance == null) {
            instance = new AtmSessionManager();
        }
        return instance;
    }

    /**
     * Store auth init response
     */
    public void setAuthResponse(AuthInitResponse authResponse) {
        this.authResponse = authResponse;
    }

    /**
     * Get stored auth response
     */
    public AuthInitResponse getAuthResponse() {
        return authResponse;
    }

    /**
     * Get session token from auth response
     */
    public String getSessionToken() {
        return authResponse != null ? authResponse.getSessionToken() : null;
    }

    /**
     * Store card details temporarily (for initial auth)
     */
    public void setCardDetails(String cardNumber, String expiry, String cvv) {
        this.cardNumber = cardNumber;
        this.cardExpiry = expiry;
        this.cardCvv = cvv;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public String getCardExpiry() {
        return cardExpiry;
    }

    public String getCardCvv() {
        return cardCvv;
    }

    /**
     * Store encrypted PIN for use in transaction operations
     */
    public void setEncryptedPin(String encryptedPin) {
        this.encryptedPin = encryptedPin;
    }

    /**
     * Get encrypted PIN for transaction operations
     */
    public String getEncryptedPin() {
        return encryptedPin;
    }

    /**
     * Store cached balance to avoid redundant network calls
     */
    public void setCachedBalance(Double balance) {
        this.cachedBalance = balance;
    }

    /**
     * Get cached balance
     */
    public Double getCachedBalance() {
        return cachedBalance;
    }

    /**
     * Store last transaction response for receipt display
     */
    public void setLastTransaction(Object transactionResponse) {
        this.lastTransactionResponse = transactionResponse;
    }

    /**
     * Get last transaction response
     */
    public Object getLastTransaction() {
        return lastTransactionResponse;
    }

    /**
     * Check if user is authenticated
     */
    public boolean isAuthenticated() {
        return authResponse != null && authResponse.getSessionToken() != null &&
                !authResponse.getSessionToken().isEmpty();
    }

    /**
     * Clear session data
     */
    public void clearSession() {
        authResponse = null;
        cardNumber = null;
        cardExpiry = null;
        cardCvv = null;
        encryptedPin = null;
        lastTransactionResponse = null;
        cachedBalance = null;
    }
}
