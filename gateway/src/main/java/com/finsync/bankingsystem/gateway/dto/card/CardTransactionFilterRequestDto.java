package com.finsync.bankingsystem.gateway.dto.card;

import com.finsync.bankingsystem.gateway.domain.model.Transaction;
import com.finsync.bankingsystem.gateway.exception.BusinessException;
import com.finsync.bankingsystem.gateway.exception.TransactionException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Card transaction filter request DTO.
 * 
 * Contains filter criteria and pagination parameters for card transaction queries.
 * 
 * Fields:
 * - transactionType: Filter by specific transaction type (WITHDRAWAL, DEPOSIT, TRANSFER, etc.).
 * - transactionStatus: Filter by status (PENDING, APPROVED, DECLINED, etc.).
 * - channelType: Filter by channel (ATM, UPI, NEFT, RTGS, IMPS).
 * - minAmount: Minimum transaction amount (inclusive).
 * - maxAmount: Maximum transaction amount (inclusive).
 * - startDate: Start date for date range filter (inclusive).
 * - endDate: End date for date range filter (inclusive).
 * - page: Page number for pagination (0-based, default 0).
 * - size: Number of results per page (default 20, max 100).
 * 
 * Business Rules:
 * - All filter fields are optional; null values are ignored.
 * - Date range filter applies to transaction createdAt timestamp.
 * - Amount range is inclusive on both ends.
 * - Results are sorted by createdAt DESC (most recent first).
 * - Maximum page size is 100 to prevent excessive memory usage.
 * 
 * Example Usage:
 * GET /api/cards/{cardId}/transactions?
 *     transactionType=WITHDRAWAL&
 *     transactionStatus=APPROVED&
 *     startDate=2025-10-01T00:00:00&
 *     endDate=2025-10-31T23:59:59&
 *     page=0&
 *     size=20
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CardTransactionFilterRequestDto {
    
    // Filter criteria
    private Transaction.TransactionType transactionType;
    private Transaction.TransactionStatus transactionStatus;
    private Transaction.ChannelType channelType;
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    
    // Pagination
    @Builder.Default
    private Integer page = 0;
    
    @Builder.Default
    private Integer size = 20;
    
    /**
     * Validate pagination parameters.
     * 
     * @throws BusinessException if validation fails
     */
    public void validate() {
        if (page != null && page < 0) {
            throw new BusinessException(
                    TransactionException.INVALID_PAGE_NUMBER,
                    Map.of("page", page)
            );
        }
        
        if (size != null && (size < 1 || size > 100)) {
            throw new BusinessException(
                    TransactionException.INVALID_PAGE_SIZE,
                    Map.of("size", size, "min", 1, "max", 100)
            );
        }
        
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BusinessException(
                    TransactionException.INVALID_DATE_RANGE,
                    Map.of("startDate", startDate, "endDate", endDate)
            );
        }
        
        if (minAmount != null && maxAmount != null && minAmount.compareTo(maxAmount) > 0) {
            throw new BusinessException(
                    TransactionException.INVALID_AMOUNT_RANGE,
                    Map.of("minAmount", minAmount, "maxAmount", maxAmount)
            );
        }
    }
}
