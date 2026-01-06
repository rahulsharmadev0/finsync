package com.finsync.bankingsystem.gateway.feature.customer;

import com.finsync.bankingsystem.gateway.domain.entity.Account;
import com.finsync.bankingsystem.gateway.domain.entity.Customer;
import com.finsync.bankingsystem.gateway.feature.account.dto.AccountResponseDto;
import com.finsync.bankingsystem.gateway.core.dto.MetaData;
import com.finsync.bankingsystem.gateway.core.dto.SuccessResponse;
import com.finsync.bankingsystem.gateway.feature.customer.dto.CreateCustomerRequestDto;
import com.finsync.bankingsystem.gateway.feature.customer.dto.CustomerResponseDto;
import com.finsync.bankingsystem.gateway.feature.customer.dto.UpdateCustomerRequestDto;
import com.finsync.bankingsystem.gateway.feature.account.AccountService;
import com.finsync.bankingsystem.gateway.feature.customer.CustomerService;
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
 * REST Controller for customer management operations.
 * Provides CRUD operations for customer profiles and related data.
 */
@Slf4j
@RestController
@RequestMapping("/api/customers")
@RequiredArgsConstructor
public class CustomerController {
    
    private final CustomerService customerService;
    private final AccountService accountService;
    
    /**
     * Create a new customer.
     * 
     * POST /api/customers
     * 
     * @param request Customer creation request
     * @return Created customer details
     */
    @PostMapping
    public ResponseEntity<SuccessResponse<CustomerResponseDto>> createCustomer(
            @Valid @RequestBody CreateCustomerRequestDto request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Creating customer - RequestID: {}, Email: {}", actualRequestId, request.getEmail());
        
        Customer customer = customerService.createCustomer(request);
        CustomerResponseDto response = CustomerResponseDto.fromEntity(customer);
        
        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .build();
        
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(SuccessResponse.of(response, metadata));
    }
    
    /**
     * Get customer details by ID.
     * 
     * GET /api/customers/{id}
     * 
     * @param customerId Customer ID
     * @return Customer details
     */
    @GetMapping("/{customerId}")
    public ResponseEntity<SuccessResponse<CustomerResponseDto>> getCustomer(
            @PathVariable String customerId,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Getting customer - RequestID: {}, CustomerID: {}", actualRequestId, customerId);
        
        Customer customer = customerService.getCustomer(customerId);
        CustomerResponseDto response = CustomerResponseDto.fromEntity(customer);
        
        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .build();
        
        return ResponseEntity.ok(SuccessResponse.of(response, metadata));
    }
    
    /**
     * Update customer details.
     * 
     * PUT /api/customers/{id}
     * 
     * @param customerId Customer ID
     * @param request Update request
     * @return Updated customer details
     */
    @PutMapping("/{customerId}")
    public ResponseEntity<SuccessResponse<CustomerResponseDto>> updateCustomer(
            @PathVariable String customerId,
            @Valid @RequestBody UpdateCustomerRequestDto request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Updating customer - RequestID: {}, CustomerID: {}", actualRequestId, customerId);
        
        Customer customer = customerService.updateCustomer(customerId, request);
        CustomerResponseDto response = CustomerResponseDto.fromEntity(customer);
        
        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .build();
        
        return ResponseEntity.ok(SuccessResponse.of(response, metadata));
    }
    
    /**
     * Search customers by email, phone, or customer number.
     * 
     * GET /api/customers/search?email=...&phone=...&customerNumber=...
     * 
     * @param email Email address (optional)
     * @param phone Phone number (optional)
     * @param customerNumber Customer number (optional)
     * @return List of matching customers
     */
    @GetMapping("/search")
    public ResponseEntity<SuccessResponse<List<CustomerResponseDto>>> searchCustomers(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String customerNumber,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
        
        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Searching customers - RequestID: {}", actualRequestId);
        
        List<Customer> customers = customerService.searchCustomers(email, phone, customerNumber);
        List<CustomerResponseDto> responses = customers.stream()
                .map(CustomerResponseDto::fromEntity)
                .collect(Collectors.toList());
        
        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .totalRecords((long) responses.size())
                .build();
        
        return ResponseEntity.ok(SuccessResponse.of(responses, metadata));
    }
    
    /**
     * Get all accounts for a customer.
     * 
     * GET /api/customers/{id}/accounts
     * 
     * @param customerId Customer ID
     * @return List of customer accounts
     */
    @GetMapping("/{customerId}/accounts")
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
