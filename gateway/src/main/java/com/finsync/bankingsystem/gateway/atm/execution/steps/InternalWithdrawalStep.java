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
public class InternalWithdrawalStep implements Step<AtmExecutionContext, TransactionResponseDto> {

    private final TransactionService transactionService;

    @Override
    public Result<TransactionResponseDto> execute(AtmExecutionContext ctx) {
        // Use typed accessors instead of string-keyed map
        String accountId = ctx.requireAccountId();
        BigDecimal amount = ctx.requireAmount();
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

            // Store in typed field
            ctx.setTransactionResponse(response);

            // Return typed result (GAP-004 fix)
            return Result.success(response);
        } catch (Exception e) {
            return Result.failure(e);
        }
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext ctx, TransactionResponseDto outcome, FailureDetail failure) {
        String accountId = ctx.getAccountId();
        BigDecimal amount = ctx.getAmount();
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
