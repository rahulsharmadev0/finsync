package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.feature.transaction.TransactionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class InternalWithdrawalStep implements Step<AtmExecutionContext, Void> {

    private final TransactionService transactionService;

    @Override
    public Result<Void> execute(AtmExecutionContext ctx) {
        String accountId = (String) ctx.get("accountId");
        BigDecimal amount = (BigDecimal) ctx.get("amount");
        String atmId = ctx.getAtmId();

        log.info("Executing Internal Withdrawal: accountId={}, amount={}", accountId, amount);

        try {
            TransactionResponseDto response = transactionService.createDebitTransaction(
                    accountId,
                    amount,
                    "INR",
                    Transaction.ChannelType.ATM,
                    atmId,
                    "Withdrawal via internal processing");

            // Store response for final output construction
            ctx.store("transactionResponse", response);

            return Result.success(null);
        } catch (Exception e) {
            return Result.failure(e);
        }
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext ctx, Void outcome, FailureDetail failure) {
        String accountId = (String) ctx.get("accountId");
        BigDecimal amount = (BigDecimal) ctx.get("amount");
        String atmId = ctx.getAtmId();

        log.warn("Compensating Internal Withdrawal: Refund {} to account {}", amount, accountId);

        try {
            transactionService.createCreditTransaction(
                    accountId,
                    amount,
                    "INR",
                    Transaction.ChannelType.ATM,
                    atmId,
                    "Refund for failed ATM withdrawal: " + failure.getMessage());
        } catch (Exception e) {
            log.error("Failed to compensate Internal Withdrawal for account: {}", accountId, e);
            return Result.failure(e);
        }
        return Result.success(null);
    }
}
