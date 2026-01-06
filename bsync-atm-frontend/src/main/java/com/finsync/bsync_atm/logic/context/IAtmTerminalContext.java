package com.finsync.bsync_atm.logic.context;

/**
 * Interface for ATM Terminal Context.
 * Required for JDK Dynamic Proxy support in Spring.
 */
public interface IAtmTerminalContext {
    void bindATM(String atmId, String ifscCode, String location, Object metadata);

    String getBoundAtmId();

    String getBoundIfscCode();

    String getBoundAtmLocation();

    Object getAtmMetadata();

    boolean isAtmBound();

    void clear();

    void setMachineId(String machineId);

    String getMachineId();

    // ========== ATM Capability Management ==========
    // These allow engineer to locally override capabilities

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

    /**
     * Initialize capabilities from ATMInfo metadata
     */
    void initializeCapabilitiesFromMetadata();
}
