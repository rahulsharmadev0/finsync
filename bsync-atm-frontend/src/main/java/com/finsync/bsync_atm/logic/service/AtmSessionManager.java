package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.logic.dto.AuthInitDto.AuthInitResponse;

/**
 * Session manager for ATM authentication state.
 * Stores authentication context during the ATM session.
 */
public class AtmSessionManager {
    
    private static AtmSessionManager instance;
    
    private AuthInitResponse cardInfo;
    private String sessionToken;
    private String cardNumber;
    private String cardExpiry;
    private String cardCvv;
    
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
     * Store card validation response
     */
    public void setCardInfo(AuthInitResponse cardInfo) {
        this.cardInfo = cardInfo;
    }
    
    /**
     * Get stored card info
     */
    public AuthInitResponse getCardInfo() {
        return cardInfo;
    }
    
    /**
     * Store session token after PIN verification
     */
    public void setSessionToken(String sessionToken) {
        this.sessionToken = sessionToken;
    }
    
    /**
     * Get current session token
     */
    public String getSessionToken() {
        return sessionToken;
    }
    
    /**
     * Store card details temporarily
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
     * Check if user is authenticated
     */
    public boolean isAuthenticated() {
        return sessionToken != null && !sessionToken.isEmpty();
    }
    
    /**
     * Clear session data
     */
    public void clearSession() {
        cardInfo = null;
        sessionToken = null;
        cardNumber = null;
        cardExpiry = null;
        cardCvv = null;
    }
}
