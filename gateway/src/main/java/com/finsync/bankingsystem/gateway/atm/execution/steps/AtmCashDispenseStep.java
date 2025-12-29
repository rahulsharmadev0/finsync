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

        log.info("Dispensing Cash: atmId={}, amount={}", atmId, amount);

        try {
            Atm atm = atmRepository.findById(atmId).orElseThrow();
            atm.markPersisted();
            // We assume existence checked in AvailabilityStep, but good to be safe.
            // Note: In high concurrency, we might want to do atomic update or select for
            // update again.
            // For now, simpler approach:

            atm.setCurrentCashBalance(atm.getCurrentCashBalance().subtract(amount));
            atmRepository.save(atm);

            return Result.success(null);
        } catch (Exception e) {
            return Result.failure(e);
        }
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext ctx, Void outcome, FailureDetail failure) {
        String atmId = ctx.getAtmId();
        BigDecimal amount = (BigDecimal) ctx.get("amount");

        log.warn("Compensating Cash Dispense: Re-crediting {} to ATM {}", amount, atmId);

        try {
            Atm atm = atmRepository.findById(atmId).orElseThrow();
            atm.markPersisted();
            atm.setCurrentCashBalance(atm.getCurrentCashBalance().add(amount));
            atmRepository.save(atm);
        } catch (Exception e) {
            log.error("Failed to compensate ATM cash balance for atm: {}", atmId, e);
            return Result.failure(e);
        }
        return Result.success(null);
    }
}
