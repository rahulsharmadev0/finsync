package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import com.finsync.bankingsystem.gateway.atm.execution.FailureDetail;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import org.springframework.stereotype.Component;

@Component
public class ExternalTransferStep implements TransactionStep<TransactionContext, Void> {

    @Override
    public Result<Void> execute(TransactionContext ctx) {
        // Placeholder implementation as per user instruction
        return Result.failure(AtmException.SERVICE_UNAVAILABLE.toException("External transfer not yet supported"));
    }

    @Override
    public Result<Void> compensate(TransactionContext ctx, Void outcome, FailureDetail failure) {
        return Result.success(null);
    }
}
