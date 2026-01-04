package com.finsync.bsync_atm.logic.context;

/**
 * Holds the identity and configuration of the physical ATM terminal.
 * This context persists for the duration of the web session (effectively the
 * ATM's uptime).
 * It should NOT be cleared when a customer logs out.
 */
public class AtmTerminalContext implements IAtmTerminalContext {

    private String boundAtmId;
    private String boundIfscCode;
    private String boundAtmLocation;
    private Object atmMetadata; // Store full ATM info from server
    private boolean isAtmBound;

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

    /**
     * Clear ATM binding (only used during Engineer unbinding/reset)
     */
    public void clear() {
        boundAtmId = null;
        boundIfscCode = null;
        boundAtmLocation = null;
        atmMetadata = null;
        isAtmBound = false;
    }
}
