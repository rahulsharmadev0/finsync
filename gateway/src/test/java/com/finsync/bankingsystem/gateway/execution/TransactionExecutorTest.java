package com.finsync.bankingsystem.gateway.execution;

import com.finsync.bankingsystem.gateway.feature.transaction.event.TransactionEvents;
import com.finsync.bankingsystem.gateway.feature.transaction.IdempotencyService;
import com.finsync.bankingsystem.gateway.atm.execution.DefaultTransactionExecutor;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.FailureDetail;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TransactionExecutorTest {

    private DefaultTransactionExecutor<String, String> executor;
    private ApplicationEventPublisher eventPublisher;
    private IdempotencyService idempotencyService;
    private TransactionStep<TransactionContext, Object> step1;
    private TransactionStep<TransactionContext, Object> step2;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        eventPublisher = mock(ApplicationEventPublisher.class);
        idempotencyService = mock(IdempotencyService.class);
        step1 = mock(TransactionStep.class);
        step2 = mock(TransactionStep.class);

        // Mock idempotency to just run the action
        doAnswer(invocation -> {
            Supplier<Result<String>> action = invocation.getArgument(1);
            return action.get();
        }).when(idempotencyService).execute(any(), any());

        // Default behavior for successful execution needed for most tests foundation
        when(step1.execute(any())).thenReturn(Result.success("Step1Outcome"));
        when(step2.execute(any())).thenReturn(Result.success("Step2Outcome"));

        executor = new DefaultTransactionExecutor<>(List.of(step1, step2), eventPublisher, idempotencyService);
    }

    @Test
    void testExecuteSuccess() {
        TransactionContext ctx = TransactionContext.of("txn-1", "key-1", "atm-1");
        ctx.response("SuccessResponse");

        Result<String> result = executor.execute("Request", ctx);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isEqualTo("SuccessResponse");

        InOrder inOrder = inOrder(eventPublisher, step1, step2);
        inOrder.verify(eventPublisher).publishEvent(any(TransactionEvents.TransactionInitiated.class));
        inOrder.verify(step1).execute(ctx);
        inOrder.verify(step2).execute(ctx);
        inOrder.verify(eventPublisher).publishEvent(any(TransactionEvents.TransactionApproved.class));
    }

    @Test
    void testExecuteFailureAndCompensation() {
        TransactionContext ctx = TransactionContext.of("txn-2", "key-2", "atm-1");
        RuntimeException failure = new RuntimeException("Step 2 Failed");

        // Step 1 succeeds
        when(step1.execute(ctx)).thenReturn(Result.success("Step1Outcome"));
        // Step 2 fails
        when(step2.execute(ctx)).thenReturn(Result.failure(failure));

        Result<String> result = executor.execute("Request", ctx);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
        // Note: The executor catches exception and returns failure(exception) OR
        // failure(stepResult.error).
        // Since step2 returns Result.failure(failure), the executor throws it inside
        // try block, catches it, and returns it.
        // Wait, executor code:
        // if (result.isFailure()) throw result.getError().orElse...
        // catch(Exception ex) -> return Result.failure(ex)
        // So yes, it unwraps and re-wraps. The exception object should be same.
        assertThat(result.getError().get()).isEqualTo(failure);

        InOrder inOrder = inOrder(eventPublisher, step1, step2);
        inOrder.verify(eventPublisher).publishEvent(any(TransactionEvents.TransactionInitiated.class));
        inOrder.verify(step1).execute(ctx);
        inOrder.verify(step2).execute(ctx);

        // Compensation should happen in reverse order of execution start/push
        // Step 2 failed, so it was NOT pushed to executedSteps history (unless pushed
        // before check? No, usually after success)
        // Check Executor logic:
        // if (result.isFailure()) throw...
        // executedSteps.push...
        // So step 2 is NOT compensated. step 1 IS compensated.

        verify(step2, never()).compensate(any(), any(), any());

        // callback to step1.compensate(ctx, outcome, failure)
        // outcome of step1 was "Step1Outcome"
        verify(step1).compensate(eq(ctx), eq("Step1Outcome"), any(FailureDetail.class));

        inOrder.verify(eventPublisher).publishEvent(any(TransactionEvents.TransactionFailed.class));
    }
}
