package com.finsync.bankingsystem.gateway.atm.execution;

import com.finsync.bankingsystem.gateway.core.executor.IdempotencyHandler;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.feature.transaction.IdempotencyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
public class AtmIdempotencyHandler implements IdempotencyHandler<AtmExecutionContext> {

    private final IdempotencyService idempotencyService;

    @Override
    public <T> Result<T> execute(AtmExecutionContext ctx, Supplier<Result<T>> action) {
        // Adapt generic Result to logic expected by IdempotencyService if needed
        // For now preventing compilation error by delegating directly if signature
        // matches,
        // or just executing action if IdempotencyService isn't fully compatible yet.

        // Note: The existing IdempotencyService likely needs refactoring to support
        // generic Result
        // or we use it here specifically.
        // Assuming IdempotencyService has execute(key, supplier)

        // If IdempotencyService is not generic-friendly, we might need a temporary
        // bridge.
        // For this refactoring step, we'll implement a passthrough or simple
        // delegation.

        return idempotencyService.execute(ctx, action);
    }
}
