package com.finsync.bankingsystem.gateway.feature.card;

import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import com.finsync.bankingsystem.gateway.feature.card.dto.CardResponseDto;
import com.finsync.bankingsystem.gateway.feature.card.dto.CardTransactionFilterRequestDto;
import com.finsync.bankingsystem.gateway.feature.card.dto.IssueCardRequestDto;
import com.finsync.bankingsystem.gateway.core.dto.MetaData;
import com.finsync.bankingsystem.gateway.core.dto.SuccessResponse;
import com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto;
import com.finsync.bankingsystem.gateway.feature.card.CardService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * REST Controller for card management operations.
 * Handles card issuance and retrieval endpoints.
 */
@Slf4j
@RestController
@RequestMapping("/api/cards")
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;

    /**
     * Issue a new debit or credit card for an account.
     * 
     * POST /api/cards
     * 
     * @param request Card issuance request
     * @return Newly issued card details
     */
    @PostMapping
    public ResponseEntity<SuccessResponse<CardResponseDto>> issueCard(
            @Valid @RequestBody IssueCardRequestDto request) {

        log.info("Received card issuance request for account: {}", request.getAccountId());

        CardResponseDto card = cardService.issueCard(request);

        SuccessResponse<CardResponseDto> response = SuccessResponse.of(card);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Get card details by card ID.
     * 
     * GET /api/cards/{cardId}
     * 
     * @param cardId Card ID
     * @return Card details with masked card number
     */
    @GetMapping("/{cardId}")
    public ResponseEntity<SuccessResponse<CardResponseDto>> getCardById(
            @PathVariable String cardId) {

        log.info("Received request to fetch card: {}", cardId);

        CardResponseDto card = cardService.getCardById(cardId);

        SuccessResponse<CardResponseDto> response = SuccessResponse.of(card);

        return ResponseEntity.ok(response);
    }

    /**
     * Get all cards for an account.
     * 
     * GET /api/cards/account/{accountId}
     * 
     * @param accountId Account ID
     * @return List of cards for the account
     */
    @GetMapping("/account/{accountId}")
    public ResponseEntity<SuccessResponse<List<CardResponseDto>>> getCardsByAccountId(
            @PathVariable String accountId) {

        log.info("Received request to fetch cards for account: {}", accountId);

        List<CardResponseDto> cards = cardService.getCardsByAccountId(accountId);

        SuccessResponse<List<CardResponseDto>> response = SuccessResponse.of(cards);

        return ResponseEntity.ok(response);
    }

    /**
     * Get all transactions for a card (simple version - backward compatible).
     * 
     * GET /api/cards/{cardId}/transactions
     * 
     * @param cardId Card ID
     * @return List of transactions for the card's account (last 50)
     * @deprecated Use {@link #getCardTransactionsWithFilters} for pagination and
     *             filtering
     */
    @GetMapping("/{cardId}/transactions")
    public ResponseEntity<SuccessResponse<List<TransactionResponseDto>>> getCardTransactions(
            @PathVariable String cardId) {

        log.info("Received request to fetch transactions for card: {}", cardId);

        List<TransactionResponseDto> transactions = cardService.getCardTransactions(cardId);

        SuccessResponse<List<TransactionResponseDto>> response = SuccessResponse.of(transactions);

        return ResponseEntity.ok(response);
    }

    /**
     * Get card transactions with filtering and pagination.
     * 
     * GET /api/cards/{cardId}/transactions/filter
     * 
     * Supports multiple query parameters:
     * - transactionType: Filter by type (WITHDRAWAL, DEPOSIT, TRANSFER, etc.)
     * - transactionStatus: Filter by status (APPROVED, DECLINED, PENDING, etc.)
     * - channelType: Filter by channel (ATM, UPI, NEFT, RTGS, IMPS)
     * - minAmount: Minimum transaction amount
     * - maxAmount: Maximum transaction amount
     * - startDate: Start date (format: yyyy-MM-dd'T'HH:mm:ss)
     * - endDate: End date (format: yyyy-MM-dd'T'HH:mm:ss)
     * - page: Page number (0-based, default 0)
     * - size: Page size (default 20, max 100)
     * 
     * Example:
     * GET /api/cards/CARD-001/transactions/filter?
     * transactionType=WITHDRAWAL&
     * transactionStatus=APPROVED&
     * startDate=2025-10-01T00:00:00&
     * endDate=2025-10-31T23:59:59&
     * page=0&
     * size=20
     * 
     * @param cardId            Card ID
     * @param transactionType   Transaction type filter (optional)
     * @param transactionStatus Transaction status filter (optional)
     * @param channelType       Channel type filter (optional)
     * @param minAmount         Minimum amount filter (optional)
     * @param maxAmount         Maximum amount filter (optional)
     * @param startDate         Start date filter (optional)
     * @param endDate           End date filter (optional)
     * @param page              Page number (optional, default 0)
     * @param size              Page size (optional, default 20)
     * @return Paginated and filtered list of transactions
     */
    @GetMapping("/{cardId}/transactions/filter")
    public ResponseEntity<SuccessResponse<List<TransactionResponseDto>>> getCardTransactionsWithFilters(
            @PathVariable String cardId,
            @RequestParam(required = false) Transaction.TransactionType transactionType,
            @RequestParam(required = false) Transaction.TransactionStatus transactionStatus,
            @RequestParam(required = false) Transaction.ChannelType channelType,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false, defaultValue = "0") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {

        log.info(
                "Received request to fetch filtered transactions for card: {} with filters - type: {}, status: {}, channel: {}, page: {}, size: {}",
                cardId, transactionType, transactionStatus, channelType, page, size);

        // Build filter request
        CardTransactionFilterRequestDto filterRequest = CardTransactionFilterRequestDto.builder()
                .transactionType(transactionType)
                .transactionStatus(transactionStatus)
                .channelType(channelType)
                .minAmount(minAmount)
                .maxAmount(maxAmount)
                .startDate(startDate)
                .endDate(endDate)
                .page(page)
                .size(size)
                .build();

        // Validate filters
        filterRequest.validate();

        // Fetch filtered transactions - now returns strongly-typed PaginatedResponse
        com.finsync.bankingsystem.gateway.core.dto.PaginatedResponse<TransactionResponseDto> paginatedResult = cardService
                .getCardTransactionsWithFilters(cardId, filterRequest);

        // Build metadata
        MetaData metadata = MetaData.builder()
                .totalRecords(paginatedResult.getTotalRecords())
                .page(paginatedResult.getPage())
                .pageSize(paginatedResult.getPageSize())
                .totalPages(paginatedResult.getTotalPages())
                .build();

        SuccessResponse<List<TransactionResponseDto>> response = SuccessResponse.of(paginatedResult.getData(), metadata);

        log.info("Returning {} transactions out of {} total for card: {}",
                paginatedResult.getData().size(), paginatedResult.getTotalRecords(), cardId);

        return ResponseEntity.ok(response);
    }
}
