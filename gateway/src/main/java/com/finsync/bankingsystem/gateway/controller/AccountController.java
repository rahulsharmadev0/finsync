package com.finsync.bankingsystem.gateway.controller;

import com.finsync.bankingsystem.gateway.domain.model.Account;
import com.finsync.bankingsystem.gateway.dto.account.AccountResponse;
import com.finsync.bankingsystem.gateway.dto.account.CloseAccountRequest;
import com.finsync.bankingsystem.gateway.dto.account.CreateAccountRequest;
import com.finsync.bankingsystem.gateway.dto.account.UpdateAccountRequest;
import com.finsync.bankingsystem.gateway.dto.common.MetaData;
import com.finsync.bankingsystem.gateway.dto.common.SuccessResponse;
import com.finsync.bankingsystem.gateway.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * REST Controller for account management operations.
 * Provides CRUD operations for customer accounts.
 */
@Slf4j
@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {
    
    private final AccountService accountService;
    
    /**
     * Create a new account.
     * 
     * POST /api/accounts
     * 
     * @param request Account creation request
     * @return Created account details
     */
    @PostMapping
    public ResponseEntity<SuccessResponse<AccountResponse>> createAccount(
            @Valid @RequestBody CreateAccountRequest request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Creating account - RequestID: {}, CustomerID: {}", actualRequestId, request.getCustomerId());
        
        Account account = accountService.createAccount(request);
        AccountResponse response = AccountResponse.fromEntity(account);
        
        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .build();
        
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(SuccessResponse.of(response, metadata));
    }
    
    /**
     * Get account details by ID.
     * 
     * GET /api/accounts/{id}
     * 
     * @param accountId Account ID
     * @return Account details
     */
    @GetMapping("/{accountId}")
    public ResponseEntity<SuccessResponse<AccountResponse>> getAccount(
            @PathVariable String accountId,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Getting account - RequestID: {}, AccountID: {}", actualRequestId, accountId);
        
        Account account = accountService.getAccount(accountId);
        AccountResponse response = AccountResponse.fromEntity(account);
        
        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .build();
        
        return ResponseEntity.ok(SuccessResponse.of(response, metadata));
    }
    
    /**
     * Update account details.
     * 
     * PUT /api/accounts/{id}
     * 
     * @param accountId Account ID
     * @param request Update request
     * @return Updated account details
     */
    @PutMapping("/{accountId}")
    public ResponseEntity<SuccessResponse<AccountResponse>> updateAccount(
            @PathVariable String accountId,
            @Valid @RequestBody UpdateAccountRequest request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Updating account - RequestID: {}, AccountID: {}", actualRequestId, accountId);
        
        Account account = accountService.updateAccount(accountId, request);
        AccountResponse response = AccountResponse.fromEntity(account);
        
        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .build();
        
        return ResponseEntity.ok(SuccessResponse.of(response, metadata));
    }
    
    /**
     * Close an account.
     * 
     * POST /api/accounts/{id}/close
     * 
     * @param accountId Account ID
     * @param request Closure request
     * @return Closed account details
     */
    @PostMapping("/{accountId}/close")
    public ResponseEntity<SuccessResponse<AccountResponse>> closeAccount(
            @PathVariable String accountId,
            @Valid @RequestBody CloseAccountRequest request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Closing account - RequestID: {}, AccountID: {}", actualRequestId, accountId);
        
        Account account = accountService.closeAccount(accountId, request);
        AccountResponse response = AccountResponse.fromEntity(account);
        
        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .build();
        
        return ResponseEntity.ok(SuccessResponse.of(response, metadata));
    }
    
    /**
     * Get all accounts for a customer.
     * 
     * GET /api/customers/{customerId}/accounts
     * 
     * @param customerId Customer ID
     * @return List of customer accounts
     */
    @GetMapping("/customer/{customerId}")
    public ResponseEntity<SuccessResponse<List<AccountResponse>>> getCustomerAccounts(
            @PathVariable String customerId,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Getting customer accounts - RequestID: {}, CustomerID: {}", actualRequestId, customerId);
        
        List<Account> accounts = accountService.getCustomerAccounts(customerId);
        List<AccountResponse> responses = accounts.stream()
                .map(AccountResponse::fromEntity)
                .collect(Collectors.toList());
        
        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .totalRecords((long) responses.size())
                .build();
        
        return ResponseEntity.ok(SuccessResponse.of(responses, metadata));
    }
}
