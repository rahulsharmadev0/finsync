package com.finsync.bankingsystem.gateway.execution.steps;

import com.finsync.bankingsystem.gateway.execution.Result;
import com.finsync.bankingsystem.gateway.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.exception.AtmException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ExternalPinChangeStep implements TransactionStep<TransactionContext> {

    @Override
    public Result<Void> execute(TransactionContext context) {
        log.warn("External PIN change requested but not yet supported by Card Network.");
        // Placeholder behavior: Fail immediately as per requirements
        throw AtmException.SERVICE_UNAVAILABLE.toException("External PIN change not yet supported");
    }

    @Override
    public void compensate(TransactionContext context, Exception cause) {
        // Nothing to compensate
    }
}
