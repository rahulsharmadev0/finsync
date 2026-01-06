package com.finsync.bankingsystem.gateway.core.executor;

/**
 * Handler for execution lifecycle events.
 * Implementations can publish domain-specific events (e.g., Spring events,
 * metrics).
 */
public interface ExecutionEventHandler<CTX extends ExecutionContext> {

    /**
     * Called when execution starts.
     */
    void onExecutionStarted(CTX ctx);

    /**
     * Called when execution completes successfully.
     */
    void onExecutionCompleted(CTX ctx);

    /**
     * Called when execution fails.
     */
    void onExecutionFailed(CTX ctx, Exception error);

    /**
     * Called when compensation begins for a failed execution.
     */
    default void onCompensationStarted(CTX ctx) {
    }

    /**
     * Called when compensation completes.
     */
    default void onCompensationCompleted(CTX ctx) {
    }
}
