package com.finsync.bankingsystem.cardnetwork.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

/**
 * Transaction entity for tracking all card transactions
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("transactions")
public class Transaction {
    
    @Id
    private String transactionId; // UUID primary key
    
    private String requestId;
    private String externalTransactionId; // External/reference transaction ID
    private String cardNumber;
    private TransactionType transactionType;
    private Double amount;
    private String currency;
    private String atmId;
    private String issuerBankId;
    private String recipientBankId;
    private String recipientAccountNumber;
    private TransactionStatus status;
    private String responseCode;
    private String responseMessage;
    private String remarks;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
