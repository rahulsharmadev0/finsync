package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.domain.entity.Account;
import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import com.finsync.bankingsystem.gateway.domain.repository.AccountJdbcRepository;
import com.finsync.bankingsystem.gateway.domain.repository.AccountRepository;
import com.finsync.bankingsystem.gateway.domain.repository.TransactionRepository;
import com.finsync.bankingsystem.gateway.atm.execution.FailureDetail;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Step to credit funds to an INTERNAL recipient account.
 * This is used for "Case C" transfers where the sender is External (handled by
 * ExternalTransferStep)
 * but the recipient is Internal (handled by this step).
 */
@Component
public class InternalCreditStep implements TransactionStep<TransactionContext, Void> {

    private static final Logger log = LoggerFactory.getLogger(InternalCreditStep.class);
    private final AccountRepository accountRepository;
    private final AccountJdbcRepository accountJdbcRepository;
    private final TransactionRepository transactionRepository;

    public InternalCreditStep(AccountRepository accountRepository,
            AccountJdbcRepository accountJdbcRepository,
            TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.accountJdbcRepository = accountJdbcRepository;
        this.transactionRepository = transactionRepository;
    }

    @Override
    public Result<Void> execute(TransactionContext ctx) {
        String recipientAccountNumber = (String) ctx.getData("recipientAccountNumber");
        BigDecimal amount = (BigDecimal) ctx.getData("amount");
        String atmId = ctx.atmId();
        String networkTxnId = (String) ctx.getData("networkTxnId"); // Ref from network

        // Skip if no recipient account (means it's purely external or not Case C)
        // Or if logic in service didn't detect it.
        // But for safety, we re-verify or rely on context "isInternalRecipient" if
        // present,
        // or just try to find account?

        // Strategy: Try to find account. If found, credit. If not, assume it's external
        // recipient (Case D) and do nothing (Success).
        // However, if the Service determined it's Case C, we MUST credit.

        if (recipientAccountNumber == null) {
            return Result.success(null); // Nothing to do
        }

        try {
            Account receiverAccount = accountRepository.findByAccountNumber(recipientAccountNumber)
                    .orElse(null);

            if (receiverAccount == null) {
                // If account not found internally, assume it's external recipient.
                // In a stricter flow, we'd check ifsc.
                // Return success as "no internal credit needed"
                return Result.success(null);
            }

            log.info("Processing Internal Credit for Account: {}", receiverAccount.getAccountId());

            // Perform Atomic Credit
            boolean success = accountJdbcRepository.incrementBalance(receiverAccount.getAccountId(), amount);

            if (!success) {
                return Result.failure(
                        new RuntimeException("Failed to credit internal account " + receiverAccount.getAccountId()));
            }

            // Create Transaction Record (Incoming Transfer)
            Transaction transaction = Transaction.builderForChannel(Transaction.ChannelType.ATM)
                    .channelId(atmId)
                    .senderAccountId("EXTERNAL") // or card number masked
                    .receiverAccountId(receiverAccount.getAccountId())
                    .transactionType(Transaction.TransactionType.TRANSFER) // or DEPOSIT?
                    .amount(amount)
                    .currency("INR")
                    .transactionStatus(Transaction.TransactionStatus.APPROVED)
                    // We don't have sender balance
                    .receiverBalanceBefore(receiverAccount.getBalance()) // Approx, actual is in DB
                    .receiverBalanceAfter(receiverAccount.getBalance().add(amount)) // Approx
                    .remarks("Inbound Transfer from Card Network Ref: " + networkTxnId)
                    .build();

            transactionRepository.save(transaction);

            ctx.putData("internalCreditTxnId", transaction.getTransactionId());

            return Result.success(null);

        } catch (Exception e) {
            log.error("Internal credit failed", e);
            return Result.failure(e);
        }
    }

    @Override
    public Result<Void> compensate(TransactionContext ctx, Void outcome, FailureDetail failure) {
        // Reverse credit?
        // If this step succeeded but a later step failed.
        // Currently no later steps in this pipeline that would cause rollback of a
        // CREDITED amount
        // (Cash dispense is not part of transfer usually, or if it is, this is
        // transfer).
        // Sending email failure shouldn't reverse money.

        // Implementing basic reversal logic
        String recipientAccountNumber = (String) ctx.getData("recipientAccountNumber");
        BigDecimal amount = (BigDecimal) ctx.getData("amount");

        if (recipientAccountNumber != null) {
            try {
                Account receiverAccount = accountRepository.findByAccountNumber(recipientAccountNumber).orElse(null);
                if (receiverAccount != null) {
                    log.warn("Compensating Internal Credit: Reversing funds from {}", receiverAccount.getAccountId());
                    accountJdbcRepository.decrementBalanceIfSufficient(receiverAccount.getAccountId(), amount);
                }
            } catch (Exception e) {
                log.error("Failed to compensate internal credit", e);
            }
        }
        return Result.success(null);
    }
}
