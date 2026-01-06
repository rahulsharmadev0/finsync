package com.finsync.bankingsystem.gateway.feature.transaction.dto;

import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Transaction response DTO for API responses.
 * 
 * Contains transaction details including sender, receiver, amount, status, and audit information.
 * 
 * Fields:
 * - transactionId: Unique transaction identifier (UUID).
 * - senderAccountId: Source account ID (null for deposits).
 * - receiverAccountId: Destination account ID (null for withdrawals).
 * - transactionType: DEBIT, CREDIT, TRANSFER, WITHDRAWAL, DEPOSIT, PAYMENT, or REFUND.
 * - amount: Transaction amount in decimal format.
 * - currency: Currency code (INR, USD, etc.).
 * - channelType: Transaction channel (ATM, UPI, NEFT, RTGS, IMPS).
 * - channelId: Channel-specific identifier (ATM ID, UPI reference, etc.).
 * - transactionStatus: Current status (PENDING, APPROVED, DECLINED, FAILED, REVERSED, FLAGGED).
 * - geoLocation: Geographic coordinates where transaction occurred.
 * - ipAddress: Client IP address for online transactions.
 * - deviceId: Device identifier for tracking.
 * - senderBalanceBefore, senderBalanceAfter: Sender's balance snapshots.
 * - receiverBalanceBefore, receiverBalanceAfter: Receiver's balance snapshots.
 * - remarks: Transaction notes or description.
 * - createdAt: Transaction creation timestamp.
 * - updatedAt: Last modification timestamp.
 * 
 * Security:
 * - Balance snapshots are included for transparency and audit purposes.
 * - Sensitive device/location data is preserved for fraud detection.
 * 
 * Uses builder pattern for flexible object creation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionResponseDto {
    
    private String transactionId;
    private String senderAccountId;
    private String receiverAccountId;
    private Transaction.TransactionType transactionType;
    private BigDecimal amount;
    private String currency;
    private Transaction.ChannelType channelType;
    private String channelId;
    private Transaction.TransactionStatus transactionStatus;
    private String geoLocation;
    private String ipAddress;
    private String deviceId;
    private BigDecimal senderBalanceBefore;
    private BigDecimal senderBalanceAfter;
    private BigDecimal receiverBalanceBefore;
    private BigDecimal receiverBalanceAfter;
    private String remarks;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    /**
     * Convert Transaction entity to TransactionResponse DTO.
     */
    public static TransactionResponseDto fromEntity(Transaction transaction) {
        return TransactionResponseDto.builder()
                .transactionId(transaction.getTransactionId())
                .senderAccountId(transaction.getSenderAccountId())
                .receiverAccountId(transaction.getReceiverAccountId())
                .transactionType(transaction.getTransactionType())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .channelType(transaction.getChannelType())
                .channelId(transaction.getChannelId())
                .transactionStatus(transaction.getTransactionStatus())
                .geoLocation(transaction.getGeoLocation())
                .ipAddress(transaction.getIpAddress())
                .deviceId(transaction.getDeviceId())
                .senderBalanceBefore(transaction.getSenderBalanceBefore())
                .senderBalanceAfter(transaction.getSenderBalanceAfter())
                .receiverBalanceBefore(transaction.getReceiverBalanceBefore())
                .receiverBalanceAfter(transaction.getReceiverBalanceAfter())
                .remarks(transaction.getRemarks())
                .createdAt(transaction.getCreatedAt())
                .updatedAt(transaction.getUpdatedAt())
                .build();
    }
}
