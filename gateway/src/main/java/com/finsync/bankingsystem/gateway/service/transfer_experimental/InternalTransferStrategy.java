package com.finsync.bankingsystem.gateway.service.transfer_experimental;

import com.finsync.bankingsystem.gateway.domain.model.Account;
import com.finsync.bankingsystem.gateway.domain.model.Card;
import com.finsync.bankingsystem.gateway.domain.model.Transaction;
import com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Strategy for internal (same-bank) transfers.
 * 
 * Handles transfers where BOTH sender and receiver are in our bank.
 * This is the most common scenario (80-90% of transfers).
 * 
 * Flow:
 * 1. Validate PIN
 * 2. Check not same account
 * 3. Atomic debit sender + credit receiver
 * 4. Create APPROVED transaction
 * 5. Return response
 * 
 * Characteristics:
 * - No Card Network call (fast)
 * - Direct database operations
 * - Transaction status is immediately APPROVED
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InternalTransferStrategy implements TransferStrategy {
    
    private final TransferHelper helper;
    
    @Override
    public TransferResponse execute(TransferContext context) {
        log.info("Executing INTERNAL transfer strategy: txnId={}", context.getTransactionId());
        
        // Extract entities
        Card senderCard = context.getSenderCard().orElseThrow();
        Account senderAccount = context.getSenderAccount().orElseThrow();
        Account receiverAccount = context.getReceiverAccount().orElseThrow();
        
        String senderAccountId = senderAccount.getAccountId();
        String receiverAccountId = receiverAccount.getAccountId();
        BigDecimal amount = context.getRequest().getAmount();
        
        // Validate PIN
        if (!context.getRequest().getEncryptedPin().equals(senderCard.getEncryptedPin())) {
            throw new RuntimeException("Invalid PIN!");
        }
        
        // Check not same account
        if (senderAccountId.equals(receiverAccountId)) {
            throw new RuntimeException("Cannot transfer to the same account");
        }
        
        log.info("Processing same-bank transfer: from={}, to={}, amount={}",
                senderAccount.getAccountNumber(), 
                receiverAccount.getAccountNumber(), 
                amount);
        
        // Atomically debit sender
        boolean senderUpdated = context.getAccountJdbcRepository()
            .decrementBalanceIfSufficient(senderAccountId, amount);
        
        if (!senderUpdated) {
            throw new RuntimeException("Insufficient balance or concurrent modification");
        }
        
        // Atomically credit receiver
        context.getAccountJdbcRepository().incrementBalance(receiverAccountId, amount);
        
        // Read balances after updates
        BigDecimal senderBalanceAfter = context.getAccountJdbcRepository().getBalance(senderAccountId);
        BigDecimal senderBalanceBefore = senderBalanceAfter.add(amount);
        
        BigDecimal receiverBalanceAfter = context.getAccountJdbcRepository().getBalance(receiverAccountId);
        BigDecimal receiverBalanceBefore = receiverBalanceAfter.subtract(amount);
        
        // Create APPROVED transaction (we own both accounts)
        Transaction transaction = Transaction.builder()
                .transactionId(context.getTransactionId())
                .senderAccountId(senderAccountId)
                .receiverAccountId(receiverAccountId)
                .transactionType(Transaction.TransactionType.TRANSFER)
                .amount(amount)
                .currency(senderAccount.getCurrency())
                .channelType(Transaction.ChannelType.ATM)
                .channelId(context.getRequest().getAtmId())
                .transactionStatus(Transaction.TransactionStatus.APPROVED)
                .senderBalanceBefore(senderBalanceBefore)
                .senderBalanceAfter(senderBalanceAfter)
                .receiverBalanceBefore(receiverBalanceBefore)
                .receiverBalanceAfter(receiverBalanceAfter)
                .remarks("ATM Transfer - Same Bank")
                .createdAt(LocalDateTime.now())
                .build();
        
        context.getTransactionRepository().save(transaction);
        
        // Build response
        TransferResponse response = TransferResponse.builder()
                .transactionId(context.getTransactionId())
                .status(Transaction.TransactionStatus.APPROVED)
                .amount(amount)
                .recipientAccountNumber(context.getRequest().getRecipientAccountNumber())
                .balanceAfter(senderBalanceAfter)
                .message("Transfer successful (same bank)")
                .build();
        
        // Store idempotency
        helper.storeIdempotency(
                context.getRequest().getAtmId(),
                context.getIdempotencyKey(),
                context.getSession().getSessionId(),
                context.getTransactionId(),
                response,
                context.getIdempotencyJdbcRepository(),
                context.getObjectMapper()
        );
        
        log.info("Same-bank transfer successful: txnId={}, amount={}, from={}, to={}",
                context.getTransactionId(), amount, 
                senderAccount.getAccountNumber(), 
                context.getRequest().getRecipientAccountNumber());
        
        return response;
    }
    
    @Override
    public TransferType getTransferType() {
        return TransferType.INTERNAL;
    }
}
