package com.finsync.bankingsystem.gateway.core.executor.support;

import com.finsync.bankingsystem.gateway.core.executor.ExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.IdempotencyHandler;
import com.finsync.bankingsystem.gateway.core.executor.Result;

import java.util.function.Supplier;

/**
 * Default pass-through idempotency handler.
 * Simply executes the action without any idempotency checks.
 */
public class NoOpIdempotencyHandler<CTX extends ExecutionContext>
        implements IdempotencyHandler<CTX> {

    @Override
    public <T> Result<T> execute(CTX ctx, Supplier<Result<T>> action) {
        return action.get();
    }
}
