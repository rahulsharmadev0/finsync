package com.finsync.bankingsystem.gateway.dto;

import com.finsync.bankingsystem.gateway.domain.model.IfscCode;
import com.finsync.bankingsystem.gateway.domain.model.Transaction.TransactionStatus;
import com.finsync.bankingsystem.gateway.validation.ValidAtmId;
import com.finsync.bankingsystem.gateway.validation.ValidIfscCode;
import com.finsync.bankingsystem.gateway.validation.ValidTransactionAmount;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
        
        @NotBlank(message = "Session token is required")
        @Pattern(regexp = "^[A-Za-z0-9_-]{20,50}$", message = "Invalid session token format")
        private String sessionToken;
        
        @NotBlank(message = "ATM ID is required")
        @ValidAtmId
        private String atmId;
        
        @NotBlank(message = "Recipient account number is required")
        @Pattern(regexp = "^[0-9]{10,18}$", message = "Invalid account number format")
        private String recipientAccountNumber;
        
        @NotBlank(message = "Recipient bank IFSC is required")
        @ValidIfscCode
        private String recipientBankIfsc; // Will be converted to IfscCode in service layer
        
        @ValidTransactionAmount(min = 1.0, max = 500000.0, message = "Transfer amount must be between ₹1 and ₹5,00,000")
        private BigDecimal amount;
        
        @NotBlank(message = "Currency is required")
        @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be 3-letter ISO code")
        private String currency;
        
        @NotBlank(message = "Encrypted PIN is required")
        @Size(min = 64, max = 256, message = "Encrypted PIN must be between 64-256 characters")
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
