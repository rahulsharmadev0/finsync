package com.finsync.bankingsystem.gateway.core.executor;

import java.util.function.Supplier;

/**
 * Handler for idempotent execution of steps.
 * Implementations can provide caching, deduplication logic.
 */
public interface IdempotencyHandler<CTX extends ExecutionContext> {

    /**
     * Execute the action with idempotency guarantees.
     * 
     * @param ctx    execution context containing idempotency key
     * @param action the action to execute
     * @return result from action or cached result
     */
    <T> Result<T> execute(CTX ctx, Supplier<Result<T>> action);
}
