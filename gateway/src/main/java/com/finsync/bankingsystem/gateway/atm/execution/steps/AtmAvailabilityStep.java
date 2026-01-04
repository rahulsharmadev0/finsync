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

@Slf4j
@Component
@RequiredArgsConstructor
public class AtmAvailabilityStep implements Step<AtmExecutionContext, Void> {

    private final AtmRepository atmRepository;

    @Override
    public Result<Void> execute(AtmExecutionContext ctx) {
        String atmId = ctx.getAtmId();

        log.info("Checking ATM availability: atmId={}", atmId);

        Atm atm = atmRepository.findById(atmId)
                .orElseThrow(() -> AtmException.ATM_NOT_FOUND.toException());

        if (!Boolean.TRUE.equals(atm.getCashWithdrawalEnabled())) {
            return Result
                    .failure(AtmException.SERVICE_UNAVAILABLE.toException("Cash withdrawal not enabled on this ATM"));
        }

        // NOTE: Cash availability is validated by ATM Server before sending request.
        // Gateway only validates service availability and account balance.
        // ATM Server is the single source of truth for physical cash inventory.

        return Result.success(null);
    }
}
