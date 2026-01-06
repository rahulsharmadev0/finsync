package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;

@Slf4j
@Component
public class ExternalPinChangeStep implements Step<AtmExecutionContext, Void> {

    @Override
    public Result<Void> execute(AtmExecutionContext context) {
        log.warn("External PIN change requested but not yet supported by Card Network.");
        // Placeholder behavior: Fail immediately as per requirements
        throw AtmException.SERVICE_UNAVAILABLE.toException("External PIN change not yet supported");
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext context, Void outcome, FailureDetail failure) {
        // Nothing to compensate
        return Result.success(null);
    }
}
