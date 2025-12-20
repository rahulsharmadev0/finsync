package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.entity.Account;
import com.finsync.bankingsystem.gateway.domain.entity.Customer;
import com.finsync.bankingsystem.gateway.domain.repository.AccountRepository;
import com.finsync.bankingsystem.gateway.domain.repository.CustomerRepository;
import com.finsync.bankingsystem.gateway.domain.repository.IdentityVerificationRepository;
import com.finsync.bankingsystem.gateway.feature.account.dto.CloseAccountRequestDto;
import com.finsync.bankingsystem.gateway.feature.account.dto.CreateAccountRequestDto;
import com.finsync.bankingsystem.gateway.feature.account.dto.UpdateAccountRequestDto;
import com.finsync.bankingsystem.gateway.feature.account.AccountException;
import com.finsync.bankingsystem.gateway.feature.account.AccountService;

import com.finsync.bankingsystem.gateway.feature.customer.CustomerException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Comprehensive unit tests for AccountService.
 * Tests business logic, validation, edge cases, and error scenarios.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AccountService Tests")
class AccountServiceTest {

        @Mock
        private AccountRepository accountRepository;

        @Mock
        private CustomerRepository customerRepository;

        @Mock
        private IdentityVerificationRepository identityVerificationRepository;

        @InjectMocks
        private AccountService accountService;

        private Customer activeCustomer;
        private Customer inactiveCustomer;
        private Customer kycPendingCustomer;

        @BeforeEach
        void setUp() {
                // Active customer with approved KYC
                activeCustomer = Customer.builder()
                                .customerId("CUST-001")
                                .customerNumber("CUST20250101123456")
                                .firstName("John")
                                .lastName("Doe")
                                .email("john.doe@example.com")
                                .phone("9876543210")
                                .dateOfBirth(LocalDate.of(1990, 1, 1))
                                .customerStatus(Customer.CustomerStatus.ACTIVE)
                                .createdAt(LocalDateTime.now())
                                .build();

                // Inactive customer
                inactiveCustomer = Customer.builder()
                                .customerId("CUST-002")
                                .customerStatus(Customer.CustomerStatus.INACTIVE)
                                .build();

                // Customer with pending KYC
                kycPendingCustomer = Customer.builder()
                                .customerId("CUST-003")
                                .customerStatus(Customer.CustomerStatus.ACTIVE)
                                .build();
        }

        @Nested
        @DisplayName("Create Account Tests")
        class CreateAccountTests {

