package com.finsync.bankingsystem.gateway.feature.account;

import com.finsync.bankingsystem.gateway.domain.entity.Account;
import com.finsync.bankingsystem.gateway.domain.entity.Customer;
import com.finsync.bankingsystem.gateway.domain.entity.IdentityVerification;
import com.finsync.bankingsystem.gateway.domain.repository.AccountRepository;
import com.finsync.bankingsystem.gateway.domain.repository.CustomerRepository;
import com.finsync.bankingsystem.gateway.domain.repository.IdentityVerificationRepository;
import com.finsync.bankingsystem.gateway.feature.account.dto.CloseAccountRequestDto;
import com.finsync.bankingsystem.gateway.feature.account.dto.CreateAccountRequestDto;
import com.finsync.bankingsystem.gateway.feature.account.dto.UpdateAccountRequestDto;
import com.finsync.bankingsystem.gateway.feature.account.AccountException;
import com.finsync.bankingsystem.gateway.feature.customer.CustomerException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.finsync.bankingsystem.gateway.core.util.Loggable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Service layer for account management operations.
 */
@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final IdentityVerificationRepository identityVerificationRepository;

    // Minimum balance requirements
    private static final BigDecimal SAVINGS_MIN_BALANCE = new BigDecimal("1000.00");
    private static final BigDecimal CURRENT_MIN_BALANCE = new BigDecimal("5000.00");
    private static final BigDecimal FD_MIN_BALANCE = new BigDecimal("10000.00");

    /**
     * Create a new account.
     */
    @Transactional
    @Loggable
    public Account createAccount(@Valid CreateAccountRequestDto request) {

        // 1. Verify customer exists and is eligible
        Customer customer = customerRepository.findById(request.getCustomerId())
                .orElseThrow(() -> CustomerException.CUSTOMER_NOT_FOUND.toException());

        validateCustomerEligibility(customer);

        // 3. Validate initial deposit meets minimum balance
        var accountType = Account.AccountType.valueOf(request.getAccountType());

        validateInitialDeposit(accountType, request.getInitialDeposit());

        // 4. Generate account number
        String accountNumber = generateAccountNumber();

        // 5. Create account entity
        Account account = Account.builder()
                .accountId(UUID.randomUUID().toString())
                .accountNumber(accountNumber)
                .customerId(request.getCustomerId())
                .ifscCode(request.getIfscCode() != null ? request.getIfscCode() : "FINS0000001")
                .accountType(accountType)
                .accountStatus(Account.AccountStatus.ACTIVE)
                .balance(request.getInitialDeposit())
                .holdAmount(BigDecimal.ZERO)
                .currency(request.getCurrency() != null ? request.getCurrency() : "INR")
                .openedAt(LocalDateTime.now())
                .build();

        // 6. Save to database
        Account savedAccount = accountRepository.save(account);

        return savedAccount;
    }

    /**
     * Get account details by ID.
     */
    @Transactional(readOnly = true)
    @Loggable
    public Account getAccount(String accountId) {

        return accountRepository.findById(accountId)
                .orElseThrow(() -> AccountException.ACCOUNT_NOT_FOUND.toException("Account not found: " + accountId));
    }

    /**
     * Update account details.
     */
    @Transactional
    @Loggable
    public Account updateAccount(String accountId, @Valid UpdateAccountRequestDto request) {

        // 1. Fetch existing account
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> AccountException.ACCOUNT_NOT_FOUND.toException("Account not found: " + accountId));

        account.markPersisted();

        // 2. Validate account is not closed
        if (account.getAccountStatus() == Account.AccountStatus.CLOSED) {
            throw AccountException.ACCOUNT_ALREADY_CLOSED.toException();
        }

        // 3. Update fields
        boolean updated = false;

        if (request.getIfscCode() != null) {
            account.setIfscCode(request.getIfscCode());
            updated = true;
        }

        if (request.getAccountStatus() != null) {
            Account.AccountStatus newStatus = Account.AccountStatus.valueOf(request.getAccountStatus());

            // Prevent direct closure via update endpoint
            if (newStatus == Account.AccountStatus.CLOSED) {
                throw AccountException.ACCOUNT_UPDATE_FORBIDDEN.toException(
                        "Use the close account endpoint to close an account");
            }

            // Validate status change reason for FROZEN/INACTIVE
            if ((newStatus == Account.AccountStatus.FROZEN || newStatus == Account.AccountStatus.INACTIVE)
                    && request.getStatusChangeReason() == null) {
                throw AccountException.INVALID_ACCOUNT_DATA.toException(
                        "Status change reason is required");
            }

            account.setAccountStatus(newStatus);
            updated = true;
        }

        if (!updated) {
            log.warn("No fields to update for account: {}", accountId);
            return account;
        }

        // 3.5. Save updated account
        Account updatedAccount = accountRepository.save(account);

        return updatedAccount;
    }

    /**
     * Close an account (soft delete).
     */
    @Transactional
    @Loggable
    public Account closeAccount(String accountId, @Valid CloseAccountRequestDto request) {

        // 1. Fetch account
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> AccountException.ACCOUNT_NOT_FOUND.toException("Account not found: " + accountId));
        account.markPersisted();

        // 2. Validate account can be closed
        validateAccountClosure(account, request);

        // 3. Check if balance needs to be transferred
        if (account.getBalance().compareTo(BigDecimal.ZERO) > 0) {
            if (request.getTransferToAccountId() == null) {
                throw AccountException.ACCOUNT_HAS_BALANCE.toException(
                        "Transfer remaining balance before closing account");
            }

            // Verify target account exists and is active
            Account targetAccount = accountRepository.findById(request.getTransferToAccountId())
                    .orElseThrow(() -> AccountException.ACCOUNT_NOT_FOUND.toException("Target account not found"));

            if (targetAccount.getAccountStatus() != Account.AccountStatus.ACTIVE) {
                throw AccountException.ACCOUNT_NOT_ACTIVE.toException(
                        "Target account is not active");
            }

            // TODO: Create transfer transaction
            log.info("Would transfer balance {} from {} to {}",
                    account.getBalance(), accountId, request.getTransferToAccountId());
        }

        // 4. Close the account
        account.setAccountStatus(Account.AccountStatus.CLOSED);
        account.setClosedAt(LocalDateTime.now());

        Account closedAccount = accountRepository.save(account);

        return closedAccount;
    }

    /**
     * Get all accounts for a customer.
     */
    @Transactional(readOnly = true)
    @Loggable
    public List<Account> getCustomerAccounts(String customerId) {

        // Verify customer exists
        if (!customerRepository.existsById(customerId)) {
            throw CustomerException.CUSTOMER_NOT_FOUND.toException("Customer not found: " + customerId);
        }

        return accountRepository.findByCustomerId(customerId);
    }

    // ===== Validation Methods =====

    private void validateCustomerEligibility(Customer customer) {
        // Check KYC status via identity_verification table
        boolean hasValidKYC = identityVerificationRepository.hasValidVerification(
                IdentityVerification.EntityType.CUSTOMER,
                customer.getCustomerId(),
                IdentityVerification.VerificationType.KYC);

        if (!hasValidKYC) {
            throw CustomerException.KYC_NOT_APPROVED.toException(
                    "Customer KYC must be verified to open an account");
        }

        // Check customer status
        if (customer.getCustomerStatus() != Customer.CustomerStatus.ACTIVE) {
            throw CustomerException.CUSTOMER_INACTIVE.toException(
                    "Customer account must be active");
        }
    }

    private void validateInitialDeposit(Account.AccountType accountType, BigDecimal initialDeposit) {
        BigDecimal minBalance = switch (accountType) {
            case SAVINGS -> SAVINGS_MIN_BALANCE;
            case CURRENT -> CURRENT_MIN_BALANCE;
            case FIXED_DEPOSIT -> FD_MIN_BALANCE;
        };

        if (initialDeposit.compareTo(minBalance) < 0) {
            throw AccountException.MINIMUM_BALANCE_REQUIRED.toException(
                    String.format("Minimum balance required: %s for %s account (provided: %s)",
                            minBalance, accountType.name(), initialDeposit));
        }
    }

    private void validateAccountClosure(Account account, CloseAccountRequestDto request) {
        // Check if already closed
        if (account.getAccountStatus() == Account.AccountStatus.CLOSED) {
            throw AccountException.ACCOUNT_ALREADY_CLOSED.toException();
        }

        // Check for customer acknowledgement
        if (request.getCustomerAcknowledgement() == null || !request.getCustomerAcknowledgement()) {
            throw AccountException.ACCOUNT_CLOSURE_FORBIDDEN.toException(
                    "Customer acknowledgement required for account closure");
        }

        // Check reason is provided
        if (request.getReason() == null || request.getReason().isBlank()) {
            throw AccountException.INVALID_ACCOUNT_DATA.toException(
                    "Reason for closure is required");
        }

        // TODO: Check for pending transactions
        // This would require querying transaction repository
    }

    /**
     * Generate unique account number.
     * Format: 16 digits (YYYYMMDD + 8 random digits)
     */
    private String generateAccountNumber() {
        String datePart = LocalDateTime.now().toString()
                .replaceAll("[^0-9]", "")
                .substring(0, 8);

        String randomPart = String.format("%08d", new Random().nextInt(100000000));

        return datePart + randomPart;
    }
}
