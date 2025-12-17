package com.finsync.bankingsystem.gateway.execution.steps;

import com.finsync.bankingsystem.gateway.exception.AtmException;
import com.finsync.bankingsystem.gateway.execution.Result;
import com.finsync.bankingsystem.gateway.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.execution.TransactionStep;
import org.springframework.stereotype.Component;

@Component
public class ExternalTransferStep implements TransactionStep<TransactionContext> {

    @Override
    public Result<Void> execute(TransactionContext ctx) {
        // Placeholder implementation as per user instruction
        return Result.failure(AtmException.SERVICE_UNAVAILABLE.toException("External transfer not yet supported"));
    }
}
