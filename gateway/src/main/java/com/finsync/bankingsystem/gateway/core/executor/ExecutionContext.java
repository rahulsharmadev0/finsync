package com.finsync.bankingsystem.gateway.core.executor;

/**
 * Generic execution context interface for the step executor framework.
 * Provides common operations for storing/retrieving data during step execution.
 * 
 * <p>
 * Implementations should extend this interface to add domain-specific context
 * fields.
 * </p>
 * 
 * @see BaseExecutionContext for a base implementation
 */
public interface ExecutionContext {

    /**
     * Returns the unique identifier for this execution.
     * Used for logging, tracing, and correlation.
     */
    String getExecutionId();

    /**
     * Returns the idempotency key for duplicate detection.
     * Can be null if idempotency is not required.
     */
    String getIdempotencyKey();

    /**
     * Store a value in the context's data store.
     * 
     * @param key   the key to store under
     * @param value the value to store
     */
    void store(String key, Object value);

    /**
     * Retrieve a value from the context's data store.
     * 
     * @param key the key to retrieve
     * @param <T> the expected type
     * @return the value, or null if not found
     */
    <T> T get(String key);

    /**
     * Check if a key exists in the data store.
     */
    boolean hasKey(String key);

    /**
     * Store the final response of the execution.
     */
    void setResponse(Object response);

    /**
     * Retrieve the final response.
     */
    <T> T getResponse();
}
