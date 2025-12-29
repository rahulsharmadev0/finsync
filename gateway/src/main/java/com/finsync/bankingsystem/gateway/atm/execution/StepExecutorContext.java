package com.finsync.bankingsystem.gateway.atm.execution;

import java.util.HashMap;
import java.util.Map;

public class StepExecutorContext {
    private final String txnId;
    private final String idempotencyKey;
    private final String atmId;
    private final Map<String, Object> data = new HashMap<>();
    private Route route;

    public enum Route {
        LOCAL, EXTERNAL
    }

    private StepExecutorContext(String txnId, String idempotencyKey, String atmId) {
        this.txnId = txnId;
        this.idempotencyKey = idempotencyKey;
        this.atmId = atmId;
    }

    public static StepExecutorContext of(String txnId, String idempotencyKey, String atmId) {
        return new StepExecutorContext(txnId, idempotencyKey, atmId);
    }

    public String atmId() {
        return atmId;
    }

    public String txnId() {
        return txnId;
    }

    public String idempotencyKey() {
        return idempotencyKey;
    }

    public void routeTo(Route route) {
        this.route = route;
    }

    public boolean routeIs(Route route) {
        return this.route == route;
    }

    public void putData(String key, Object value) {
        data.put(key, value);
    }

    public void store(String key, Object value) {
        data.put(key, value);
    }

    @SuppressWarnings("unchecked")
    public <T> T getData(String key) {
        return (T) data.get(key);
    }

    @SuppressWarnings("unchecked")
    public <T> T get(String key) {
        return (T) data.get(key);
    }

    // Convenience method for holding the response if needed in context
    private Object response;

    public void response(Object response) {
        this.response = response;
    }

    @SuppressWarnings("unchecked")
    public <T> T response() {
        return (T) response;
    }
}
