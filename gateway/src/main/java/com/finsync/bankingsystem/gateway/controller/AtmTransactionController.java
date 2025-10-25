package com.finsync.bankingsystem.gateway.controller;

import com.finsync.bankingsystem.gateway.dto.BalanceResponse;
import com.finsync.bankingsystem.gateway.dto.DepositDto.*;
import com.finsync.bankingsystem.gateway.dto.TransferDto.*;
import com.finsync.bankingsystem.gateway.dto.WithdrawDto.*;
import com.finsync.bankingsystem.gateway.service.AtmTransactionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for ATM transaction operations.
 * Handles withdrawals, deposits, transfers, and balance inquiries.
 */
@Slf4j
@RestController
@RequestMapping("/atm")
@RequiredArgsConstructor
public class AtmTransactionController {
    
    private final AtmTransactionService transactionService;
    
    /**
     * Cash withdrawal.
     * POST /atm/withdraw
     */
    @PostMapping("/withdraw")
    public ResponseEntity<?> withdraw(
            @RequestBody WithdrawRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        
        try {
            log.info("Withdraw endpoint called: sessionToken={}, atmId={}, amount={}", 
                request.getSessionToken(), request.getAtmId(), request.getAmount());
            
            WithdrawResponse response = transactionService.withdraw(request, idempotencyKey);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Withdrawal failed", e);
            return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("WITHDRAWAL_FAILED", e.getMessage()));
        }
    }
    
    /**
     * Cash deposit.
     * POST /atm/deposit
     */
    @PostMapping("/deposit")
    public ResponseEntity<?> deposit(
            @RequestBody DepositRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        
        try {
            log.info("Deposit endpoint called: sessionToken={}, atmId={}, amount={}", 
                request.getSessionToken(), request.getAtmId(), request.getAmount());
            
            DepositResponse response = transactionService.deposit(request, idempotencyKey);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Deposit failed", e);
            return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("DEPOSIT_FAILED", e.getMessage()));
        }
    }
    
    /**
     * Fund transfer.
     * POST /atm/transfer
     */
    @PostMapping("/transfer")
    public ResponseEntity<?> transfer(
            @RequestBody TransferRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        
        try {
            log.info("Transfer endpoint called: sessionToken={}, atmId={}, toAccount={}, amount={}", 
                request.getSessionToken(), request.getAtmId(), 
                request.getToAccountNumber(), request.getAmount());
            
            TransferResponse response = transactionService.transfer(request, idempotencyKey);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Transfer failed", e);
            return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("TRANSFER_FAILED", e.getMessage()));
        }
    }
    
    /**
     * Get balance.
     * GET /atm/balance
     */
    @GetMapping("/balance")
    public ResponseEntity<?> getBalance(
            @RequestParam String sessionToken,
            @RequestParam String atmId) {
        
        try {
            log.info("Balance inquiry endpoint called: sessionToken={}, atmId={}", 
                sessionToken, atmId);
            
            BalanceResponse response = transactionService.getBalance(sessionToken, atmId);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Balance inquiry failed", e);
            
            if (e.getMessage().contains("SESSION_EXPIRED")) {
                return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("SESSION_EXPIRED", e.getMessage()));
            }
            
            return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("BALANCE_INQUIRY_FAILED", e.getMessage()));
        }
    }
    
    /**
     * Error response DTO
     */
    private record ErrorResponse(String error, String message) {}
}