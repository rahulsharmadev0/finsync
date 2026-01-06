package com.finsync.bsync_atm.logic.context;

import com.finsync.bankingsystem.gateway.grpc.atm.ATMInfo;
import lombok.extern.slf4j.Slf4j;

/**
 * Holds the identity and configuration of the physical ATM terminal.
 * This context persists for the duration of the web session (effectively the
 * ATM's uptime).
 * It should NOT be cleared when a customer logs out.
 */
@Slf4j
public class AtmTerminalContext implements IAtmTerminalContext {

    private String boundAtmId;
    private String boundIfscCode;
    private String boundAtmLocation;
    private Object atmMetadata; // Store full ATM info from server
    private boolean isAtmBound;

    // ATM Capabilities - locally managed by engineer
    private boolean withdrawalEnabled = true;
    private boolean depositEnabled = true;
    private boolean balanceInquiryEnabled = true;
    private boolean miniStatementEnabled = true;
    private boolean pinChangeEnabled = false;
    private boolean fundTransferEnabled = true;
    private boolean capabilitiesInitialized = false;

    /**
     * Bind this session to a specific ATM machine
     */
    public void bindATM(String atmId, String ifscCode, String location, Object metadata) {
        this.boundAtmId = atmId;
        this.boundIfscCode = ifscCode;
        this.boundAtmLocation = location;
        this.atmMetadata = metadata;
        this.isAtmBound = true;
    }

    public String getBoundAtmId() {
        return boundAtmId;
    }

    public String getBoundIfscCode() {
        return boundIfscCode;
    }

    public String getBoundAtmLocation() {
        return boundAtmLocation;
    }

    public Object getAtmMetadata() {
        return atmMetadata;
    }

    public boolean isAtmBound() {
        return isAtmBound;
    }

    private String machineId;

    public void setMachineId(String machineId) {
        this.machineId = machineId;
    }

    public String getMachineId() {
        return machineId;
    }

    /**
     * Clear ATM binding (only used during Engineer unbinding/reset)
     */
    public void clear() {
        boundAtmId = null;
        boundIfscCode = null;
        boundAtmLocation = null;
        atmMetadata = null;
        isAtmBound = false;
        // machineId persists for the session
        // Reset capabilities
        withdrawalEnabled = true;
        depositEnabled = true;
        balanceInquiryEnabled = true;
        miniStatementEnabled = true;
        pinChangeEnabled = false;
        fundTransferEnabled = true;
        capabilitiesInitialized = false;
    }

    // ========== ATM Capability Management ==========

    @Override
    public void initializeCapabilitiesFromMetadata() {
        if (capabilitiesInitialized || atmMetadata == null) {
            return;
        }
        
        if (atmMetadata instanceof ATMInfo) {
            ATMInfo info = (ATMInfo) atmMetadata;
            this.withdrawalEnabled = info.getCashWithdrawalEnabled();
            this.depositEnabled = info.getCashDepositEnabled();
            this.balanceInquiryEnabled = info.getBalanceInquiryEnabled();
            this.miniStatementEnabled = info.getMiniStatementEnabled();
            this.pinChangeEnabled = info.getPinChangeEnabled();
            // Fund transfer not in proto, default to true
            this.fundTransferEnabled = true;
            this.capabilitiesInitialized = true;
            log.info("ATM capabilities initialized from metadata: withdrawal={}, deposit={}, balance={}, statement={}, pinChange={}, transfer={}",
                withdrawalEnabled, depositEnabled, balanceInquiryEnabled, miniStatementEnabled, pinChangeEnabled, fundTransferEnabled);
        }
    }

    @Override
    public void setWithdrawalEnabled(boolean enabled) {
        this.withdrawalEnabled = enabled;
        log.info("ATM {} withdrawal capability set to: {}", boundAtmId, enabled);
    }

    @Override
    public boolean isWithdrawalEnabled() {
        return withdrawalEnabled;
    }

    @Override
    public void setDepositEnabled(boolean enabled) {
        this.depositEnabled = enabled;
        log.info("ATM {} deposit capability set to: {}", boundAtmId, enabled);
    }

    @Override
    public boolean isDepositEnabled() {
        return depositEnabled;
    }

    @Override
    public void setBalanceInquiryEnabled(boolean enabled) {
        this.balanceInquiryEnabled = enabled;
        log.info("ATM {} balance inquiry capability set to: {}", boundAtmId, enabled);
    }

    @Override
    public boolean isBalanceInquiryEnabled() {
        return balanceInquiryEnabled;
    }

    @Override
    public void setMiniStatementEnabled(boolean enabled) {
        this.miniStatementEnabled = enabled;
        log.info("ATM {} mini statement capability set to: {}", boundAtmId, enabled);
    }

    @Override
    public boolean isMiniStatementEnabled() {
        return miniStatementEnabled;
    }

    @Override
    public void setPinChangeEnabled(boolean enabled) {
        this.pinChangeEnabled = enabled;
        log.info("ATM {} PIN change capability set to: {}", boundAtmId, enabled);
    }

    @Override
    public boolean isPinChangeEnabled() {
        return pinChangeEnabled;
    }

    @Override
    public void setFundTransferEnabled(boolean enabled) {
        this.fundTransferEnabled = enabled;
        log.info("ATM {} fund transfer capability set to: {}", boundAtmId, enabled);
    }

    @Override
    public boolean isFundTransferEnabled() {
        return fundTransferEnabled;
    }
}
