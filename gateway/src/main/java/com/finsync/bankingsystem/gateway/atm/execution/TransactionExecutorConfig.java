package com.finsync.bankingsystem.gateway.atm.execution;

import com.finsync.bankingsystem.gateway.core.executor.SequenceStepExecutor;
import com.finsync.bankingsystem.gateway.core.executor.StepExecutor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import com.finsync.bankingsystem.gateway.atm.execution.steps.*;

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
    private final InternalCreditStep internalCreditStep;

    // Mail Alert Step
    private final SendTransactionAlertStep sendTransactionAlertStep;
    private final SendMiniStatementEmailStep sendMiniStatementEmailStep;
    private final SessionValidationStep sessionValidationStep;

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> internalWithdrawalExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmAvailabilityStep,
                internalWithdrawalStep,
                atmCashDispenseStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalWithdrawalExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmAvailabilityStep,
                externalWithdrawalStep,
                atmCashDispenseStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> internalDepositExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmDepositCheckStep,
                internalDepositStep,
                atmCashAcceptStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalDepositExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmDepositCheckStep,
                externalDepositStep,
                atmCashAcceptStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> internalTransferExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmTransferCheckStep,
                internalTransferStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalTransferExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmTransferCheckStep,
                externalTransferStep,
                internalCreditStep,
                sendTransactionAlertStep), eventHandler, idempotencyHandler);
    }

    // Balance Inquiry Steps
    private final AtmBalanceCheckStep atmBalanceCheckStep;
    private final InternalBalanceStep internalBalanceStep;
    private final ExternalBalanceStep externalBalanceStep;

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> internalBalanceExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmBalanceCheckStep,
                internalBalanceStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalBalanceExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmBalanceCheckStep,
                externalBalanceStep), eventHandler, idempotencyHandler);
    }

    // PIN Change Steps
    private final AtmPinChangeCheckStep atmPinChangeCheckStep;
    private final InternalPinChangeStep internalPinChangeStep;
    private final ExternalPinChangeStep externalPinChangeStep;

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> internalPinChangeExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmPinChangeCheckStep,
                internalPinChangeStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalPinChangeExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmPinChangeCheckStep,
                externalPinChangeStep), eventHandler, idempotencyHandler);
    }

    // Mini Statement Steps
    private final InternalMiniStatementStep internalMiniStatementStep;
    private final ExternalMiniStatementStep externalMiniStatementStep;

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> internalMiniStatementExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmBalanceCheckStep,
                internalMiniStatementStep,
                sendMiniStatementEmailStep), eventHandler, idempotencyHandler);
    }

    @Bean
    public StepExecutor<Void, Void, AtmExecutionContext> externalMiniStatementExecutor() {
        return new SequenceStepExecutor<>(List.of(
                sessionValidationStep,
                atmBalanceCheckStep,
                externalMiniStatementStep,
                sendMiniStatementEmailStep), eventHandler, idempotencyHandler);
    }
}
