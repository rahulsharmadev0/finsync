package com.finsync.bsync_atm.logic.service;

import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;

/**
 * Interface for ATM Session Manager.
 * Enables JDK dynamic proxies for session-scoped beans, avoiding CGLIB issues
 * on Java 21.
 */
public interface IAtmSessionManager {

    // Auth Methods
    void setAuthResponse(AuthInitResponse authResponse);

    AuthInitResponse getAuthResponse();

    String getSessionToken();

    boolean isAuthenticated();

    // Card Methods
    void setCardDetails(String cardNumber, String expiry, String cvv);

    String getCardNumber();

    String getCardExpiry();

    String getCardCvv();

    // PIN Methods
    void setEncryptedPin(String encryptedPin);

    String getEncryptedPin();

    // Balance Methods
    void setCachedBalance(Double balance);

    Double getCachedBalance();

    // Transaction Methods
    void setLastTransaction(Object transactionResponse);

    Object getLastTransaction();

    // Binding Methods
    void bindATM(String atmId, String ifscCode, String location, Object metadata);

    String getBoundAtmId();

    String getBoundIfscCode();

    String getBoundAtmLocation();

    Object getAtmMetadata();

    boolean isAtmBound();

    void clearAtmBinding();

    // Machine ID Methods
    void setMachineId(String machineId);

    String getMachineId();

    // Session Lifecycle
    void clearSession();

    // ========== ATM Capability Methods ==========

    void initializeCapabilities();

    void setWithdrawalEnabled(boolean enabled);
    boolean isWithdrawalEnabled();

    void setDepositEnabled(boolean enabled);
    boolean isDepositEnabled();

    void setBalanceInquiryEnabled(boolean enabled);
    boolean isBalanceInquiryEnabled();

    void setMiniStatementEnabled(boolean enabled);
    boolean isMiniStatementEnabled();

    void setPinChangeEnabled(boolean enabled);
    boolean isPinChangeEnabled();

    void setFundTransferEnabled(boolean enabled);
    boolean isFundTransferEnabled();
}
