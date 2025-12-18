package com.finsync.bankingsystem.gateway.execution.steps;

import com.finsync.bankingsystem.gateway.domain.model.Atm;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.exception.AtmException;
import com.finsync.bankingsystem.gateway.execution.Result;
import com.finsync.bankingsystem.gateway.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.execution.TransactionStep;
import org.springframework.stereotype.Component;

@Component
public class AtmTransferCheckStep implements TransactionStep<TransactionContext, Void> {

    private final AtmRepository atmRepository;

    public AtmTransferCheckStep(AtmRepository atmRepository) {
        this.atmRepository = atmRepository;
    }

    @Override
    public Result<Void> execute(TransactionContext ctx) {
        String atmId = ctx.atmId();

        Atm atm = atmRepository.findById(atmId)
                .orElseThrow(() -> AtmException.ATM_NOT_FOUND.toException());

        // For transfer, we don't necessarily need cash enabled or cash balance check.
        // We just need the ATM to be valid and maybe 'active' generally.
        // Assuming existence implies active for now, or we could check a general
        // 'active' flag if it existed.

        ctx.putData("atm", atm);

        return Result.success(null);
    }
}
