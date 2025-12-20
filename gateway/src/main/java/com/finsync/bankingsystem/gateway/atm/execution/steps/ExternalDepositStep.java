package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.cardnetwork.grpc.TransactionResponse;
import com.finsync.bankingsystem.cardnetwork.grpc.TransactionStatus;
import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import com.finsync.bankingsystem.gateway.domain.entity.Transaction.ChannelType;
import com.finsync.bankingsystem.gateway.domain.repository.TransactionRepository;
import com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import com.finsync.bankingsystem.gateway.atm.execution.FailureDetail;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.feature.card.CardNetworkClient;
import com.finsync.bankingsystem.gateway.feature.card.CardNetworkClient.CardNetworkException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Component
public class ExternalDepositStep implements TransactionStep<TransactionContext, TransactionResponseDto> {

    private static final Logger log = LoggerFactory.getLogger(ExternalDepositStep.class);
    private final CardNetworkClient cardNetworkClient;
    private final TransactionRepository transactionRepository;

    public ExternalDepositStep(CardNetworkClient cardNetworkClient, TransactionRepository transactionRepository) {
        this.cardNetworkClient = cardNetworkClient;
        this.transactionRepository = transactionRepository;
    }

    @Override
    public Result<TransactionResponseDto> execute(TransactionContext ctx) {
        String cardNumber = ctx.getData("cardNumber");
        String encryptedPin = ctx.getData("encryptedPin");
        BigDecimal amount = ctx.getData("amount");
        String atmId = ctx.atmId();

        // 1. Create PENDING audit entry
        // 1. Create PENDING audit entry
        String transactionId = Transaction.generateTransactionId(ChannelType.ATM);
        Transaction pendingAudit = Transaction.builderForChannel(ChannelType.ATM)
                .transactionId(transactionId)
                .transactionType(Transaction.TransactionType.DEPOSIT) // Should be DEPOSIT
                .amount(amount)
                .currency("INR")
                .channelId(atmId)
                .transactionStatus(Transaction.TransactionStatus.PENDING)
                .remarks("Inter-bank deposit via Card Network - Awaiting authorization")
                .build();

        pendingAudit = transactionRepository.save(pendingAudit);
        pendingAudit.markPersisted();

        ctx.putData("auditTxnId", transactionId);
        try {
            String requestId = UUID.randomUUID().toString();
            // 2. Call Card Network
            TransactionResponse networkResponse = cardNetworkClient.processDeposit(
                    cardNumber,
                    encryptedPin,
                    atmId,
                    amount.doubleValue(),
                    "INR",
                    requestId);

            // 3. Process Response
            if (networkResponse.getStatus() != TransactionStatus.APPROVED) {
                // Failure
                pendingAudit.setTransactionStatus(Transaction.TransactionStatus.FAILED);
                pendingAudit.setRemarks("Deposit declined by Card Network: " + networkResponse.getResponseMessage());
                pendingAudit.setUpdatedAt(LocalDateTime.now());
                transactionRepository.save(pendingAudit);
                return Result.failure(AtmException.TRANSACTION_FAILED.toException(
                        "Card network declined: " + networkResponse.getResponseMessage()));
            }

            // Success
            pendingAudit.setTransactionStatus(Transaction.TransactionStatus.APPROVED);
            pendingAudit.setRemarks("ATM Deposit via Card Network - Ref: " + networkResponse.getTransactionId());
            pendingAudit.setUpdatedAt(LocalDateTime.now());
            pendingAudit = transactionRepository.save(pendingAudit);

            ctx.putData("networkTxnId", networkResponse.getTransactionId());
            ctx.putData("balanceAfter", BigDecimal.valueOf(networkResponse.getBalance().getValue()));

            return Result.success(TransactionResponseDto.fromEntity(pendingAudit));
        } catch (CardNetworkException e) {
            log.error("Card Network deposit failed", e);
            pendingAudit.setTransactionStatus(Transaction.TransactionStatus.FAILED);
            pendingAudit.setRemarks("Deposit failed - Network Error: " + e.getMessage());
            pendingAudit.setUpdatedAt(LocalDateTime.now());
            transactionRepository.save(pendingAudit);

            return Result.failure(AtmException.SERVICE_UNAVAILABLE.toException("Card Network Unavailable"));
        }
    }

    @Override
    public Result<Void> compensate(TransactionContext ctx, TransactionResponseDto outcome, FailureDetail failure) {
        String transactionId = ctx.getData("auditTxnId");
        if (transactionId != null) {
            // Update audit to FAILED if not already
            transactionRepository.findById(transactionId).ifPresent(txn -> {
                if (txn.getTransactionStatus() == Transaction.TransactionStatus.APPROVED) {
                    // Critical: We approved the deposit at network but subsequent step failed.
                    // We cannot automatically reverse a deposit at network usually without API.
                    // Log for manual reconciliation.
                    log.error(
                            "CRITICAL: External Deposit {} was APPROVED by network but local processing failed. Manual reconciliation required!",
                            transactionId);

                    txn.setTransactionStatus(Transaction.TransactionStatus.FAILED);
                    txn.setRemarks(txn.getRemarks() + " - LOCAL FAILURE AFTER NET SUCCESS: " + failure.getMessage());
                    txn.setUpdatedAt(LocalDateTime.now());
                    transactionRepository.save(txn);
                } else {
                    // Just ensure it's marked failed
                    txn.setTransactionStatus(Transaction.TransactionStatus.FAILED);
                    txn.setUpdatedAt(LocalDateTime.now());
                    transactionRepository.save(txn);
                }
            });
        }
        return Result.success(null);
    }
}
