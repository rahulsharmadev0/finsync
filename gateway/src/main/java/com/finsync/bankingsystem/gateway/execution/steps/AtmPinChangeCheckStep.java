package com.finsync.bankingsystem.gateway.execution.steps;

import com.finsync.bankingsystem.gateway.domain.model.Atm;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.execution.Result;
import com.finsync.bankingsystem.gateway.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.exception.AtmException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import com.finsync.bankingsystem.gateway.execution.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class AtmPinChangeCheckStep implements TransactionStep<TransactionContext, Void> {

    private final AtmRepository atmRepository;

    @Override
    public Result<Void> execute(TransactionContext context) {
        String atmId = context.atmId();

        Atm atm = atmRepository.findById(atmId)
                .orElseThrow(() -> AtmException.ATM_NOT_FOUND.toException());

        atm.markPersisted();

        if (!Boolean.TRUE.equals(atm.getPinChangeEnabled())) {
            log.error("PIN change not enabled for ATM: {}", atmId);
            throw AtmException.TRANSACTION_FAILED.toException("PIN change not enabled on this ATM");
        }

        // Store ATM object if needed later, though not explicitly required by next
        // steps currently
        // context.putData("atm", atm);

        log.info("ATM {} validated for PIN change", atmId);
        return Result.success(null);
    }

    @Override
    public Result<Void> compensate(TransactionContext context, Void outcome, FailureDetail failure) {
        // Read-only step, no compensation needed
        return Result.success(null);
    }
}
