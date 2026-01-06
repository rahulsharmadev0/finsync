package com.finsync.bankingsystem.gateway.core.executor.support;

import com.finsync.bankingsystem.gateway.core.executor.ExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.ExecutionEventHandler;

/**
 * Default no-operation event handler.
 * Use when event publishing is not required.
 */
public class NoOpExecutionEventHandler<CTX extends ExecutionContext>
        implements ExecutionEventHandler<CTX> {

    @Override
    public void onExecutionStarted(CTX ctx) {
        /* no-op */ }

    @Override
    public void onExecutionCompleted(CTX ctx) {
        /* no-op */ }

    @Override
    public void onExecutionFailed(CTX ctx, Exception error) {
        /* no-op */ }
}
