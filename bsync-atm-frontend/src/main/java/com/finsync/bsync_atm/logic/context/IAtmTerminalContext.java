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
}
