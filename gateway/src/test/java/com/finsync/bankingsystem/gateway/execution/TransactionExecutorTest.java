package com.finsync.bankingsystem.gateway.execution;

import com.finsync.bankingsystem.gateway.feature.transaction.event.TransactionEvents;
import com.finsync.bankingsystem.gateway.core.executor.SequenceStepExecutor;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.core.executor.ExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;
import com.finsync.bankingsystem.gateway.core.executor.ExecutionEventHandler;
import com.finsync.bankingsystem.gateway.core.executor.IdempotencyHandler;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TransactionExecutorTest {

    private SequenceStepExecutor<String, String, AtmExecutionContext> executor;
    private ExecutionEventHandler<AtmExecutionContext> eventHandler;
    private IdempotencyHandler<AtmExecutionContext> idempotencyHandler;
    private Step<AtmExecutionContext, Object> step1;
    private Step<AtmExecutionContext, Object> step2;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        eventHandler = mock(ExecutionEventHandler.class);
        idempotencyHandler = mock(IdempotencyHandler.class);
        step1 = mock(Step.class);
        step2 = mock(Step.class);

        // Mock idempotency to just run the action
        doAnswer(invocation -> {
            Supplier<Result<String>> action = invocation.getArgument(1);
            return action.get();
        }).when(idempotencyHandler).execute(any(), any());

        // Default behavior for successful execution needed for most tests foundation
        when(step1.execute(any())).thenReturn(Result.success("Step1Outcome"));
        when(step2.execute(any())).thenReturn(Result.success("Step2Outcome"));

        executor = new SequenceStepExecutor<>(List.of(step1, step2), eventHandler, idempotencyHandler);
    }

    @Test
    void testExecuteSuccess() {
        AtmExecutionContext ctx = AtmExecutionContext.of("txn-1", "key-1", "atm-1");
        ctx.setResponse("SuccessResponse");

        Result<String> result = executor.execute("Request", ctx);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isEqualTo("SuccessResponse");

        InOrder inOrder = inOrder(eventHandler, step1, step2);
        inOrder.verify(eventHandler).onExecutionStarted(ctx);
        inOrder.verify(step1).execute(ctx);
        inOrder.verify(step2).execute(ctx);
        inOrder.verify(eventHandler).onExecutionCompleted(ctx);
    }

    @Test
    void testExecuteFailureAndCompensation() {
        AtmExecutionContext ctx = AtmExecutionContext.of("txn-2", "key-2", "atm-1");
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

        InOrder inOrder = inOrder(eventHandler, step1, step2);
        inOrder.verify(eventHandler).onExecutionStarted(ctx);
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

        inOrder.verify(eventHandler).onExecutionFailed(eq(ctx), any(Exception.class));
    }
}
