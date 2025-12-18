package com.finsync.bankingsystem.gateway.execution.steps;

import com.finsync.bankingsystem.gateway.exception.AtmException;
import com.finsync.bankingsystem.gateway.execution.FailureDetail;
import com.finsync.bankingsystem.gateway.execution.Result;
import com.finsync.bankingsystem.gateway.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.execution.TransactionStep;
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
