package com.finsync.bsync_atm.logic.service;

import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;

/**
 * Session manager for ATM authentication state.
 * Stores authentication context during the ATM session.
 * Uses proto classes directly.
 */
public class AtmSessionManager implements IAtmSessionManager {

    private com.finsync.bsync_atm.logic.context.IAtmTerminalContext terminalContext;
    private com.finsync.bsync_atm.logic.context.ICustomerSessionContext sessionContext;

    public AtmSessionManager() {
        // Public constructor
    }

    // Setters for Dependency Injection
    public void setAtmTerminalContext(com.finsync.bsync_atm.logic.context.IAtmTerminalContext terminalContext) {
        this.terminalContext = terminalContext;
    }

    public void setCustomerSessionContext(com.finsync.bsync_atm.logic.context.ICustomerSessionContext sessionContext) {
        this.sessionContext = sessionContext;
    }

    // ============================================================================
    // Customer Session Methods (Delegated to CustomerSessionContext)
    // ============================================================================

    public void setAuthResponse(AuthInitResponse authResponse) {
        sessionContext.setAuthResponse(authResponse);
    }

    public AuthInitResponse getAuthResponse() {
        return sessionContext.getAuthResponse();
    }

    public String getSessionToken() {
        return sessionContext.getSessionToken();
    }

    public void setCardDetails(String cardNumber, String expiry, String cvv) {
        sessionContext.setCardDetails(cardNumber, expiry, cvv);
    }

    public String getCardNumber() {
        return sessionContext.getCardNumber();
    }

    public String getCardExpiry() {
        return sessionContext.getCardExpiry();
    }

    public String getCardCvv() {
        return sessionContext.getCardCvv();
    }

    public void setEncryptedPin(String encryptedPin) {
        sessionContext.setEncryptedPin(encryptedPin);
    }

    public String getEncryptedPin() {
        return sessionContext.getEncryptedPin();
    }

    public void setCachedBalance(Double balance) {
        sessionContext.setCachedBalance(balance);
    }

    public Double getCachedBalance() {
        return sessionContext.getCachedBalance();
    }

    public void setLastTransaction(Object transactionResponse) {
        sessionContext.setLastTransaction(transactionResponse);
    }

    public Object getLastTransaction() {
        return sessionContext.getLastTransaction();
    }

    public boolean isAuthenticated() {
        return sessionContext.isAuthenticated();
    }

    // ============================================================================
    // ATM Binding Methods (Delegated to AtmTerminalContext)
    // ============================================================================

    public void bindATM(String atmId, String ifscCode, String location, Object metadata) {
        terminalContext.bindATM(atmId, ifscCode, location, metadata);
    }

    public String getBoundAtmId() {
        return terminalContext.getBoundAtmId();
    }

    public String getBoundIfscCode() {
        return terminalContext.getBoundIfscCode();
    }

    public String getBoundAtmLocation() {
        return terminalContext.getBoundAtmLocation();
    }

    public Object getAtmMetadata() {
        return terminalContext.getAtmMetadata();
    }

    public boolean isAtmBound() {
        return terminalContext.isAtmBound();
    }

    public void clearAtmBinding() {
        terminalContext.clear();
    }

    public void setMachineId(String machineId) {
        terminalContext.setMachineId(machineId);
    }

    public String getMachineId() {
        return terminalContext.getMachineId();
    }

    // ============================================================================
    // Facade Logic
    // ============================================================================

    /**
     * Clear session data.
     * CRITICAL: This now correctly delegates ONLY to the Customer Context.
     * The Terminal Context (ATM Binding) remains untouched.
     */
    public void clearSession() {
        sessionContext.clear();
    }

    // ============================================================================
    // ATM Capability Methods (Delegated to AtmTerminalContext)
    // ============================================================================

    @Override
    public void initializeCapabilities() {
        terminalContext.initializeCapabilitiesFromMetadata();
    }

    @Override
    public void setWithdrawalEnabled(boolean enabled) {
        terminalContext.setWithdrawalEnabled(enabled);
    }

    @Override
    public boolean isWithdrawalEnabled() {
        return terminalContext.isWithdrawalEnabled();
    }

    @Override
    public void setDepositEnabled(boolean enabled) {
        terminalContext.setDepositEnabled(enabled);
    }

    @Override
    public boolean isDepositEnabled() {
        return terminalContext.isDepositEnabled();
    }

    @Override
    public void setBalanceInquiryEnabled(boolean enabled) {
        terminalContext.setBalanceInquiryEnabled(enabled);
    }

    @Override
    public boolean isBalanceInquiryEnabled() {
        return terminalContext.isBalanceInquiryEnabled();
    }

    @Override
    public void setMiniStatementEnabled(boolean enabled) {
        terminalContext.setMiniStatementEnabled(enabled);
    }

    @Override
    public boolean isMiniStatementEnabled() {
        return terminalContext.isMiniStatementEnabled();
    }

    @Override
    public void setPinChangeEnabled(boolean enabled) {
        terminalContext.setPinChangeEnabled(enabled);
    }

    @Override
    public boolean isPinChangeEnabled() {
        return terminalContext.isPinChangeEnabled();
    }

    @Override
    public void setFundTransferEnabled(boolean enabled) {
        terminalContext.setFundTransferEnabled(enabled);
    }

    @Override
    public boolean isFundTransferEnabled() {
        return terminalContext.isFundTransferEnabled();
    }
}
