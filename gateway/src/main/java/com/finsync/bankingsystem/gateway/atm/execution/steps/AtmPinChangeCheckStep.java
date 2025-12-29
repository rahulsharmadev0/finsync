package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.domain.entity.Atm;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class AtmPinChangeCheckStep implements Step<AtmExecutionContext, Void> {

    private final AtmRepository atmRepository;

    @Override
    public Result<Void> execute(AtmExecutionContext context) {
        String atmId = context.getAtmId();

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
    public Result<Void> compensate(AtmExecutionContext context, Void outcome, FailureDetail failure) {
        // Read-only step, no compensation needed
        return Result.success(null);
    }
}
