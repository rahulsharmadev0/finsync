package com.finsync.bankingsystem.gateway.atm.execution;

import com.finsync.bankingsystem.gateway.feature.transaction.event.TransactionEvents;
import com.finsync.bankingsystem.gateway.feature.transaction.IdempotencyService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

@Component
public class DefaultTransactionExecutor<REQ, RESP> implements TransactionExecutor<REQ, RESP> {

    // Using wildcard to allow list of heterogeneous steps
    private final List<TransactionStep<TransactionContext, ?>> steps;
    private final ApplicationEventPublisher eventPublisher;
    private final IdempotencyService idempotencyService;

    public DefaultTransactionExecutor(List<TransactionStep<TransactionContext, ?>> steps,
            ApplicationEventPublisher eventPublisher,
            IdempotencyService idempotencyService) {
        this.steps = steps;
        this.eventPublisher = eventPublisher;
        this.idempotencyService = idempotencyService;
    }

    @Override
    public Result<RESP> execute(REQ request, TransactionContext ctx) {
        return idempotencyService.execute(ctx, () -> {
            Deque<StepExecution> executedSteps = new ArrayDeque<>();

            eventPublisher.publishEvent(new TransactionEvents.TransactionInitiated(ctx.txnId()));

            try {
                for (TransactionStep<TransactionContext, ?> step : steps) {
                    Result<?> result = step.execute(ctx);
                    if (result.isFailure()) {
                        throw result.getError().orElse(new RuntimeException("Unknown step failure"));
                    }
                    executedSteps.push(new StepExecution(step, result.getValue()));
                }

                eventPublisher.publishEvent(new TransactionEvents.TransactionApproved(ctx.txnId()));

                // Assuming the last step or context holds the response.
                RESP response = ctx.response();

                return Result.success(response);

            } catch (Exception ex) {
                FailureDetail failure = FailureDetail.fromException(ex);
                while (!executedSteps.isEmpty()) {
                    try {
                        StepExecution execution = executedSteps.pop();
                        compensateSafely(ctx, execution.step, execution.outcome, failure);
                    } catch (Exception compensationEx) {
                        // Log compensation failure but don't stop compensating others
                        // logger.error("Compensation failed", compensationEx);
                    }
                }

                eventPublisher.publishEvent(new TransactionEvents.TransactionFailed(ctx.txnId(), ex.getMessage()));
                return Result.failure(ex);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private <T> void compensateSafely(TransactionContext ctx, TransactionStep<TransactionContext, T> step,
            Object outcome, FailureDetail failure) {
        // We cast outcome to T. This is safe because we stored T coming from
        // step.execute()
        step.compensate(ctx, (T) outcome, failure);
    }

    private record StepExecution(TransactionStep<TransactionContext, ?> step, Object outcome) {
    }
}
