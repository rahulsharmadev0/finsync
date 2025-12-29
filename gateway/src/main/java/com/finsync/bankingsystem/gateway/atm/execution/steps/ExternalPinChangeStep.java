package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.StepExecutorContext;
import com.finsync.bankingsystem.gateway.atm.execution.Step;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import com.finsync.bankingsystem.gateway.atm.execution.FailureDetail;

@Slf4j
@Component
public class ExternalPinChangeStep implements Step<StepExecutorContext, Void> {

    @Override
    public Result<Void> execute(StepExecutorContext context) {
        log.warn("External PIN change requested but not yet supported by Card Network.");
        // Placeholder behavior: Fail immediately as per requirements
        throw AtmException.SERVICE_UNAVAILABLE.toException("External PIN change not yet supported");
    }

    @Override
    public Result<Void> compensate(StepExecutorContext context, Void outcome, FailureDetail failure) {
        // Nothing to compensate
        return Result.success(null);
    }
}
