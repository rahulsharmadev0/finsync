package com.finsync.bankingsystem.gateway.service.transfer_experimental;

import com.finsync.bankingsystem.cardnetwork.grpc.TransactionResponse;
import com.finsync.bankingsystem.gateway.domain.model.Transaction;
import com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponse;
import com.finsync.bankingsystem.gateway.service.CardNetworkClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Strategy for external (inter-bank) transfers.
 * 
 * Handles ALL inter-bank scenarios via Card Network (10-20% of transfers):
 * - We are sender (debit from us)
 * - We are receiver (credit to us)
 * - Neither party (facilitation only)
 * 
 * Flow:
 * 1. Call Card Network (blocking)
 * 2. Card Network coordinates debit/credit with banks
 * 3. Create transaction record (APPROVED or audit-only)
 * 4. Return response
 * 
 * Characteristics:
 * - Delegates complexity to Card Network
 * - Single strategy for all external scenarios
 * - Simpler than managing multiple interbank strategies
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalTransferStrategy implements TransferStrategy {
    
    private final TransferHelper helper;
    
    @Override
    public TransferResponse execute(TransferContext context) {
        log.info("Executing EXTERNAL transfer strategy via Card Network: txnId={}", 
                context.getTransactionId());
        
        try {
            // Call Card Network - it handles coordination between banks
            TransactionResponse networkResponse = context.getCardNetworkClient().processFundTransfer(
                    context.getTransactionId(), // Our pre-generated ID
                    context.getSession().getCardNumber(),
                    context.getRequest().getEncryptedPin(),
                    context.getRequest().getRecipientAccountNumber(),
                    context.getRequest().getRecipientIfsc().getCode(),
                    context.getRequest().getAmount().doubleValue(),
                    context.getRequest().getCurrency(),
                    context.getRequest().getAtmId(),
                    "ATM Transfer");
            
            if (!networkResponse.getSuccess()) {
                log.warn("Card Network declined transfer: {}", networkResponse.getResponseMessage());
                throw new RuntimeException("Transfer declined: " + networkResponse.getResponseMessage());
            }
            
            log.info("Card Network approved inter-bank transfer: networkRef={}", 
                    networkResponse.getTransactionId());
            
            // Create local transaction record (audit or actual depending on involvement)
            Transaction.TransactionBuilder txnBuilder = Transaction.builder()
                    .transactionId(context.getTransactionId())
                    .transactionType(Transaction.TransactionType.TRANSFER)
                    .amount(context.getRequest().getAmount())
                    .currency(context.getRequest().getCurrency() != null 
                        ? context.getRequest().getCurrency() 
                        : "INR")
                    .channelType(Transaction.ChannelType.ATM)
                    .channelId(context.getRequest().getAtmId())
                    .transactionStatus(Transaction.TransactionStatus.APPROVED)
                    .remarks("ATM Transfer via Card Network - Network Ref: " 
                        + networkResponse.getTransactionId())
                    .createdAt(LocalDateTime.now());
            
            // Add account IDs if we're involved
            if (context.hasReceiver()) {
                txnBuilder.receiverAccountId(context.getReceiverAccountId());
            }
            if (context.hasSender()) {
                txnBuilder.senderAccountId(context.getSenderAccountId());
            }
            
            context.getTransactionRepository().save(txnBuilder.build());
            
            // Build response
            TransferResponse response = TransferResponse.builder()
                    .transactionId(context.getTransactionId())
                    .status(Transaction.TransactionStatus.APPROVED)
                    .amount(context.getRequest().getAmount())
                    .recipientAccountNumber(context.getRequest().getRecipientAccountNumber())
                    .message("Transfer successful via Card Network")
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
            
            return response;
            
        } catch (CardNetworkClient.CardNetworkException e) {
            log.error("Card Network communication failed for transfer", e);
            throw new RuntimeException("Card Network unavailable. Please try again later.", e);
        }
    }
    
    @Override
    public TransferType getTransferType() {
        return TransferType.EXTERNAL;
    }
}
