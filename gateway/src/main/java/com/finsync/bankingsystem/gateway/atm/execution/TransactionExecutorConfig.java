package com.finsync.bankingsystem.gateway.atm.execution;

import com.finsync.bankingsystem.gateway.core.executor.SequenceStepExecutor;
import com.finsync.bankingsystem.gateway.core.executor.StepExecutor;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.atm.execution.steps.AtmAvailabilityStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.AtmCashDispenseStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.ExternalWithdrawalStep;
import com.finsync.bankingsystem.gateway.atm.execution.steps.InternalWithdrawalStep;
import lombok.RequiredArgsConstructor;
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

    private final AtmTransactionEventHandler eventHandler;
    private final AtmIdempotencyHandler idempotencyHandler;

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
    public StepExecutor<Void, Void, AtmExecutionContext> internalWithdrawalExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmAvailabilityStep,
                internalWithdrawalStep,
                atmCashDispenseStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalWithdrawalExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmAvailabilityStep,
                externalWithdrawalStep,
                atmCashDispenseStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> internalDepositExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmDepositCheckStep,
                internalDepositStep,
                atmCashAcceptStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalDepositExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmDepositCheckStep,
                externalDepositStep,
                atmCashAcceptStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> internalTransferExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmTransferCheckStep,
                internalTransferStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalTransferExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmTransferCheckStep,
                externalTransferStep,
                internalCreditStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    // Balance Inquiry Steps
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.AtmBalanceCheckStep atmBalanceCheckStep;
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.InternalBalanceStep internalBalanceStep;
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.ExternalBalanceStep externalBalanceStep;

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> internalBalanceExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmBalanceCheckStep,
                internalBalanceStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalBalanceExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmBalanceCheckStep,
                externalBalanceExecutorStepHack()), eventHandler, idempotencyHandler);
    }

    // Slight hack: renaming local variable helper if needed or just using field
    // directly.
    // Wait, externalBalanceExecutor is a field of THIS class? No,
    // externalBalanceExecutor is a method name I am defining!
    // The field is externalBalanceStep.
    // Typo fix: in original code `externalBalanceExecutor` (method) used
    // `externalBalanceStep`.

    private Step<AtmExecutionContext, ?> externalBalanceExecutorStepHack() {
        return externalBalanceStep;
    }

    // Redoing externalBalanceExecutor correctly without helper:
    /*
     * @Bean
     * public StepExecutor<Void, Void, AtmExecutionContext>
     * externalBalanceExecutor() {
     * return new SequenceStepExecutor<>(List.of(
     * atmBalanceCheckStep,
     * externalBalanceStep), eventHandler, idempotencyHandler);
     * }
     */
    // Let's stick to valid clean replacement.

    // PIN Change Steps
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.AtmPinChangeCheckStep atmPinChangeCheckStep;
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.InternalPinChangeStep internalPinChangeStep;
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.ExternalPinChangeStep externalPinChangeStep;

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> internalPinChangeExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmPinChangeCheckStep,
                internalPinChangeStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalPinChangeExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmPinChangeCheckStep,
                externalPinChangeStep), eventHandler, idempotencyHandler);
    }

    // Mini Statement Steps
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.InternalMiniStatementStep internalMiniStatementStep;
    private final com.finsync.bankingsystem.gateway.atm.execution.steps.ExternalMiniStatementStep externalMiniStatementStep;

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> internalMiniStatementExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmBalanceCheckStep,
                internalMiniStatementStep,
                sendMiniStatementEmailStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalMiniStatementExecutor() {
        return new SequenceStepExecutor<>(List.of(
                atmBalanceCheckStep,
                externalMiniStatementStep,
                sendMiniStatementEmailStep), eventHandler, idempotencyHandler);
    }
}
