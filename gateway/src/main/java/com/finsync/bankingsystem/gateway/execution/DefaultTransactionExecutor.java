package com.finsync.bankingsystem.gateway.execution;

import com.finsync.bankingsystem.gateway.event.TransactionEvents;
import com.finsync.bankingsystem.gateway.service.IdempotencyService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

@Component
public class DefaultTransactionExecutor<REQ, RESP> implements TransactionExecutor<REQ, RESP> {

    private final List<TransactionStep<TransactionContext>> steps;
    private final ApplicationEventPublisher eventPublisher;
    private final IdempotencyService idempotencyService;

    public DefaultTransactionExecutor(List<TransactionStep<TransactionContext>> steps,
            ApplicationEventPublisher eventPublisher,
            IdempotencyService idempotencyService) {
        this.steps = steps;
        this.eventPublisher = eventPublisher;
        this.idempotencyService = idempotencyService;
    }

    @Override
    public Result<RESP> execute(REQ request, TransactionContext ctx) {
        return idempotencyService.execute(ctx, () -> {
            Deque<TransactionStep<TransactionContext>> executedSteps = new ArrayDeque<>();

            eventPublisher.publishEvent(new TransactionEvents.TransactionInitiated(ctx.txnId()));

            try {
                for (TransactionStep<TransactionContext> step : steps) {
                    Result<Void> result = step.execute(ctx);
                    if (result.isFailure()) {
                        throw result.getError().orElse(new RuntimeException("Unknown step failure"));
                    }
                    executedSteps.push(step);
                }

                eventPublisher.publishEvent(new TransactionEvents.TransactionApproved(ctx.txnId()));

                // Assuming the last step or context holds the response.
                // The interface defines RESP as generic, but our Result is generic.
                // We need to retrieve the response from the context.
                RESP response = ctx.response();

                return Result.success(response);

            } catch (Exception ex) {
                while (!executedSteps.isEmpty()) {
                    try {
                        executedSteps.pop().compensate(ctx, ex);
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
}
