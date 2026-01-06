package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.domain.entity.Atm;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class AtmCashDispenseStep implements Step<AtmExecutionContext, Void> {

    private final AtmRepository atmRepository;

    @Override
    public Result<Void> execute(AtmExecutionContext ctx) {
        String atmId = ctx.getAtmId();
        BigDecimal amount = (BigDecimal) ctx.get("amount");

        log.info("Cash Dispense Step: atmId={}, amount={}", atmId, amount);

        // NOTE: Gateway no longer tracks ATM cash balance.
        // Cash inventory is managed exclusively by ATM Server.
        // This step now serves as a placeholder for future gateway-side dispense logic
        // if needed.

        log.info("Cash dispense recorded (ATM Server manages actual inventory)");
        return Result.success(null);
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext ctx, Void outcome, FailureDetail failure) {
        String atmId = ctx.getAtmId();
        BigDecimal amount = (BigDecimal) ctx.get("amount");

        log.warn("Cash Dispense Compensation: atmId={}, amount={}", atmId, amount);

        // NOTE: No compensation needed at Gateway level.
        // ATM Server handles cash reconciliation and compensation.
        // Gateway only compensates account balance (handled in other steps).

        log.info("Cash dispense compensation not required (ATM Server handles inventory)");
        return Result.success(null);
    }
}
