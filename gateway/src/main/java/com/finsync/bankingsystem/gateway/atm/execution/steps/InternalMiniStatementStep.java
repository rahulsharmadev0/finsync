package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import com.finsync.bankingsystem.gateway.domain.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class InternalMiniStatementStep implements TransactionStep<TransactionContext, Void> {

    private final TransactionRepository transactionRepository;

    @Override
    public Result<Void> execute(TransactionContext context) {
        log.debug("Executing InternalMiniStatementStep for context: {}", context.txnId());

        try {
            String accountId = (String) context.getData("accountId");
            if (accountId == null) {
                return Result.failure(new RuntimeException("Account ID not found in context"));
            }

            Integer daysAgo = (Integer) context.getData("daysAgo");
            if (daysAgo == null || daysAgo <= 0) {
                daysAgo = 30;
            }

            LocalDateTime startDate = LocalDateTime.now().minusDays(daysAgo);
            List<Transaction> transactions = transactionRepository.findByAccountIdAndDateRange(accountId,
                    startDate);

            List<MiniStatementDto.TransactionItemDto> items = transactions.stream()
                    .map(txn -> mapToDto(txn, accountId))
                    .collect(Collectors.toList());

            MiniStatementDto.ResponseDto response = MiniStatementDto.ResponseDto.builder()
                    .requestId(context.txnId())
                    .success(true)
                    .message("Mini Statement Generated")
                    .transactions(items)
                    .build();

            context.putData("miniStatementResponse", response);
            return Result.success(null);

        } catch (Exception e) {
            log.error("Error generating mini statement", e);
            return Result.failure(e);
        }
    }

    private MiniStatementDto.TransactionItemDto mapToDto(Transaction txn, String accountId) {
        // Determine DR/CR and Balance
        String drCr;
        java.math.BigDecimal balance;

        // Logic: if sender_account_id == accountId -> DR, balance = senderBalanceAfter
        // if receiver_account_id == accountId -> CR, balance = receiverBalanceAfter

        // Note: For DEPOSIT, sender is usually null. Receiver is the account.
        // For WITHDRAWAL, receiver is usually null. Sender is the account.

        if (accountId.equals(txn.getSenderAccountId())) {
            drCr = "DR";
            balance = txn.getSenderBalanceAfter();
        } else if (accountId.equals(txn.getReceiverAccountId())) {
            drCr = "CR";
            balance = txn.getReceiverBalanceAfter();
        } else {
            // Should not happen given the query, but fallback
            drCr = "NA";
            balance = java.math.BigDecimal.ZERO;
        }

        // Narration: <CHANNEL>-<Remarks>-<DR/CR>-<REFERENCE>
        String remarks = txn.getRemarks() != null ? txn.getRemarks() : "NA";
        // Remarks for Merchant/Entity. If null, maybe use Transaction Type?
        // User said: Merchant / Entity | `remarks` _(or derived)_

        String narration = String.format("%s-%s-%s-%s",
                txn.getChannelType(),
                remarks,
                drCr,
                txn.getTransactionId());

        return MiniStatementDto.TransactionItemDto.builder()
                .date(txn.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE)) // YYYY-MM-DD
                .narration(narration)
                .referenceNumber(txn.getTransactionId())
                .transactionType(drCr)
                .amount(txn.getAmount())
                .balance(balance)
                .build();
    }
}
