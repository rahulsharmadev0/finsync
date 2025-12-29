package com.finsync.bankingsystem.gateway.atm.execution;

public interface StepExecutor<REQ, RESP> {
    Result<RESP> execute(REQ request, StepExecutorContext ctx);
}
