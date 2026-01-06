package com.finsync.bankingsystem.gateway.feature.account;

import com.finsync.bankingsystem.gateway.domain.entity.Account;
import com.finsync.bankingsystem.gateway.feature.account.dto.AccountResponseDto;
import com.finsync.bankingsystem.gateway.feature.account.dto.CloseAccountRequestDto;
import com.finsync.bankingsystem.gateway.feature.account.dto.CreateAccountRequestDto;
import com.finsync.bankingsystem.gateway.feature.account.dto.UpdateAccountRequestDto;
import com.finsync.bankingsystem.gateway.core.dto.MetaData;
import com.finsync.bankingsystem.gateway.core.dto.SuccessResponse;
import com.finsync.bankingsystem.gateway.feature.account.AccountService;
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
    public ResponseEntity<SuccessResponse<AccountResponseDto>> createAccount(
            @Valid @RequestBody CreateAccountRequestDto request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Creating account - RequestID: {}, CustomerID: {}", actualRequestId, request.getCustomerId());
        
        Account account = accountService.createAccount(request);
        AccountResponseDto response = AccountResponseDto.fromEntity(account);
        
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
    public ResponseEntity<SuccessResponse<AccountResponseDto>> getAccount(
            @PathVariable String accountId,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Getting account - RequestID: {}, AccountID: {}", actualRequestId, accountId);
        
        Account account = accountService.getAccount(accountId);
        AccountResponseDto response = AccountResponseDto.fromEntity(account);
        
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
    public ResponseEntity<SuccessResponse<AccountResponseDto>> updateAccount(
            @PathVariable String accountId,
            @Valid @RequestBody UpdateAccountRequestDto request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Updating account - RequestID: {}, AccountID: {}", actualRequestId, accountId);
        
        Account account = accountService.updateAccount(accountId, request);
        AccountResponseDto response = AccountResponseDto.fromEntity(account);
        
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
    public ResponseEntity<SuccessResponse<AccountResponseDto>> closeAccount(
            @PathVariable String accountId,
            @Valid @RequestBody CloseAccountRequestDto request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Closing account - RequestID: {}, AccountID: {}", actualRequestId, accountId);
        
        Account account = accountService.closeAccount(accountId, request);
        AccountResponseDto response = AccountResponseDto.fromEntity(account);
        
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
    public ResponseEntity<SuccessResponse<List<AccountResponseDto>>> getCustomerAccounts(
            @PathVariable String customerId,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Getting customer accounts - RequestID: {}, CustomerID: {}", actualRequestId, customerId);
        
        List<Account> accounts = accountService.getCustomerAccounts(customerId);
        List<AccountResponseDto> responses = accounts.stream()
                .map(AccountResponseDto::fromEntity)
                .collect(Collectors.toList());
        
        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .totalRecords((long) responses.size())
                .build();
        
        return ResponseEntity.ok(SuccessResponse.of(responses, metadata));
    }
}
