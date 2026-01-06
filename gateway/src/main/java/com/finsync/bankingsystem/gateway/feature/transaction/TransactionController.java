package com.finsync.bankingsystem.gateway.feature.transaction;

import com.finsync.bankingsystem.gateway.core.dto.SuccessResponse;
import com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto;
import com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionSearchRequestDto;
import com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionStatusResponseDto;
import com.finsync.bankingsystem.gateway.feature.transaction.TransactionService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for transaction operations.
 * Handles transaction retrieval, search, and status check endpoints.
 */
@Slf4j
@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class TransactionController {
    
    private final TransactionService transactionService;
    
    /**
     * Get transaction history for an account.
     * Returns the last 50 transactions by default.
     * 
     * GET /api/transactions?accountId={accountId}
     * 
     * @param accountId Account ID (required query parameter)
     * @return List of transactions for the account
     */
    @GetMapping
    public ResponseEntity<SuccessResponse<List<TransactionResponseDto>>> getTransactionHistory(
            @RequestParam String accountId) {
        
        log.info("Received request to fetch transaction history for account: {}", accountId);
        
        List<TransactionResponseDto> transactions = transactionService.getTransactionHistory(accountId);
        
        SuccessResponse<List<TransactionResponseDto>> response = SuccessResponse.of(transactions);
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * Get transaction details by transaction ID.
     * 
     * GET /api/transactions/{id}
     * 
     * @param id Transaction ID
     * @return Transaction details
     */
    @GetMapping("/{id}")
    public ResponseEntity<SuccessResponse<TransactionResponseDto>> getTransactionById(
            @PathVariable String id) {
        
        log.info("Received request to fetch transaction: {}", id);
        
        TransactionResponseDto transaction = transactionService.getTransactionById(id);
        
        SuccessResponse<TransactionResponseDto> response = SuccessResponse.of(transaction);
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * Search transactions with multiple filters and pagination.
     * 
     * POST /api/transactions/search
     * 
     * @param searchRequest Search criteria (accountId, type, status, channel, date range, amount range, pagination)
     * @return Paginated list of transactions matching the criteria
     */
    @PostMapping("/search")
    public ResponseEntity<SuccessResponse<List<TransactionResponseDto>>> searchTransactions(
            @RequestBody TransactionSearchRequestDto searchRequest) {
        
        log.info("Received transaction search request with criteria: {}", searchRequest);
        
        // Service now returns PaginatedResponse
        com.finsync.bankingsystem.gateway.core.dto.PaginatedResponse<TransactionResponseDto> paginatedResult = 
                transactionService.searchTransactions(searchRequest);
        
        // Build metadata
        com.finsync.bankingsystem.gateway.core.dto.MetaData metadata = 
                com.finsync.bankingsystem.gateway.core.dto.MetaData.builder()
                        .totalRecords(paginatedResult.getTotalRecords())
                        .page(paginatedResult.getPage())
                        .pageSize(paginatedResult.getPageSize())
                        .totalPages(paginatedResult.getTotalPages())
                        .build();
        
        SuccessResponse<List<TransactionResponseDto>> response = SuccessResponse.of(paginatedResult.getData(), metadata);
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * Check transaction status.
     * Returns minimal transaction information for quick status checks.
     * 
     * GET /api/transactions/{id}/status
     * 
     * @param id Transaction ID
     * @return Transaction status details
     */
    @GetMapping("/{id}/status")
    public ResponseEntity<SuccessResponse<TransactionStatusResponseDto>> getTransactionStatus(
            @PathVariable String id) {
        
        log.info("Received request to check transaction status: {}", id);
        
        TransactionStatusResponseDto status = transactionService.getTransactionStatus(id);
        
        SuccessResponse<TransactionStatusResponseDto> response = SuccessResponse.of(status);
        
        return ResponseEntity.ok(response);
    }
}
