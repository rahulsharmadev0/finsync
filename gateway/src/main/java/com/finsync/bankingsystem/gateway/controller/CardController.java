package com.finsync.bankingsystem.gateway.controller;

import com.finsync.bankingsystem.gateway.dto.card.CardResponse;
import com.finsync.bankingsystem.gateway.dto.card.IssueCardRequest;
import com.finsync.bankingsystem.gateway.dto.common.SuccessResponse;
import com.finsync.bankingsystem.gateway.service.CardService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
    public ResponseEntity<SuccessResponse<CardResponse>> issueCard(
            @RequestBody IssueCardRequest request) {
        
        log.info("Received card issuance request for account: {}", request.getAccountId());
        
        CardResponse card = cardService.issueCard(request);
        
        SuccessResponse<CardResponse> response = SuccessResponse.of(card);
        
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
    public ResponseEntity<SuccessResponse<CardResponse>> getCardById(
            @PathVariable String cardId) {
        
        log.info("Received request to fetch card: {}", cardId);
        
        CardResponse card = cardService.getCardById(cardId);
        
        SuccessResponse<CardResponse> response = SuccessResponse.of(card);
        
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
    public ResponseEntity<SuccessResponse<List<CardResponse>>> getCardsByAccountId(
            @PathVariable String accountId) {
        
        log.info("Received request to fetch cards for account: {}", accountId);
        
        List<CardResponse> cards = cardService.getCardsByAccountId(accountId);
        
        SuccessResponse<List<CardResponse>> response = SuccessResponse.of(cards);
        
        return ResponseEntity.ok(response);
    }
}
