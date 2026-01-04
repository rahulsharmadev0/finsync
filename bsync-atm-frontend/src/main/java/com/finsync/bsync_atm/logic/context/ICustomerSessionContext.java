package com.finsync.bsync_atm.logic.context;

import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;

/**
 * Interface for Customer Session Context.
 * Required for JDK Dynamic Proxy support in Spring.
 */
public interface ICustomerSessionContext {
    void setAuthResponse(AuthInitResponse authResponse);

    AuthInitResponse getAuthResponse();

    String getSessionToken();

    void setCardDetails(String cardNumber, String expiry, String cvv);

    String getCardNumber();

    String getCardExpiry();

    String getCardCvv();

    void setEncryptedPin(String encryptedPin);

    String getEncryptedPin();

    void setCachedBalance(Double balance);

    Double getCachedBalance();

    void setLastTransaction(Object transactionResponse);

    Object getLastTransaction();

    boolean isAuthenticated();

    void clear();
}
