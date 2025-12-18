package com.finsync.bankingsystem.gateway.execution.steps;

import com.finsync.bankingsystem.gateway.domain.model.Atm;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.exception.AtmException;
import com.finsync.bankingsystem.gateway.execution.Result;
import com.finsync.bankingsystem.gateway.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.execution.FailureDetail;
import org.springframework.stereotype.Component;

@Component
public class AtmDepositCheckStep implements TransactionStep<TransactionContext, Void> {

    private final AtmRepository atmRepository;

    public AtmDepositCheckStep(AtmRepository atmRepository) {
        this.atmRepository = atmRepository;
    }

    @Override
    public Result<Void> execute(TransactionContext ctx) {
        String atmId = ctx.atmId();

        Atm atm = atmRepository.findById(atmId)
                .orElseThrow(() -> AtmException.ATM_NOT_FOUND.toException());

        if (Boolean.FALSE.equals(atm.getCashDepositEnabled())) {
            return Result.failure(AtmException.SERVICE_UNAVAILABLE.toException("Cash deposit not enabled at this ATM"));
        }

        // Store ATM entity in context for later steps to avoid re-fetching
        ctx.putData("atm", atm);

        return Result.success(null);
    }

    @Override
    public Result<Void> compensate(TransactionContext ctx, Void outcome, FailureDetail failure) {
        return Result.success(null);
    }
}
