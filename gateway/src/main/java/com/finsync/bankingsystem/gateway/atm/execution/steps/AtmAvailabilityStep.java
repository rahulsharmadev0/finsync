package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.domain.entity.Atm;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Slf4j
@Component
@RequiredArgsConstructor
public class AtmAvailabilityStep implements TransactionStep<TransactionContext, Void> {

    private final AtmRepository atmRepository;

    @Override
    public Result<Void> execute(TransactionContext ctx) {
        String atmId = ctx.atmId();
        BigDecimal amount = (BigDecimal) ctx.getData("amount");

        log.info("Checking ATM availability: atmId={}, amount={}", atmId, amount);

        Atm atm = atmRepository.findById(atmId)
                .orElseThrow(() -> AtmException.ATM_OUT_OF_CASH.toException());

        if (!Boolean.TRUE.equals(atm.getCashWithdrawalEnabled())) {
            return Result
                    .failure(AtmException.SERVICE_UNAVAILABLE.toException("Cash withdrawal not enabled on this ATM"));
        }

        if (atm.getCurrentCashBalance().compareTo(amount) < 0) {
            return Result.failure(AtmException.ATM_OUT_OF_CASH.toException("ATM does not have sufficient cash"));
        }

        // Store ATM object for later steps to use if needed (optimization)
        // ctx.putData("atm", atm);

        return Result.success(null);
    }
}
