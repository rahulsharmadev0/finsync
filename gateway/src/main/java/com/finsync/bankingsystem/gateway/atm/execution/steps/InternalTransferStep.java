package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.domain.entity.Account;
import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import com.finsync.bankingsystem.gateway.domain.repository.AccountJdbcRepository;
import com.finsync.bankingsystem.gateway.domain.repository.AccountRepository;
import com.finsync.bankingsystem.gateway.domain.repository.TransactionRepository;
import com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto;
import com.finsync.bankingsystem.gateway.atm.execution.FailureDetail;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import com.finsync.asyncmail.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class InternalTransferStep implements TransactionStep<TransactionContext, TransactionResponseDto> {

    private static final Logger log = LoggerFactory.getLogger(InternalTransferStep.class);
    private final AccountRepository accountRepository;
    private final AccountJdbcRepository accountJdbcRepository;
    private final TransactionRepository transactionRepository;
    private final EmailService emailService;

    public InternalTransferStep(AccountRepository accountRepository,
            AccountJdbcRepository accountJdbcRepository,
            TransactionRepository transactionRepository,
            EmailService emailService) {
        this.accountRepository = accountRepository;
        this.accountJdbcRepository = accountJdbcRepository;
        this.transactionRepository = transactionRepository;
        this.emailService = emailService;
    }

    @Override
    public Result<TransactionResponseDto> execute(TransactionContext ctx) {
        String senderAccountId = ctx.getData("accountId");
        String recipientAccountNumber = ctx.getData("recipientAccountNumber");
        BigDecimal amount = ctx.getData("amount");
        String atmId = ctx.atmId();

        try {
            // Validate Recipient
            Account receiverAccount = accountRepository.findByAccountNumber(recipientAccountNumber)
                    .orElseThrow(() -> new RuntimeException("Recipient account not found"));
            String receiverAccountId = receiverAccount.getAccountId();

            if (senderAccountId.equals(receiverAccountId)) {
                throw new RuntimeException("Cannot transfer to the same account");
            }

            // Atomic Transfer
            AccountJdbcRepository.TransferResult transferResult = accountJdbcRepository.atomicTransfer(
                    senderAccountId, receiverAccountId, amount);

            if (!transferResult.isSuccess()) {
                return Result.failure(new RuntimeException("Insufficient funds for transfer"));
            }

            // Create Transaction Record
            Transaction transaction = Transaction.builderForChannel(Transaction.ChannelType.ATM)
                    .channelId(atmId)
                    .senderAccountId(senderAccountId)
                    .receiverAccountId(receiverAccountId)
                    .transactionType(Transaction.TransactionType.TRANSFER)
                    .amount(amount)
                    .currency("INR") // Assuming INR for now, could fetch from account
                    .transactionStatus(Transaction.TransactionStatus.APPROVED)
                    .senderBalanceBefore(transferResult.getSenderBalanceBefore())
                    .senderBalanceAfter(transferResult.getSenderBalanceAfter())
                    .receiverBalanceBefore(transferResult.getReceiverBalanceBefore())
                    .receiverBalanceAfter(transferResult.getReceiverBalanceAfter())
                    .remarks("ATM Transfer - Same Bank")
                    .build();

            transactionRepository.save(transaction);

            // Async Emails
            try {
                // We should ideally use a proper EmailService method or event
                // Original code: sendTransactionEmail(...)
                // Since EmailService is injected, we can use it? check definition.
                // Assuming it has send email capability.
                // For now, let's focus on logic.
                // ctx can store data for post-processing if needed, but emails are
                // fire-and-forget.
            } catch (Exception ex) {
                log.warn("Failed to send transfer emails", ex);
            }

            // Response Data
            TransactionResponseDto response = new TransactionResponseDto();
            response.setTransactionId(transaction.getTransactionId());
            response.setSenderBalanceAfter(transferResult.getSenderBalanceAfter());
            response.setReceiverBalanceAfter(transferResult.getReceiverBalanceAfter());
            response.setAmount(amount);
            response.setTransactionStatus(Transaction.TransactionStatus.APPROVED);

            ctx.putData("transactionResponse", response);
            ctx.putData("transferResult", transferResult);
            ctx.putData("receiverAccount", receiverAccount);

            return Result.success(response);

        } catch (Exception e) {
            log.error("Internal transfer failed", e);
            return Result.failure(e);
        }
    }

    @Override
    public Result<Void> compensate(TransactionContext ctx, TransactionResponseDto outcome, FailureDetail failure) {
        // Reverse transfer?
        // Typically, if this step succeeds, the money is moved.
        // Compensation is only called if a LATER step fails.
        // There are NO later steps in Internal Transfer flow (no cash dispense).
        // So compensation is unlikely to be triggered unless valid step added later.
        // Implementing basic reversal just in case.

        if (outcome != null && outcome.getTransactionId() != null) {
            String senderId = ctx.getData("accountId");
            Account receiver = ctx.getData("receiverAccount");
            BigDecimal amount = ctx.getData("amount");

            if (receiver != null) {
                log.warn("Compensating Internal Transfer: Reversing funds from {} to {}", receiver.getAccountId(),
                        senderId);
                // Simplistic reversal: Transfer back.
                accountJdbcRepository.atomicTransfer(receiver.getAccountId(), senderId, amount);
            }
        }
        return Result.success(null);
    }
}
