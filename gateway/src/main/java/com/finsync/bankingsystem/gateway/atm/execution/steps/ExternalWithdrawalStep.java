package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.cardnetwork.grpc.TransactionResponse;
import com.finsync.bankingsystem.cardnetwork.grpc.TransactionStatus;
import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import com.finsync.bankingsystem.gateway.domain.repository.TransactionRepository;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import com.finsync.bankingsystem.gateway.feature.card.CardNetworkClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import com.finsync.bankingsystem.gateway.atm.execution.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalWithdrawalStep implements TransactionStep<TransactionContext, Void> {

    private final CardNetworkClient cardNetworkClient;
    private final TransactionRepository transactionRepository;

    @Override
    public Result<Void> execute(TransactionContext ctx) {
        String cardNumber = (String) ctx.getData("cardNumber");
        String encryptedPin = (String) ctx.getData("encryptedPin");
        BigDecimal amount = (BigDecimal) ctx.getData("amount");
        String atmId = ctx.atmId();

        log.info("Executing External Withdrawal via Card Network: card=****{}",
                cardNumber.substring(Math.max(0, cardNumber.length() - 4)));

        // 1. Create PENDING audit entry
        String transactionId = Transaction.generateTransactionId(Transaction.ChannelType.ATM);

        // Store for potential compensation usage
        ctx.putData("externalAuditTxnId", transactionId);

        Transaction pendingAudit = Transaction.builderForChannel(Transaction.ChannelType.ATM)
                .transactionId(transactionId)
                .transactionType(Transaction.TransactionType.WITHDRAWAL)
                .amount(amount)
                .currency("INR")
                .channelId(atmId)
                .transactionStatus(Transaction.TransactionStatus.PENDING)
                .remarks("Inter-bank withdrawal via Card Network - Awaiting authorization")
                .build();

        pendingAudit = transactionRepository.save(pendingAudit);
        pendingAudit.markPersisted();

        try {
            // 2. Call Card Network
            String requestId = UUID.randomUUID().toString();
            TransactionResponse networkResponse = cardNetworkClient.processWithdrawal(
                    cardNumber,
                    encryptedPin,
                    atmId,
                    amount.doubleValue(),
                    "INR",
                    requestId);

            if (networkResponse.getStatus() != TransactionStatus.APPROVED) {
                // Update audit to FAILED
                updateAuditStatus(pendingAudit, Transaction.TransactionStatus.FAILED,
                        "Declined: " + networkResponse.getResponseMessage());

                return Result.failure(AtmException.TRANSACTION_FAILED.toException(
                        "Card network declined: " + networkResponse.getResponseMessage()));
            }

            // 3. Success - Update audit to APPROVED
            updateAuditStatus(pendingAudit, Transaction.TransactionStatus.APPROVED,
                    "Approved - Network Ref: " + networkResponse.getTransactionId());

            // Check if network response has balance info
            BigDecimal balanceAfter = BigDecimal.ZERO;
            if (networkResponse.hasBalance()) {
                balanceAfter = BigDecimal.valueOf(networkResponse.getBalance().getValue());
            }

            // Construct a minimal response object or put data in context
            // For consistency with Internal step, we can create a mock
            // TransactionResponseDto or just putting raw data
            ctx.putData("networkTxnId", networkResponse.getTransactionId());
            ctx.putData("balanceAfter", balanceAfter);

            return Result.success(null);

        } catch (Exception e) {
            updateAuditStatus(pendingAudit, Transaction.TransactionStatus.FAILED,
                    "Failed - Network Error: " + e.getMessage());
            return Result.failure(e);
        }
    }

    private void updateAuditStatus(Transaction txn, Transaction.TransactionStatus status, String remarks) {
        txn.setTransactionStatus(status);
        txn.setRemarks(remarks);
        txn.setUpdatedAt(LocalDateTime.now());
        transactionRepository.save(txn);
    }

    @Override
    public Result<Void> compensate(TransactionContext ctx, Void outcome, FailureDetail failure) {
        String transactionId = (String) ctx.getData("externalAuditTxnId");

        log.error(
                "CRITICAL: External Withdrawal succeeded but subsequent step failed. Manual Reconciliation Required for Txn: {}",
                transactionId);
        // In a real system, we would:
        // 1. Send alert to Ops team
        // 2. Mark audit record as "REQUIRES_RECONCILIATION" if possible
        // Since CardNetworkClient has no reverse(), we cannot automatically refund.
        return Result.success(null);
    }
}
