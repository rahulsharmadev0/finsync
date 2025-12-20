package com.finsync.bankingsystem.gateway.feature.transaction.dto;

import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Transaction status response DTO.
 * 
 * Contains minimal transaction status information for quick status checks.
 * 
 * Fields:
 * - transactionId: Unique transaction identifier.
 * - transactionStatus: Current status (PENDING, APPROVED, DECLINED, FAILED, REVERSED, FLAGGED).
 * - transactionType: Type of transaction (DEBIT, CREDIT, TRANSFER, etc.).
 * - channelType: Transaction channel (ATM, UPI, NEFT, RTGS, IMPS).
 * - createdAt: When the transaction was initiated.
 * - updatedAt: Last status update timestamp.
 * - remarks: Status-related notes or failure reasons.
 * 
 * Use Case:
 * - Quick status polling without fetching full transaction details.
 * - Monitoring pending transactions.
 * - Checking if a transaction was approved/declined.
 * 
 * Example Response:
 * {
 *   "transactionId": "txn-123",
 *   "transactionStatus": "APPROVED",
 *   "transactionType": "TRANSFER",
 *   "channelType": "UPI",
 *   "createdAt": "2024-10-30T10:30:00",
 *   "updatedAt": "2024-10-30T10:30:05",
 *   "remarks": "Transaction completed successfully"
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionStatusResponseDto {
    
    private String transactionId;
    private Transaction.TransactionStatus transactionStatus;
    private Transaction.TransactionType transactionType;
    private Transaction.ChannelType channelType;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String remarks;
    
    /**
     * Convert Transaction entity to TransactionStatusResponse DTO.
     */
    public static TransactionStatusResponseDto fromEntity(Transaction transaction) {
        return TransactionStatusResponseDto.builder()
                .transactionId(transaction.getTransactionId())
                .transactionStatus(transaction.getTransactionStatus())
                .transactionType(transaction.getTransactionType())
                .channelType(transaction.getChannelType())
                .createdAt(transaction.getCreatedAt())
                .updatedAt(transaction.getUpdatedAt())
                .remarks(transaction.getRemarks())
                .build();
    }
}
