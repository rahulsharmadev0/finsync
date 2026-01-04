package com.finsync.bsync_atm.logic.service;

/**
 * Interface for ATM Binding Heartbeat Service.
 * Enables JDK dynamic proxies for session-scoped beans.
 */
public interface IAtmBindingHeartbeatService {
    
    /**
     * Start the heartbeat scheduler after successful binding.
     */
    void startHeartbeat();
    
    /**
     * Stop the heartbeat scheduler.
     * Called during unbinding or shutdown.
     */
    void stopHeartbeat();
    
    /**
     * Shutdown the scheduler.
     * Called on application shutdown.
     */
    void shutdown();
    
    /**
     * Check if heartbeat is currently active.
     */
    boolean isHeartbeatActive();
    
    /**
     * Get the number of consecutive failures.
     */
    int getConsecutiveFailures();
}
