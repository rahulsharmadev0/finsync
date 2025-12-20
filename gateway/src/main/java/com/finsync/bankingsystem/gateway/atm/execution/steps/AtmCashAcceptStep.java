package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.domain.entity.Atm;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

import com.finsync.bankingsystem.gateway.atm.execution.FailureDetail;

@Component
public class AtmCashAcceptStep implements TransactionStep<TransactionContext, Void> {

    private static final Logger log = LoggerFactory.getLogger(AtmCashAcceptStep.class);
    private final AtmRepository atmRepository;

    public AtmCashAcceptStep(AtmRepository atmRepository) {
        this.atmRepository = atmRepository;
    }

    @Override
    public Result<Void> execute(TransactionContext ctx) {
        String atmId = ctx.atmId();
        BigDecimal amount = ctx.getData("amount");

        // Ideally ATM entity is already in context from Check step, but robust to
        // refetch
        Atm atm = (Atm) ctx.getData("atm");
        if (atm == null) {
            atm = atmRepository.findById(atmId)
                    .orElseThrow(() -> AtmException.ATM_NOT_FOUND.toException());
        }

        // Ensure entity is treated as existing record for UPDATE
        atm.markPersisted();

        // Increment cash balance (Deposit functionality adds cash to the machine)
        atm.setCurrentCashBalance(atm.getCurrentCashBalance().add(amount));
        atmRepository.save(atm);
        log.info("ATM {} cash balance incremented by {}. New Balance: {}", atmId, amount, atm.getCurrentCashBalance());

        return Result.success(null);
    }

    @Override
    public Result<Void> compensate(TransactionContext ctx, Void outcome, FailureDetail failure) {
        String atmId = ctx.atmId();
        BigDecimal amount = ctx.getData("amount");

        try {
            Atm atm = atmRepository.findById(atmId).orElse(null);
            if (atm != null) {
                atm.markPersisted();
                // Decrement cash balance (Compensation: Remove the added cash logic)
                // In reality, this might mean we "un-accept" logically, but physical cash is in
                // bin.
                // However, logically the machine balance should reflect what we tried to
                // transact.
                atm.setCurrentCashBalance(atm.getCurrentCashBalance().subtract(amount));
                atmRepository.save(atm);
                log.info("Compensation: ATM {} cash balance decremented by {}", atmId, amount);
            }
        } catch (Exception e) {
            log.error("Failed to compensate ATM Cash Accept for atmId={}", atmId, e);
            return Result.failure(e);
        }
        return Result.success(null);
    }
}
