package com.finsync.bankingsystem.gateway.atm.execution;

import com.finsync.bankingsystem.gateway.core.executor.ExecutionEventHandler;
import com.finsync.bankingsystem.gateway.feature.transaction.event.TransactionEvents;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AtmTransactionEventHandler implements ExecutionEventHandler<AtmExecutionContext> {

    private final ApplicationEventPublisher eventPublisher;

    @Override
    public void onExecutionStarted(AtmExecutionContext ctx) {
        eventPublisher.publishEvent(new TransactionEvents.TransactionInitiated(ctx.txnId()));
    }

    @Override
    public void onExecutionCompleted(AtmExecutionContext ctx) {
        eventPublisher.publishEvent(new TransactionEvents.TransactionApproved(ctx.txnId()));
    }

    @Override
    public void onExecutionFailed(AtmExecutionContext ctx, Exception error) {
        eventPublisher.publishEvent(
                new TransactionEvents.TransactionFailed(ctx.txnId(), error.getMessage()));
    }
}
