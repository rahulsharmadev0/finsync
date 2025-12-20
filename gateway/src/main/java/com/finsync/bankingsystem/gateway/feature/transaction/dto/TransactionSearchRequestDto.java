package com.finsync.bankingsystem.gateway.feature.transaction.dto;

import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Transaction search request DTO.
 * 
 * Contains filter criteria for searching transactions with multiple optional parameters.
 * 
 * Fields:
 * - accountId: Filter by sender OR receiver account ID.
 * - transactionType: Filter by specific transaction type (DEBIT, CREDIT, TRANSFER, etc.).
 * - transactionStatus: Filter by status (PENDING, APPROVED, DECLINED, etc.).
 * - channelType: Filter by channel (ATM, UPI, NEFT, RTGS, IMPS).
 * - minAmount: Minimum transaction amount (inclusive).
 * - maxAmount: Maximum transaction amount (inclusive).
 * - startDate: Start date for date range filter (inclusive).
 * - endDate: End date for date range filter (inclusive).
 * - currency: Filter by currency code.
 * - page: Page number for pagination (0-based).
 * - size: Number of results per page (default 20, max 100).
 * 
 * Business Rules:
 * - All fields are optional; null values are ignored in search.
 * - Date range filter applies to createdAt timestamp.
 * - Amount range is inclusive on both ends.
 * - Results are sorted by createdAt DESC by default.
 * - Page and size control pagination.
 * 
 * Example:
 * Search for all UPI transactions above 1000 INR in last 30 days:
 * {
 *   "channelType": "UPI",
 *   "minAmount": 1000,
 *   "currency": "INR",
 *   "startDate": "2024-10-01T00:00:00",
 *   "endDate": "2024-10-30T23:59:59",
 *   "page": 0,
 *   "size": 20
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionSearchRequestDto {
    
    private String accountId;
    private Transaction.TransactionType transactionType;
    private Transaction.TransactionStatus transactionStatus;
    private Transaction.ChannelType channelType;
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private String currency;
    
    @Builder.Default
    private Integer page = 0;
    
    @Builder.Default
    private Integer size = 20;
}
