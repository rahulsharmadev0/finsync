package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.logic.context.IAtmTerminalContext;
import com.finsync.bankingsystem.gateway.grpc.atm.HeartbeatResponse;
import lombok.extern.slf4j.Slf4j;

import java.beans.ConstructorProperties;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Service responsible for maintaining ATM binding heartbeat.
 * Sends periodic heartbeats to the gateway to prevent stale binding cleanup.
 * 
 * <p>Lifecycle:
 * <ul>
 *   <li>Start heartbeat after successful ATM binding</li>
 *   <li>Stop heartbeat when unbinding or on application shutdown</li>
 *   <li>Auto-restart on transient failures</li>
 * </ul>
 */
@Slf4j
public class AtmBindingHeartbeatService implements IAtmBindingHeartbeatService {
    
    private final GatewayGrpcClient gatewayGrpcClient;
    private final IAtmTerminalContext terminalContext;
    private final ScheduledExecutorService scheduler;
    
    private ScheduledFuture<?> heartbeatTask;
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    
    /**
     * Default heartbeat interval (30 seconds).
     * Can be overridden by server response.
     */
    private static final long DEFAULT_HEARTBEAT_INTERVAL_MS = 30_000;
    
    /**
     * Maximum consecutive failures before giving up.
     */
    private static final int MAX_CONSECUTIVE_FAILURES = 5;
    
    @ConstructorProperties({"gatewayGrpcClient", "terminalContext"})
    public AtmBindingHeartbeatService(GatewayGrpcClient gatewayGrpcClient, 
                                       IAtmTerminalContext terminalContext) {
        this.gatewayGrpcClient = gatewayGrpcClient;
        this.terminalContext = terminalContext;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "atm-heartbeat");
            t.setDaemon(true); // Don't prevent JVM shutdown
            return t;
        });
    }
    
    /**
     * Start the heartbeat scheduler after successful binding.
     * If already running, this is a no-op.
     */
    public synchronized void startHeartbeat() {
        if (heartbeatTask != null && !heartbeatTask.isDone()) {
            log.debug("Heartbeat already running, skipping start");
            return;
        }
        
        if (!terminalContext.isAtmBound()) {
            log.warn("Cannot start heartbeat - ATM not bound");
            return;
        }
        
        consecutiveFailures.set(0);
        scheduleNextHeartbeat(DEFAULT_HEARTBEAT_INTERVAL_MS);
        log.info("Heartbeat service started for ATM: {}", terminalContext.getBoundAtmId());
    }
    
    /**
     * Stop the heartbeat scheduler.
     * Called during unbinding or shutdown.
     */
    public synchronized void stopHeartbeat() {
        if (heartbeatTask != null) {
            heartbeatTask.cancel(false);
            heartbeatTask = null;
        }
        consecutiveFailures.set(0);
        log.info("Heartbeat service stopped");
    }
    
    /**
     * Schedule the next heartbeat with the specified interval.
     */
    private void scheduleNextHeartbeat(long intervalMs) {
        heartbeatTask = scheduler.schedule(this::sendHeartbeat, intervalMs, TimeUnit.MILLISECONDS);
    }
    
    /**
     * Send a single heartbeat to the gateway.
     */
    private void sendHeartbeat() {
        if (!terminalContext.isAtmBound()) {
            log.debug("ATM not bound, stopping heartbeat");
            stopHeartbeat();
            return;
        }
        
        String atmId = terminalContext.getBoundAtmId();
        String machineId = terminalContext.getMachineId();
        
        if (machineId == null || machineId.isBlank()) {
            log.error("Machine ID not available in terminal context, cannot send heartbeat");
            stopHeartbeat();
            return;
        }
        
        try {
            HeartbeatResponse response = gatewayGrpcClient.heartbeatBinding(atmId, machineId);
            
            if (response.getSuccess()) {
                log.debug("Heartbeat successful for ATM: {}", atmId);
                consecutiveFailures.set(0);
                
                // Use server-provided interval if available
                long nextInterval = response.getNextHeartbeatMs() > 0 
                        ? response.getNextHeartbeatMs() 
                        : DEFAULT_HEARTBEAT_INTERVAL_MS;
                scheduleNextHeartbeat(nextInterval);
            } else {
                log.warn("Heartbeat rejected - binding may have been released: {}", response.getMessage());
                handleHeartbeatFailure("Binding not found on server");
            }
            
        } catch (Exception e) {
            log.error("Heartbeat failed for ATM {}: {}", atmId, e.getMessage());
            handleHeartbeatFailure(e.getMessage());
        }
    }
    
    /**
     * Handle heartbeat failure with exponential backoff.
     */
    private void handleHeartbeatFailure(String reason) {
        int failures = consecutiveFailures.incrementAndGet();
        
        if (failures >= MAX_CONSECUTIVE_FAILURES) {
            log.error("Too many consecutive heartbeat failures ({}), binding may be stale: {}", 
                    failures, reason);
            // Don't stop - let the user know via UI that binding may be lost
            // The next customer operation will fail if binding is truly gone
            stopHeartbeat();
            return;
        }
        
        // Exponential backoff: 5s, 10s, 20s, 40s, 80s...
        long backoffMs = (long) (5000 * Math.pow(2, failures - 1));
        log.warn("Heartbeat failure #{}, retrying in {}ms", failures, backoffMs);
        scheduleNextHeartbeat(backoffMs);
    }
    
    /**
     * Shutdown the scheduler.
     * Called on application shutdown.
     */
    public void shutdown() {
        stopHeartbeat();
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("Heartbeat service shutdown complete");
    }
    
    /**
     * Check if heartbeat is currently active.
     */
    public boolean isHeartbeatActive() {
        return heartbeatTask != null && !heartbeatTask.isDone();
    }
    
    /**
     * Get the number of consecutive failures.
     */
    public int getConsecutiveFailures() {
        return consecutiveFailures.get();
    }
}
