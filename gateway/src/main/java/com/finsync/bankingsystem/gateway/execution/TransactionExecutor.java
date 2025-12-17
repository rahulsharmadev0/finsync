package com.finsync.bankingsystem.gateway.execution;

public interface TransactionExecutor<REQ, RESP> {
    Result<RESP> execute(REQ request, TransactionContext ctx);
}
