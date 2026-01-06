package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.domain.entity.Atm;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;

@Component
public class AtmCashAcceptStep implements Step<AtmExecutionContext, Void> {

    private static final Logger log = LoggerFactory.getLogger(AtmCashAcceptStep.class);
    private final AtmRepository atmRepository;

    public AtmCashAcceptStep(AtmRepository atmRepository) {
        this.atmRepository = atmRepository;
    }

    @Override
    public Result<Void> execute(AtmExecutionContext ctx) {
        String atmId = ctx.getAtmId();
        BigDecimal amount = ctx.get("amount");

        log.info("Cash Accept Step: atmId={}, amount={}", atmId, amount);

        // NOTE: Gateway no longer tracks ATM cash balance.
        // Deposit cash inventory is managed exclusively by ATM Server.
        // This step now serves as a placeholder for future gateway-side accept logic if
        // needed.

        log.info("Cash acceptance recorded (ATM Server manages actual inventory)");
        return Result.success(null);
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext ctx, Void outcome, FailureDetail failure) {
        String atmId = ctx.getAtmId();
        BigDecimal amount = ctx.get("amount");

        log.warn("Cash Accept Compensation: atmId={}, amount={}", atmId, amount);

        // NOTE: No compensation needed at Gateway level.
        // ATM Server handles cash reconciliation and compensation for deposits.
        // Gateway only compensates account credit (handled in other steps).

        log.info("Cash accept compensation not required (ATM Server handles inventory)");
        return Result.success(null);
    }
}
