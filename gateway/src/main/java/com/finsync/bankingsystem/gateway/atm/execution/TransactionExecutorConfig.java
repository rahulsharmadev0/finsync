package com.finsync.bankingsystem.gateway.atm.execution;

import com.finsync.bankingsystem.gateway.atm.execution.DefaultTransactionExecutor;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionExecutor;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.AtmAvailabilityStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.AtmCashDispenseStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.ExternalWithdrawalStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.InternalWithdrawalStep;
import com.finsync.bankingsystem.gateway.feature.transaction.IdempotencyService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

import com.finsync.bankingsystem.gateway.atm.execution.steps.AtmCashAcceptStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.AtmDepositCheckStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.ExternalDepositStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.InternalDepositStep;

import com.finsync.bankingsystem.gateway.atm.execution.steps.AtmTransferCheckStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.ExternalTransferStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.InternalTransferStep;

@Configuration
@RequiredArgsConstructor
public class TransactionExecutorConfig {

    private final ApplicationEventPublisher eventPublisher;
    private final IdempotencyService idempotencyService;

    // Steps
    private final AtmAvailabilityStep atmAvailabilityStep;
    private final InternalWithdrawalStep internalWithdrawalStep;
    private final ExternalWithdrawalStep externalWithdrawalStep;
    private final AtmCashDispenseStep atmCashDispenseStep;

    // Deposit Steps
    private final AtmDepositCheckStep atmDepositCheckStep;
    private final InternalDepositStep internalDepositStep;
    private final ExternalDepositStep externalDepositStep;
    private final AtmCashAcceptStep atmCashAcceptStep;

    // Transfer Steps
    private final AtmTransferCheckStep atmTransferCheckStep;
    private final InternalTransferStep internalTransferStep;
    private final ExternalTransferStep externalTransferStep;
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.InternalCreditStep internalCreditStep;

    // Mail Alert Step
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.SendTransactionAlertStep sendTransactionAlertStep;

    // Mini Statement Email Step
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.SendMiniStatementEmailStep sendMiniStatementEmailStep;

    @Bean
    public TransactionExecutor<Void, Void> internalWithdrawalExecutor() {
        // Pipeline: Check Availability -> Debit Account -> Dispense Cash -> Send Email
        // Alert
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmAvailabilityStep,
                internalWithdrawalStep,
                atmCashDispenseStep,
                sendTransactionAlertStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }

    @Bean
    public TransactionExecutor<Void, Void> externalWithdrawalExecutor() {
        // Pipeline: Check Availability -> Call Card Network -> Dispense Cash -> Send
        // Email Alert
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmAvailabilityStep,
                externalWithdrawalStep,
                atmCashDispenseStep,
                sendTransactionAlertStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }

    @Bean
    public TransactionExecutor<Void, Void> internalDepositExecutor() {
        // Pipeline: Check Availability -> Credit Account -> Accept Cash -> Send Email
        // Alert
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmDepositCheckStep,
                internalDepositStep,
                atmCashAcceptStep,
                sendTransactionAlertStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }

    @Bean
    public TransactionExecutor<Void, Void> externalDepositExecutor() {
        // Pipeline: Check Availability -> Call Network -> Accept Cash -> Send Email
        // Alert
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmDepositCheckStep,
                externalDepositStep,
                atmCashAcceptStep,
                sendTransactionAlertStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }

    @Bean
    public TransactionExecutor<Void, Void> internalTransferExecutor() {
        // Pipeline: Check Availability -> Transfer (Debit Sender, Credit Receiver) ->
        // Send Email Alert
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmTransferCheckStep,
                internalTransferStep,
                sendTransactionAlertStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }

    @Bean
    public TransactionExecutor<Void, Void> externalTransferExecutor() {
        // Pipeline: Check Availability -> External Transfer (Auth) -> Internal Credit
        // (if Applicable) -> Send Email
        // Alert
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmTransferCheckStep,
                externalTransferStep,
                internalCreditStep, // Attempt to credit local if recipient is internal
                sendTransactionAlertStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }

    // Balance Inquiry Steps
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.AtmBalanceCheckStep atmBalanceCheckStep;
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.InternalBalanceStep internalBalanceStep;
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.ExternalBalanceStep externalBalanceStep;

    @Bean
    public TransactionExecutor<Void, Void> internalBalanceExecutor() {
        // Pipeline: Check Availability -> Internal Balance Fetch
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmBalanceCheckStep,
                internalBalanceStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }

    @Bean
    public TransactionExecutor<Void, Void> externalBalanceExecutor() {
        // Pipeline: Check Availability -> External Balance (Network Call)
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmBalanceCheckStep,
                externalBalanceStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }

    // PIN Change Steps
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.AtmPinChangeCheckStep atmPinChangeCheckStep;
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.InternalPinChangeStep internalPinChangeStep;
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.ExternalPinChangeStep externalPinChangeStep;

    @Bean
    public TransactionExecutor<Void, Void> internalPinChangeExecutor() {
        // Pipeline: Check Availability -> Internal Pin Change
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmPinChangeCheckStep,
                internalPinChangeStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }

    @Bean
    public TransactionExecutor<Void, Void> externalPinChangeExecutor() {
        // Pipeline: Check Availability -> External Pin Change (Placeholder)
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmPinChangeCheckStep,
                externalPinChangeStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }

    // Mini Statement Steps
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.InternalMiniStatementStep internalMiniStatementStep;
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.ExternalMiniStatementStep externalMiniStatementStep;

    @Bean
    public TransactionExecutor<Void, Void> internalMiniStatementExecutor() {
        // Pipeline: Check Availability -> Internal Mini Statement -> Send Email
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmBalanceCheckStep, // Reuse balance check for availability/auth checks
                internalMiniStatementStep,
                sendMiniStatementEmailStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }

    @Bean
    public TransactionExecutor<Void, Void> externalMiniStatementExecutor() {
        // Pipeline: Check Availability -> External Mini Statement -> Send Email
        List<TransactionStep<TransactionContext, ?>> steps = List.of(
                atmBalanceCheckStep,
                externalMiniStatementStep,
                sendMiniStatementEmailStep);
        return new DefaultTransactionExecutor<>(steps, eventPublisher, idempotencyService);
    }
}
