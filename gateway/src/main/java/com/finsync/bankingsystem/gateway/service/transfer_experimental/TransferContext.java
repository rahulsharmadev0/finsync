package com.finsync.bankingsystem.gateway.service.transfer_experimental;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finsync.bankingsystem.gateway.domain.model.Account;
import com.finsync.bankingsystem.gateway.domain.model.AtmSession;
import com.finsync.bankingsystem.gateway.domain.model.Card;
import com.finsync.bankingsystem.gateway.domain.repository.AccountJdbcRepository;
import com.finsync.bankingsystem.gateway.domain.repository.IdempotencyJdbcRepository;
import com.finsync.bankingsystem.gateway.domain.repository.TransactionRepository;
import com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest;
import com.finsync.bankingsystem.gateway.service.CardNetworkClient;
import lombok.Builder;
import lombok.Value;

import java.util.Optional;

/**
 * Immutable context object containing all data needed for transfer execution.
 * 
 * This value object eliminates the need to pass multiple parameters to strategy methods.
 * All dependencies and data are bundled together for easy access.
 */
@Value
@Builder
public class TransferContext {
    // Request data
    TransferRequest request;
    AtmSession session;
    String idempotencyKey;
    String transactionId;  // Pre-generated transaction ID
    
    // Resolved entities (pre-fetched by orchestrator)
    Optional<Card> senderCard;
    Optional<Account> senderAccount;
    Optional<Account> receiverAccount;
    
    // Dependencies (injected from service)
    AccountJdbcRepository accountJdbcRepository;
    TransactionRepository transactionRepository;
    IdempotencyJdbcRepository idempotencyJdbcRepository;
    CardNetworkClient cardNetworkClient;
    ObjectMapper objectMapper;
    
    /**
     * Check if sender is in our bank.
     */
    public boolean hasSender() {
        return senderCard.isPresent() && senderAccount.isPresent();
    }
    
    /**
     * Check if receiver is in our bank.
     */
    public boolean hasReceiver() {
        return receiverAccount.isPresent();
    }
    
    /**
     * Determine if this is an internal (same-bank) transfer.
     */
    public boolean isInternal() {
        return hasSender() && hasReceiver();
    }
    
    /**
     * Get sender account ID (throws if not present).
     */
    public String getSenderAccountId() {
        return senderAccount
            .map(Account::getAccountId)
            .orElseThrow(() -> new IllegalStateException("Sender account not available"));
    }
    
    /**
     * Get receiver account ID (throws if not present).
     */
    public String getReceiverAccountId() {
        return receiverAccount
            .map(Account::getAccountId)
            .orElseThrow(() -> new IllegalStateException("Receiver account not available"));
    }
}
