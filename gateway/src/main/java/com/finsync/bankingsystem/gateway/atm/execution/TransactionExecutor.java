package com.finsync.bankingsystem.gateway.atm.execution;

public interface TransactionExecutor<REQ, RESP> {
    Result<RESP> execute(REQ request, TransactionContext ctx);
}
