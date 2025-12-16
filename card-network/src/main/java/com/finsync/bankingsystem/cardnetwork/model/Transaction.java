package com.finsync.bankingsystem.cardnetwork.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;
import org.springframework.data.annotation.Transient;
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
public class Transaction implements Persistable<String> {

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

    @Transient
    @Builder.Default
    private boolean isNew = true;

    @Override
    public String getId() {
        return transactionId;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    // Callback to mark as not new after persistence if needed,
    // or manually manage it in service layer.
    // For Spring Data JDBC, we usually need to set isNew=true when creating a new
    // instance with a preset ID.
    // When loading from DB, Spring sets properties.
    // We need to ensure loaded entities have isNew=false.
    // The safest way with Lombok @Builder and @NoArgsConstructor is:

    public void markNotNew() {
        this.isNew = false;
    }
}
