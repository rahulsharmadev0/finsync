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

import com.finsync.bankingsystem.gateway.atm.execution.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class AtmBalanceCheckStep implements TransactionStep<TransactionContext, Void> {

    private final AtmRepository atmRepository;

    @Override
    public Result<Void> execute(TransactionContext context) {
        String atmId = context.atmId();

        Atm atm = atmRepository.findById(atmId)
                .orElseThrow(() -> AtmException.ATM_NOT_FOUND.toException());

        atm.markPersisted();

        if (!Boolean.TRUE.equals(atm.getBalanceInquiryEnabled())) {
            log.error("Balance Inquiry not enabled for ATM: {}", atmId);
            throw AtmException.TRANSACTION_FAILED.toException("Balance Inquiry not enabled on this ATM");
        }

        log.info("ATM {} validated for Balance Inquiry", atmId);
        return Result.success(null);
    }

    @Override
    public Result<Void> compensate(TransactionContext context, Void outcome, FailureDetail failure) {
        // Read-only step
        return Result.success(null);
    }
}
