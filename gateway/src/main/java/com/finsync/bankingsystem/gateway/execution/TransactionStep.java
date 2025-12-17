package com.finsync.bankingsystem.gateway.execution;

public interface TransactionStep<CTX> {
    Result<Void> execute(CTX ctx);

    default void compensate(CTX ctx, Exception cause) {
        // Default no-op: not all steps need compensation
    }
}
