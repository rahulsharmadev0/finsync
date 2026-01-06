package com.finsync.bankingsystem.gateway.core.executor;

import com.finsync.bankingsystem.gateway.core.executor.support.NoOpExecutionEventHandler;
import com.finsync.bankingsystem.gateway.core.executor.support.NoOpIdempotencyHandler;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Executes steps sequentially, supporting compensation on failure.
 * 
 * <p>
 * Execution flow:
 * </p>
 * <ol>
 * <li>onExecutionStarted event</li>
 * <li>Execute each step in order</li>
 * <li>On success: onExecutionCompleted event</li>
 * <li>On failure: compensate executed steps in reverse, then
 * onExecutionFailed</li>
 * </ol>
 * 
 * @param <REQ>  Request type
 * @param <RESP> Response type
 * @param <CTX>  Execution context type
 */
public class SequenceStepExecutor<REQ, RESP, CTX extends ExecutionContext>
        implements StepExecutor<REQ, RESP, CTX> {

    private final List<Step<CTX, ?>> steps;
    private final ExecutionEventHandler<CTX> eventHandler;
    private final IdempotencyHandler<CTX> idempotencyHandler;

    public SequenceStepExecutor(
            List<Step<CTX, ?>> steps,
            ExecutionEventHandler<CTX> eventHandler,
            IdempotencyHandler<CTX> idempotencyHandler) {
        this.steps = steps;
        this.eventHandler = eventHandler;
        this.idempotencyHandler = idempotencyHandler;
    }

    /**
     * Convenience constructor with default no-op handlers.
     */
    public SequenceStepExecutor(List<Step<CTX, ?>> steps) {
        this(steps,
                new NoOpExecutionEventHandler<>(),
                new NoOpIdempotencyHandler<>());
    }

    @Override
    public Result<RESP> execute(REQ request, CTX ctx) {
        return idempotencyHandler.execute(ctx, () -> executeInternal(request, ctx));
    }

    private Result<RESP> executeInternal(REQ request, CTX ctx) {
        Deque<StepExecution<CTX, ?>> executedSteps = new ArrayDeque<>();

        eventHandler.onExecutionStarted(ctx);

        try {
            for (Step<CTX, ?> step : steps) {
                Result<?> result = step.execute(ctx);

                if (result.isFailure()) {
                    throw result.getError()
                            .orElse(new RuntimeException("Unknown step failure in: " + step.getStepName()));
                }

                @SuppressWarnings({ "rawtypes", "unchecked" })
                StepExecution<CTX, ?> execution = new StepExecution(step, result.getValue());
                executedSteps.push(execution);
            }

            eventHandler.onExecutionCompleted(ctx);

            RESP response = ctx.getResponse();
            return Result.success(response);

        } catch (Exception ex) {
            compensateExecutedSteps(ctx, executedSteps, ex);
            eventHandler.onExecutionFailed(ctx, ex);
            return Result.failure(ex);
        }
    }

    private void compensateExecutedSteps(
            CTX ctx,
            Deque<StepExecution<CTX, ?>> executedSteps,
            Exception originalError) {

        FailureDetail failure = FailureDetail.fromException(originalError);

        while (!executedSteps.isEmpty()) {
            try {
                StepExecution<CTX, ?> execution = executedSteps.pop();
                compensateSafely(ctx, execution, failure);
            } catch (Exception compensationEx) {
                // Log but continue compensating other steps
                // In production: use proper logging
            }
        }
    }

    private <T> void compensateSafely(
            CTX ctx,
            StepExecution<CTX, T> execution,
            FailureDetail failure) {
        execution.step().compensate(ctx, execution.outcome(), failure);
    }

    private record StepExecution<C extends ExecutionContext, T>(Step<C, T> step, T outcome) {
    }
}
