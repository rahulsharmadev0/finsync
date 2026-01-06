package com.finsync.bankingsystem.gateway.core.executor;

/**
 * Represents a single executable step in a business workflow.
 * 
 * <p>
 * Steps should be:
 * </p>
 * <ul>
 * <li>Side-effect safe on failure (or compensatable)</li>
 * <li>Idempotent when possible</li>
 * <li>Independent of execution order (data passed via context)</li>
 * </ul>
 * 
 * @param <CTX> The type of execution context (must extend ExecutionContext)
 * @param <T>   The type of the step's output/outcome
 */
public interface Step<CTX extends ExecutionContext, T> {

    /**
     * Execute the business logic for this step.
     * 
     * @param ctx the execution context containing input data and state
     * @return Result wrapping the success outcome or failure
     */
    Result<T> execute(CTX ctx);

    /**
     * Compensate (rollback) this step if a downstream failure occurs.
     * Called in reverse order of successful execution.
     * 
     * <p>
     * Default implementation is a no-op. Override for steps with side effects.
     * </p>
     * 
     * @param ctx     the execution context
     * @param outcome the successful outcome from execute() to potentially undo
     * @param failure details about the downstream failure that triggered
     *                compensation
     * @return Result indicating compensation success/failure
     */
    default Result<Void> compensate(CTX ctx, T outcome, FailureDetail failure) {
        return Result.success(null);
    }

    /**
     * Returns a human-readable name for this step.
     * Used in logging and diagnostics.
     */
    default String getStepName() {
        return this.getClass().getSimpleName();
    }
}
