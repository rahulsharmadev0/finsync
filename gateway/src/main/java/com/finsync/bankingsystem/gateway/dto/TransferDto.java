package com.finsync.bankingsystem.gateway.dto;

import com.finsync.bankingsystem.gateway.domain.model.IfscCode;
import com.finsync.bankingsystem.gateway.domain.model.Transaction.TransactionStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;


public class TransferDto {

    /**
     * Request DTO for fund transfer.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TransferRequest {
        private String sessionToken;
        private String atmId;
        private String recipientAccountNumber;
        private String recipientBankIfsc; // Will be converted to IfscCode in service layer
        private BigDecimal amount;
        private String currency;
        private String encryptedPin;
        
        /**
         * Gets the IFSC code as a validated IfscCode object.
         */
        public IfscCode getRecipientIfsc() {
            return recipientBankIfsc != null ? IfscCode.of(recipientBankIfsc) : null;
        }
    }

    /**
     * Response DTO for fund transfer.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TransferResponse {
        private String transactionId;
        private TransactionStatus status;
        private BigDecimal amount;
        private String recipientAccountNumber;
        private BigDecimal balanceAfter;
        private String message;
    }
}
