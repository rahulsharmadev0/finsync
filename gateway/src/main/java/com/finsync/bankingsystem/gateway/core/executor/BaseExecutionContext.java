package com.finsync.bankingsystem.gateway.core.executor;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Base implementation of ExecutionContext providing common functionality.
 * 
 * <p>
 * Domain-specific contexts should extend this class and add their specific
 * fields.
 * </p>
 */
public abstract class BaseExecutionContext implements ExecutionContext {

    private final String executionId;
    private final String idempotencyKey;
    private final Map<String, Object> dataStore;
    private Object response;

    protected BaseExecutionContext(String executionId, String idempotencyKey) {
        this.executionId = Objects.requireNonNull(executionId, "executionId cannot be null");
        this.idempotencyKey = idempotencyKey;
        this.dataStore = new HashMap<>();
    }

    @Override
    public String getExecutionId() {
        return executionId;
    }

    @Override
    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    @Override
    public void store(String key, Object value) {
        dataStore.put(key, value);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(String key) {
        return (T) dataStore.get(key);
    }

    @Override
    public boolean hasKey(String key) {
        return dataStore.containsKey(key);
    }

    @Override
    public void setResponse(Object response) {
        this.response = response;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getResponse() {
        return (T) response;
    }

    /**
     * Returns an unmodifiable view of all stored data.
     * Useful for debugging and logging.
     */
    public Map<String, Object> getAllData() {
        return Map.copyOf(dataStore);
    }
}
