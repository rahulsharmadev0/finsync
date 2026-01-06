package com.finsync.bsync_atm.logic.context;

import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;

/**
 * Holds the transient data for a customer's transaction session.
 * This context stores sensitive data like card number and auth tokens.
 * It MUST be cleared when the customer logs out or the session times out.
 */
public class CustomerSessionContext implements ICustomerSessionContext {

    private AuthInitResponse authResponse; // Store full auth response from proto
    private String cardNumber;
    private String cardExpiry;
    private String cardCvv;
    private String encryptedPin; // Encrypted PIN for transaction operations
    private Object lastTransactionResponse; // Store last transaction response for receipt
    private Double cachedBalance; // Cache for available balance

    public void setAuthResponse(AuthInitResponse authResponse) {
        this.authResponse = authResponse;
    }

    public AuthInitResponse getAuthResponse() {
        return authResponse;
    }

    public String getSessionToken() {
        return authResponse != null ? authResponse.getSessionToken() : null;
    }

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

    public void setEncryptedPin(String encryptedPin) {
        this.encryptedPin = encryptedPin;
    }

    public String getEncryptedPin() {
        return encryptedPin;
    }

    public void setCachedBalance(Double balance) {
        this.cachedBalance = balance;
    }

    public Double getCachedBalance() {
        return cachedBalance;
    }

    public void setLastTransaction(Object transactionResponse) {
        this.lastTransactionResponse = transactionResponse;
    }

    public Object getLastTransaction() {
        return lastTransactionResponse;
    }

    public boolean isAuthenticated() {
        return authResponse != null && authResponse.getSessionToken() != null &&
                !authResponse.getSessionToken().isEmpty();
    }

    /**
     * Clear all customer session data.
     */
    public void clear() {
        authResponse = null;
        cardNumber = null;
        cardExpiry = null;
        cardCvv = null;
        encryptedPin = null;
        lastTransactionResponse = null;
        cachedBalance = null;
    }
}