                @Test
                @DisplayName("Should create savings account successfully with valid request")
                void shouldCreateSavingsAccountSuccessfully() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("5000.00"))
                                        .currency("INR")
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));

                        when(accountRepository.save(any(Account.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Account result = accountService.createAccount(request);

                        // Then
                        assertThat(result).isNotNull();
                        assertThat(result.getAccountType()).isEqualTo(Account.AccountType.SAVINGS);
                        assertThat(result.getBalance()).isEqualByComparingTo(new BigDecimal("5000.00"));
                        assertThat(result.getAccountStatus()).isEqualTo(Account.AccountStatus.ACTIVE);
                        assertThat(result.getCustomerId()).isEqualTo("CUST-001");
                        assertThat(result.getAccountNumber()).hasSize(16);
                        assertThat(result.getHoldAmount()).isEqualByComparingTo(BigDecimal.ZERO);

                        ArgumentCaptor<Account> accountCaptor = ArgumentCaptor.forClass(Account.class);
                        verify(accountRepository).save(accountCaptor.capture());

                        Account savedAccount = accountCaptor.getValue();
                        assertThat(savedAccount.getAccountId()).isNotNull();
                        assertThat(savedAccount.getOpenedAt()).isNotNull();
                }

                @Test
                @DisplayName("Should fail when customer does not exist")
                void shouldFailWhenCustomerDoesNotExist() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("NONEXISTENT")
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("5000.00"))
                                        .build();

                        when(customerRepository.findById("NONEXISTENT"))
                                        .thenReturn(Optional.empty());

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(CustomerException.CUSTOMER_NOT_FOUND.getMessage());

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when customer KYC is not approved")
                void shouldFailWhenKycNotApproved() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-003")
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("5000.00"))
                                        .build();

                        when(customerRepository.findById("CUST-003"))
                                        .thenReturn(Optional.of(kycPendingCustomer));

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("KYC must be approved");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when customer is inactive")
                void shouldFailWhenCustomerInactive() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-002")
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("5000.00"))
                                        .build();

                        when(customerRepository.findById("CUST-002"))
                                        .thenReturn(Optional.of(inactiveCustomer));

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("must be active");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when initial deposit below savings minimum (1000)")
                void shouldFailWhenDepositBelowSavingsMinimum() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("999.99"))
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(AccountException.MINIMUM_BALANCE_REQUIRED.getMessage());

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when initial deposit below current minimum (5000)")
                void shouldFailWhenDepositBelowCurrentMinimum() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("CURRENT")
                                        .initialDeposit(new BigDecimal("4999.99"))
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class);

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when initial deposit below fixed deposit minimum (10000)")
                void shouldFailWhenDepositBelowFDMinimum() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("FIXED_DEPOSIT")
                                        .initialDeposit(new BigDecimal("9999.99"))
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class);

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should accept exact minimum balance for savings")
                void shouldAcceptExactMinimumForSavings() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("1000.00"))
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(accountRepository.save(any(Account.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Account result = accountService.createAccount(request);

                        // Then
                        assertThat(result).isNotNull();
                        assertThat(result.getBalance()).isEqualByComparingTo(new BigDecimal("1000.00"));
                        verify(accountRepository).save(any(Account.class));
                }

                @Test
                @DisplayName("Should fail when customer ID is null")
                void shouldFailWhenCustomerIdNull() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId(null)
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("5000.00"))
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Customer ID is required");

                        verify(customerRepository, never()).findById(any());
                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when customer ID is blank")
                void shouldFailWhenCustomerIdBlank() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("   ")
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("5000.00"))
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class);

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when account type is null")
                void shouldFailWhenAccountTypeNull() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType(null)
                                        .initialDeposit(new BigDecimal("5000.00"))
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Account type is required");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when account type is invalid")
                void shouldFailWhenAccountTypeInvalid() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("INVALID_TYPE")
                                        .initialDeposit(new BigDecimal("5000.00"))
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Invalid account type");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when initial deposit is null")
                void shouldFailWhenInitialDepositNull() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("SAVINGS")
                                        .initialDeposit(null)
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Initial deposit must be greater than zero");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when initial deposit is zero")
                void shouldFailWhenInitialDepositZero() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("SAVINGS")
                                        .initialDeposit(BigDecimal.ZERO)
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class);

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when initial deposit is negative")
                void shouldFailWhenInitialDepositNegative() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("-100.00"))
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> accountService.createAccount(request))
                                        .isInstanceOf(RuntimeException.class);

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should create account successfully without branchId")
                void shouldCreateAccountWithoutBranchId() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("5000.00"))
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(accountRepository.save(any(Account.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Account result = accountService.createAccount(request);

                        // Then
                        assertThat(result).isNotNull();
                        verify(accountRepository).save(any(Account.class));
                }

                @Test
                @DisplayName("Should use default currency (INR) when not provided")
                void shouldUseDefaultCurrencyWhenNotProvided() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("5000.00"))
                                        .currency(null)
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(accountRepository.save(any(Account.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Account result = accountService.createAccount(request);

                        // Then
                        assertThat(result.getCurrency()).isEqualTo("INR");
                }

                @Test
                @DisplayName("Should generate unique 16-digit account number")
                void shouldGenerateUnique16DigitAccountNumber() {
                        // Given
                        CreateAccountRequestDto request = CreateAccountRequestDto.builder()
                                        .customerId("CUST-001")
                                        .accountType("SAVINGS")
                                        .initialDeposit(new BigDecimal("5000.00"))
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(accountRepository.save(any(Account.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Account result1 = accountService.createAccount(request);
                        Account result2 = accountService.createAccount(request);

                        // Then
                        assertThat(result1.getAccountNumber())
                                        .hasSize(16)
                                        .matches("\\d{16}");

                        assertThat(result2.getAccountNumber())
                                        .hasSize(16)
                                        .matches("\\d{16}");

                        // While not guaranteed to be different due to random generation,
                        // the probability is extremely low
                        assertThat(result1.getAccountNumber()).isNotEqualTo(result2.getAccountNumber());
                }
        }

        @Nested
        @DisplayName("Get Account Tests")
        class GetAccountTests {

                @Test
                @DisplayName("Should retrieve account successfully by ID")
                void shouldRetrieveAccountById() {
                        // Given
                        String accountId = "ACC-001";
                        Account existingAccount = Account.builder()
                                        .accountId(accountId)
                                        .accountNumber("1234567890123456")
                                        .customerId("CUST-001")
                                        .accountType(Account.AccountType.SAVINGS)
                                        .accountStatus(Account.AccountStatus.ACTIVE)
                                        .balance(new BigDecimal("10000.00"))
                                        .holdAmount(BigDecimal.ZERO)
                                        .build();

                        when(accountRepository.findById(accountId))
                                        .thenReturn(Optional.of(existingAccount));

                        // When
                        Account result = accountService.getAccount(accountId);

                        // Then
                        assertThat(result).isNotNull();
                        assertThat(result.getAccountId()).isEqualTo(accountId);
                        assertThat(result.getBalance()).isEqualByComparingTo(new BigDecimal("10000.00"));
                        verify(accountRepository).findById(accountId);
                }

                @Test
                @DisplayName("Should throw exception when account not found")
                void shouldThrowExceptionWhenAccountNotFound() {
                        // Given
                        String nonExistentId = "NONEXISTENT";
                        when(accountRepository.findById(nonExistentId))
                                        .thenReturn(Optional.empty());

                        // When/Then
                        assertThatThrownBy(() -> accountService.getAccount(nonExistentId))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(AccountException.ACCOUNT_NOT_FOUND.getMessage());

                        verify(accountRepository).findById(nonExistentId);
                }
        }

        @Nested
        @DisplayName("Update Account Tests")
        class UpdateAccountTests {

                private Account activeAccount;

                @BeforeEach
                void setUp() {
                        activeAccount = Account.builder()
                                        .accountId("ACC-001")
                                        .accountNumber("1234567890123456")
                                        .customerId("CUST-001")
                                        .accountType(Account.AccountType.SAVINGS)
                                        .accountStatus(Account.AccountStatus.ACTIVE)
                                        .balance(new BigDecimal("10000.00"))
                                        .holdAmount(BigDecimal.ZERO)
                                        .build();
                }

                @Test
                @DisplayName("Should update account status to FROZEN")
                void shouldUpdateStatusToFrozen() {
                        // Given
                        UpdateAccountRequestDto request = UpdateAccountRequestDto.builder()
                                        .accountStatus("FROZEN")
                                        .statusChangeReason("Suspicious activity detected")
                                        .build();

                        when(accountRepository.findById("ACC-001"))
                                        .thenReturn(Optional.of(activeAccount));
                        when(accountRepository.save(any(Account.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Account result = accountService.updateAccount("ACC-001", request);

                        // Then
                        assertThat(result.getAccountStatus()).isEqualTo(Account.AccountStatus.FROZEN);
                        verify(accountRepository).save(activeAccount);
                }

                @Test
                @DisplayName("Should fail when updating to FROZEN without reason")
                void shouldFailWhenFreezingWithoutReason() {
                        // Given
                        UpdateAccountRequestDto request = UpdateAccountRequestDto.builder()
                                        .accountStatus("FROZEN")
                                        .statusChangeReason(null)
                                        .build();

                        when(accountRepository.findById("ACC-001"))
                                        .thenReturn(Optional.of(activeAccount));

                        // When/Then
                        assertThatThrownBy(() -> accountService.updateAccount("ACC-001", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Status change reason is required");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when updating to INACTIVE without reason")
                void shouldFailWhenInactivatingWithoutReason() {
                        // Given
                        UpdateAccountRequestDto request = UpdateAccountRequestDto.builder()
                                        .accountStatus("INACTIVE")
                                        .build();

                        when(accountRepository.findById("ACC-001"))
                                        .thenReturn(Optional.of(activeAccount));

                        // When/Then
                        assertThatThrownBy(() -> accountService.updateAccount("ACC-001", request))
                                        .isInstanceOf(RuntimeException.class);

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when trying to close account via update")
                void shouldFailWhenTryingToCloseViaUpdate() {
                        // Given
                        UpdateAccountRequestDto request = UpdateAccountRequestDto.builder()
                                        .accountStatus("CLOSED")
                                        .statusChangeReason("Closing account")
                                        .build();

                        when(accountRepository.findById("ACC-001"))
                                        .thenReturn(Optional.of(activeAccount));

                        // When/Then
                        assertThatThrownBy(() -> accountService.updateAccount("ACC-001", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Use the close account endpoint");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when account not found")
                void shouldFailWhenAccountNotFound() {
                        // Given
                        UpdateAccountRequestDto request = UpdateAccountRequestDto.builder()
                                        .accountStatus("ACTIVE")
                                        .build();

                        when(accountRepository.findById("NONEXISTENT"))
                                        .thenReturn(Optional.empty());

                        // When/Then
                        assertThatThrownBy(() -> accountService.updateAccount("NONEXISTENT", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(AccountException.ACCOUNT_NOT_FOUND.getMessage());

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when account already closed")
                void shouldFailWhenAccountAlreadyClosed() {
                        // Given
                        Account closedAccount = Account.builder()
                                        .accountId("ACC-001")
                                        .accountStatus(Account.AccountStatus.CLOSED)
                                        .build();

                        UpdateAccountRequestDto request = UpdateAccountRequestDto.builder()
                                        .accountStatus("ACTIVE")
                                        .statusChangeReason("Reactivating account")
                                        .build();

                        when(accountRepository.findById("ACC-001"))
                                        .thenReturn(Optional.of(closedAccount));

                        // When/Then
                        assertThatThrownBy(() -> accountService.updateAccount("ACC-001", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(AccountException.ACCOUNT_ALREADY_CLOSED.getMessage());

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should return unchanged account when no fields to update")
                void shouldReturnUnchangedWhenNoFields() {
                        // Given
                        UpdateAccountRequestDto request = UpdateAccountRequestDto.builder().build();

                        when(accountRepository.findById("ACC-001"))
                                        .thenReturn(Optional.of(activeAccount));

                        // When
                        Account result = accountService.updateAccount("ACC-001", request);

                        // Then
                        assertThat(result).isEqualTo(activeAccount);
                        verify(accountRepository, never()).save(any());
                }
        }

        @Nested
        @DisplayName("Close Account Tests")
        class CloseAccountTests {

                private Account accountWithBalance;
                private Account accountWithZeroBalance;

                @BeforeEach
                void setUp() {
                        accountWithBalance = Account.builder()
                                        .accountId("ACC-001")
                                        .accountNumber("1234567890123456")
                                        .accountStatus(Account.AccountStatus.ACTIVE)
                                        .balance(new BigDecimal("5000.00"))
                                        .holdAmount(BigDecimal.ZERO)
                                        .build();

                        accountWithZeroBalance = Account.builder()
                                        .accountId("ACC-002")
                                        .accountNumber("9876543210987654")
                                        .accountStatus(Account.AccountStatus.ACTIVE)
                                        .balance(BigDecimal.ZERO)
                                        .holdAmount(BigDecimal.ZERO)
                                        .build();
                }

                @Test
                @DisplayName("Should close account with zero balance successfully")
                void shouldCloseAccountWithZeroBalance() {
                        // Given
                        CloseAccountRequestDto request = CloseAccountRequestDto.builder()
                                        .reason("Customer request")
                                        .remarks("Moving to another bank")
                                        .customerAcknowledgement(true)
                                        .build();

                        when(accountRepository.findById("ACC-002"))
                                        .thenReturn(Optional.of(accountWithZeroBalance));
                        when(accountRepository.save(any(Account.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Account result = accountService.closeAccount("ACC-002", request);

                        // Then
                        assertThat(result.getAccountStatus()).isEqualTo(Account.AccountStatus.CLOSED);
                        assertThat(result.getClosedAt()).isNotNull();
                        verify(accountRepository).save(accountWithZeroBalance);
                }

                @Test
                @DisplayName("Should fail when closing account without customer acknowledgement")
                void shouldFailWithoutCustomerAcknowledgement() {
                        // Given
                        CloseAccountRequestDto request = CloseAccountRequestDto.builder()
                                        .reason("Customer request")
                                        .customerAcknowledgement(false)
                                        .build();

                        when(accountRepository.findById("ACC-002"))
                                        .thenReturn(Optional.of(accountWithZeroBalance));

                        // When/Then
                        assertThatThrownBy(() -> accountService.closeAccount("ACC-002", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Customer acknowledgement required");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when acknowledgement is null")
                void shouldFailWhenAcknowledgementNull() {
                        // Given
                        CloseAccountRequestDto request = CloseAccountRequestDto.builder()
                                        .reason("Customer request")
                                        .customerAcknowledgement(null)
                                        .build();

                        when(accountRepository.findById("ACC-002"))
                                        .thenReturn(Optional.of(accountWithZeroBalance));

                        // When/Then
                        assertThatThrownBy(() -> accountService.closeAccount("ACC-002", request))
                                        .isInstanceOf(RuntimeException.class);

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when reason is null")
                void shouldFailWhenReasonNull() {
                        // Given
                        CloseAccountRequestDto request = CloseAccountRequestDto.builder()
                                        .reason(null)
                                        .customerAcknowledgement(true)
                                        .build();

                        when(accountRepository.findById("ACC-002"))
                                        .thenReturn(Optional.of(accountWithZeroBalance));

                        // When/Then
                        assertThatThrownBy(() -> accountService.closeAccount("ACC-002", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Reason for closure is required");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when reason is blank")
                void shouldFailWhenReasonBlank() {
                        // Given
                        CloseAccountRequestDto request = CloseAccountRequestDto.builder()
                                        .reason("   ")
                                        .customerAcknowledgement(true)
                                        .build();

                        when(accountRepository.findById("ACC-002"))
                                        .thenReturn(Optional.of(accountWithZeroBalance));

                        // When/Then
                        assertThatThrownBy(() -> accountService.closeAccount("ACC-002", request))
                                        .isInstanceOf(RuntimeException.class);

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when account has balance without transfer account")
                void shouldFailWhenBalanceWithoutTransferAccount() {
                        // Given
                        CloseAccountRequestDto request = CloseAccountRequestDto.builder()
                                        .reason("Customer request")
                                        .customerAcknowledgement(true)
                                        .transferToAccountId(null)
                                        .build();

                        when(accountRepository.findById("ACC-001"))
                                        .thenReturn(Optional.of(accountWithBalance));

                        // When/Then
                        assertThatThrownBy(() -> accountService.closeAccount("ACC-001", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Transfer remaining balance before closing account");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when transfer target account not found")
                void shouldFailWhenTransferTargetNotFound() {
                        // Given
                        CloseAccountRequestDto request = CloseAccountRequestDto.builder()
                                        .reason("Customer request")
                                        .customerAcknowledgement(true)
                                        .transferToAccountId("NONEXISTENT")
                                        .build();

                        when(accountRepository.findById("ACC-001"))
                                        .thenReturn(Optional.of(accountWithBalance));
                        when(accountRepository.findById("NONEXISTENT"))
                                        .thenReturn(Optional.empty());

                        // When/Then
                        assertThatThrownBy(() -> accountService.closeAccount("ACC-001", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Target account not found");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when transfer target account is not active")
                void shouldFailWhenTransferTargetNotActive() {
                        // Given
                        Account inactiveTarget = Account.builder()
                                        .accountId("ACC-TARGET")
                                        .accountStatus(Account.AccountStatus.FROZEN)
                                        .build();

                        CloseAccountRequestDto request = CloseAccountRequestDto.builder()
                                        .reason("Customer request")
                                        .customerAcknowledgement(true)
                                        .transferToAccountId("ACC-TARGET")
                                        .build();

                        when(accountRepository.findById("ACC-001"))
                                        .thenReturn(Optional.of(accountWithBalance));
                        when(accountRepository.findById("ACC-TARGET"))
                                        .thenReturn(Optional.of(inactiveTarget));

                        // When/Then
                        assertThatThrownBy(() -> accountService.closeAccount("ACC-001", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Target account is not active");

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should accept valid transfer target for account with balance")
                void shouldAcceptValidTransferTarget() {
                        // Given
                        Account activeTarget = Account.builder()
                                        .accountId("ACC-TARGET")
                                        .accountStatus(Account.AccountStatus.ACTIVE)
                                        .balance(new BigDecimal("1000.00"))
                                        .build();

                        CloseAccountRequestDto request = CloseAccountRequestDto.builder()
                                        .reason("Customer request")
                                        .customerAcknowledgement(true)
                                        .transferToAccountId("ACC-TARGET")
                                        .build();

                        when(accountRepository.findById("ACC-001"))
                                        .thenReturn(Optional.of(accountWithBalance));
                        when(accountRepository.findById("ACC-TARGET"))
                                        .thenReturn(Optional.of(activeTarget));
                        when(accountRepository.save(any(Account.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Account result = accountService.closeAccount("ACC-001", request);

                        // Then
                        assertThat(result.getAccountStatus()).isEqualTo(Account.AccountStatus.CLOSED);
                        assertThat(result.getClosedAt()).isNotNull();
                        verify(accountRepository).save(accountWithBalance);
                }

                @Test
                @DisplayName("Should fail when account already closed")
                void shouldFailWhenAlreadyClosed() {
                        // Given
                        Account closedAccount = Account.builder()
                                        .accountId("ACC-001")
                                        .accountStatus(Account.AccountStatus.CLOSED)
                                        .build();

                        CloseAccountRequestDto request = CloseAccountRequestDto.builder()
                                        .reason("Customer request")
                                        .customerAcknowledgement(true)
                                        .build();

                        when(accountRepository.findById("ACC-001"))
                                        .thenReturn(Optional.of(closedAccount));

                        // When/Then
                        assertThatThrownBy(() -> accountService.closeAccount("ACC-001", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(AccountException.ACCOUNT_ALREADY_CLOSED.getMessage());

                        verify(accountRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when account not found")
                void shouldFailWhenAccountNotFound() {
                        // Given
                        CloseAccountRequestDto request = CloseAccountRequestDto.builder()
                                        .reason("Customer request")
                                        .customerAcknowledgement(true)
                                        .build();

                        when(accountRepository.findById("NONEXISTENT"))
                                        .thenReturn(Optional.empty());

                        // When/Then
                        assertThatThrownBy(() -> accountService.closeAccount("NONEXISTENT", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(AccountException.ACCOUNT_NOT_FOUND.getMessage());

                        verify(accountRepository, never()).save(any());
                }
        }

        @Nested
        @DisplayName("Get Customer Accounts Tests")
        class GetCustomerAccountsTests {

                @Test
                @DisplayName("Should retrieve all accounts for existing customer")
                void shouldRetrieveAllAccountsForCustomer() {
                        // Given
                        String customerId = "CUST-001";
                        List<Account> accounts = Arrays.asList(
                                        Account.builder().accountId("ACC-001").customerId(customerId).build(),
                                        Account.builder().accountId("ACC-002").customerId(customerId).build(),
                                        Account.builder().accountId("ACC-003").customerId(customerId).build());

                        when(customerRepository.existsById(customerId)).thenReturn(true);
                        when(accountRepository.findByCustomerId(customerId)).thenReturn(accounts);

                        // When
                        List<Account> result = accountService.getCustomerAccounts(customerId);

                        // Then
                        assertThat(result).hasSize(3);
                        assertThat(result).extracting(Account::getAccountId)
                                        .containsExactly("ACC-001", "ACC-002", "ACC-003");
                        verify(accountRepository).findByCustomerId(customerId);
                }

                @Test
                @DisplayName("Should return empty list when customer has no accounts")
                void shouldReturnEmptyListWhenNoAccounts() {
                        // Given
                        String customerId = "CUST-001";
                        when(customerRepository.existsById(customerId)).thenReturn(true);
                        when(accountRepository.findByCustomerId(customerId)).thenReturn(Collections.emptyList());

                        // When
                        List<Account> result = accountService.getCustomerAccounts(customerId);

                        // Then
                        assertThat(result).isEmpty();
                        verify(accountRepository).findByCustomerId(customerId);
                }

                @Test
                @DisplayName("Should fail when customer does not exist")
                void shouldFailWhenCustomerDoesNotExist() {
                        // Given
                        String nonExistentId = "NONEXISTENT";
                        when(customerRepository.existsById(nonExistentId)).thenReturn(false);

                        // When/Then
                        assertThatThrownBy(() -> accountService.getCustomerAccounts(nonExistentId))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(CustomerException.CUSTOMER_NOT_FOUND.getMessage());

                        verify(accountRepository, never()).findByCustomerId(any());
                }
        }
}
