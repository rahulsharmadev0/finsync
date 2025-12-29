package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.domain.entity.Atm;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;
import org.springframework.stereotype.Component;

@Component
public class AtmDepositCheckStep implements Step<AtmExecutionContext, Void> {

    private final AtmRepository atmRepository;

    public AtmDepositCheckStep(AtmRepository atmRepository) {
        this.atmRepository = atmRepository;
    }

    @Override
    public Result<Void> execute(AtmExecutionContext ctx) {
        String atmId = ctx.getAtmId();

        Atm atm = atmRepository.findById(atmId)
                .orElseThrow(() -> AtmException.ATM_NOT_FOUND.toException());

        if (Boolean.FALSE.equals(atm.getCashDepositEnabled())) {
            return Result.failure(AtmException.SERVICE_UNAVAILABLE.toException("Cash deposit not enabled at this ATM"));
        }

        // Store ATM entity in context for later steps to avoid re-fetching
        ctx.store("atm", atm);

        return Result.success(null);
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext ctx, Void outcome, FailureDetail failure) {
        return Result.success(null);
    }
}
