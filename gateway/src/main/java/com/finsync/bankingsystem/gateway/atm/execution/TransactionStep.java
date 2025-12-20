package com.finsync.bankingsystem.gateway.atm.execution;

public interface TransactionStep<CTX, T> {

    /**
     * Execute a single business step.
     * Must be side-effect safe on failure.
     */
    Result<T> execute(CTX ctx);

    /**
     * Compensate this step if a downstream failure occurs.
     * Executed in reverse order of successful steps.
     */
    default Result<Void> compensate(
            CTX ctx,
            T outcome,
            FailureDetail failure) {

        return Result.success(null); // no-op by default
    }
}
