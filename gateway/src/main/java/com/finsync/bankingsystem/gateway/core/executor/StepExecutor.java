package com.finsync.bankingsystem.gateway.core.executor;

/**
 * Executes a sequence of steps within a given context.
 * 
 * @param <REQ>  Request type (can be Void if not needed)
 * @param <RESP> Response type
 * @param <CTX>  Execution context type
 */
public interface StepExecutor<REQ, RESP, CTX extends ExecutionContext> {

    /**
     * Execute the workflow with the given request and context.
     * 
     * @param request the input request (can be null for Void types)
     * @param ctx     the execution context
     * @return Result containing success response or failure
     */
    Result<RESP> execute(REQ request, CTX ctx);
}
