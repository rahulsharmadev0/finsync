package com.finsync.bankingsystem.gateway.atm.execution;

import com.finsync.bankingsystem.gateway.core.executor.BaseExecutionContext;

/**
 * ATM-specific execution context extending the generic BaseExecutionContext.
 * 
 * <p>
 * Provides ATM-specific fields like atmId and route handling.
 * </p>
 */
public class AtmExecutionContext extends BaseExecutionContext {

    private final String atmId;
    private Route route;

    public enum Route {
        LOCAL, // Internal bank processing
        EXTERNAL // Card network processing
    }

    public AtmExecutionContext(String txnId, String idempotencyKey, String atmId) {
        super(txnId, idempotencyKey);
        this.atmId = atmId;
    }

    public static AtmExecutionContext of(String txnId, String idempotencyKey, String atmId) {
        return new AtmExecutionContext(txnId, idempotencyKey, atmId);
    }

    public String getAtmId() {
        return atmId;
    }

    // Legacy method compatibility
    public String atmId() {
        return atmId;
    }

    // Legacy method compatibility
    public String txnId() {
        return getExecutionId();
    }

    // Legacy method compatibility
    public String idempotencyKey() {
        return getIdempotencyKey();
    }

    public void routeTo(Route route) {
        this.route = route;
    }

    public boolean routeIs(Route route) {
        return this.route == route;
    }

    public Route getRoute() {
        return route;
    }

    // Legacy method compatibility - delegates to parent
    public void putData(String key, Object value) {
        store(key, value);
    }

    // Legacy method compatibility - delegates to parent
    public <T> T getData(String key) {
        return get(key);
    }

    // Legacy method compatibility
    public void response(Object response) {
        setResponse(response);
    }

    // Legacy method compatibility
    public <T> T response() {
        return getResponse();
    }
}
