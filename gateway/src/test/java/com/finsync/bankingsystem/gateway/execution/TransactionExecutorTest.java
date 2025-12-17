package com.finsync.bankingsystem.gateway.execution;

import com.finsync.bankingsystem.gateway.event.TransactionEvents;
import com.finsync.bankingsystem.gateway.service.IdempotencyService;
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
    private TransactionStep<TransactionContext> step1;
    private TransactionStep<TransactionContext> step2;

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

        doThrow(failure).when(step2).execute(ctx);

        Result<String> result = executor.execute("Request", ctx);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).contains(failure);

        InOrder inOrder = inOrder(eventPublisher, step1, step2);
        inOrder.verify(eventPublisher).publishEvent(any(TransactionEvents.TransactionInitiated.class));
        inOrder.verify(step1).execute(ctx);
        inOrder.verify(step2).execute(ctx);

        // Compensation should happen in reverse order of execution start/push
        verify(step2, never()).compensate(any(), any());
        verify(step1).compensate(eq(ctx), eq(failure));

        inOrder.verify(eventPublisher).publishEvent(any(TransactionEvents.TransactionFailed.class));
    }
}
