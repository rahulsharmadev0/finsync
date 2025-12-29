package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.domain.entity.Atm;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import org.springframework.stereotype.Component;

@Component
public class AtmTransferCheckStep implements Step<AtmExecutionContext, Void> {

    private final AtmRepository atmRepository;

    public AtmTransferCheckStep(AtmRepository atmRepository) {
        this.atmRepository = atmRepository;
    }

    @Override
    public Result<Void> execute(AtmExecutionContext ctx) {
        String atmId = ctx.getAtmId();

        Atm atm = atmRepository.findById(atmId)
                .orElseThrow(() -> AtmException.ATM_NOT_FOUND.toException());

        // For transfer, we don't necessarily need cash enabled or cash balance check.
        // We just need the ATM to be valid and maybe 'active' generally.
        // Assuming existence implies active for now, or we could check a general
        // 'active' flag if it existed.

        ctx.store("atm", atm);

        return Result.success(null);
    }
}
