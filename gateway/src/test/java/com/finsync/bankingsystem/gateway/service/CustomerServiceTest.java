package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.entity.Address;
import com.finsync.bankingsystem.gateway.domain.entity.Customer;
import com.finsync.bankingsystem.gateway.domain.entity.Customer.Gender;
import com.finsync.bankingsystem.gateway.domain.entity.IdentityVerification;
import com.finsync.bankingsystem.gateway.domain.repository.CustomerRepository;
import com.finsync.bankingsystem.gateway.feature.customer.dto.CreateCustomerRequestDto;
import com.finsync.bankingsystem.gateway.feature.customer.dto.UpdateCustomerRequestDto;

import com.finsync.bankingsystem.gateway.feature.customer.CustomerException;
import com.finsync.bankingsystem.gateway.feature.customer.CustomerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Comprehensive unit tests for CustomerService.
 * Tests business logic, validation, edge cases, and error scenarios.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CustomerService Tests")
class CustomerServiceTest {

        @Mock
        private CustomerRepository customerRepository;

        @Mock
        private com.finsync.bankingsystem.gateway.domain.repository.AddressRepository addressRepository;

        @Mock
        private com.finsync.bankingsystem.gateway.domain.repository.IdentityVerificationRepository identityVerificationRepository;

        @InjectMocks
        private CustomerService customerService;

        private CreateCustomerRequestDto.AddressDetails validAddress;

        @BeforeEach
        void setUp() {
                validAddress = CreateCustomerRequestDto.AddressDetails.builder()
                                .street("123 Main Street")
                                .city("Mumbai")
                                .state("Maharashtra")
                                .postalCode("400001")
                                .country("India")
                                .build();

                // Mock address repository to return saved address
                lenient().when(addressRepository.save(any(Address.class)))
                                .thenAnswer(invocation -> {
                                        Address address = invocation.getArgument(0);
                                        address.markAsNotNew(); // Mark as persisted
                                        return address;
                                });

                // Mock identity verification repository
                lenient().when(identityVerificationRepository.save(any(IdentityVerification.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));
        }

        @Nested
        @DisplayName("Create Customer Tests")
        class CreateCustomerTests {

                @Test
                @DisplayName("Should create customer successfully with valid request")
                void shouldCreateCustomerSuccessfully() {
                        // Given
                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("John")
                                        .lastName("Doe")
                                        .dateOfBirth(LocalDate.of(1990, 01, 15))
                                        .gender(Gender.MALE)
                                        .email("john.doe@example.com")
                                        .phone("9876543210")
                                        .address(validAddress)
                                        .build();

                        when(customerRepository.findByEmail("john.doe@example.com"))
                                        .thenReturn(Optional.empty());
                        when(customerRepository.findByPhone("9876543210"))
                                        .thenReturn(Collections.emptyList());
                        when(customerRepository.save(any(Customer.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Customer result = customerService.createCustomer(request);

                        // Then
                        assertThat(result).isNotNull();
                        assertThat(result.getFirstName()).isEqualTo("John");
                        assertThat(result.getLastName()).isEqualTo("Doe");
                        assertThat(result.getEmail()).isEqualTo("john.doe@example.com");
                        assertThat(result.getPhone()).isEqualTo("9876543210");
                        assertThat(result.getGender()).isEqualTo(Customer.Gender.MALE);
                        assertThat(result.getCustomerStatus()).isEqualTo(Customer.CustomerStatus.ACTIVE);
                        assertThat(result.getCustomerNumber()).startsWith("CUST");
                        assertThat(result.getCustomerId()).isNotNull();

                        // Verify Address was created
                        ArgumentCaptor<Address> addressCaptor = ArgumentCaptor.forClass(Address.class);
                        verify(addressRepository).save(addressCaptor.capture());

                        Address savedAddress = addressCaptor.getValue();
                        assertThat(savedAddress.getAddressLine1()).isEqualTo("123 Main Street");
                        assertThat(savedAddress.getCity()).isEqualTo("Mumbai");
                        assertThat(savedAddress.getState()).isEqualTo("Maharashtra");
                        assertThat(savedAddress.getCountry()).isEqualTo("India");
                        assertThat(savedAddress.getPostalCode()).isEqualTo("400001");
                        assertThat(savedAddress.getIsVerified()).isFalse();

                        // Verify Customer has address FK
                        ArgumentCaptor<Customer> customerCaptor = ArgumentCaptor.forClass(Customer.class);
                        verify(customerRepository).save(customerCaptor.capture());

                        Customer savedCustomer = customerCaptor.getValue();
                        assertThat(savedCustomer.getAddressId()).isNotNull();
                        assertThat(savedCustomer.getAddressId()).isEqualTo(savedAddress.getAddressId());
                }

                @Test
                @DisplayName("Should fail when customer is under 18 years old")
                void shouldFailWhenCustomerUnderage() {
                        // Given - Customer born 10 years ago
                        var recentDate = LocalDate.now().minusYears(10);

                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("Young")
                                        .lastName("Person")
                                        .dateOfBirth(recentDate)
                                        .gender(Gender.MALE)
                                        .email("young@example.com")
                                        .phone("9876543210")
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> customerService.createCustomer(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(CustomerException.CUSTOMER_UNDERAGE.getMessage());

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when customer is exactly 17 years old (boundary test)")
                void shouldFailWhenCustomerExactly17YearsOld() {
                        // Given - Exactly 17 years old
                        var birthDate = LocalDate.now().minusYears(17);

                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("Almost")
                                        .lastName("Adult")
                                        .dateOfBirth(birthDate)
                                        .gender(Gender.FEMALE)
                                        .email("almost@example.com")
                                        .phone("9876543210")
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> customerService.createCustomer(request))
                                        .isInstanceOf(RuntimeException.class);

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should accept customer who is exactly 18 years old (boundary test)")
                void shouldAcceptCustomerExactly18YearsOld() {
                        // Given - Exactly 18 years old
                        var birthDate = LocalDate.now().minusYears(18);

                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("Just")
                                        .lastName("Adult")
                                        .dateOfBirth(birthDate)
                                        .gender(Gender.MALE)
                                        .email("just.adult@example.com")
                                        .phone("9876543210")
                                        .build();

                        when(customerRepository.findByEmail(any())).thenReturn(Optional.empty());
                        when(customerRepository.findByPhone(any())).thenReturn(Collections.emptyList());
                        when(customerRepository.save(any(Customer.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Customer result = customerService.createCustomer(request);

                        // Then
                        assertThat(result).isNotNull();
                        verify(customerRepository).save(any(Customer.class));
                }

                @Test
                @DisplayName("Should accept customer who is 100 years old (edge case)")
                void shouldAcceptVeryOldCustomer() {
                        // Given - 100 years old
                        var birthDate = LocalDate.now().minusYears(100);

                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("Very")
                                        .lastName("Old")
                                        .dateOfBirth(birthDate)
                                        .gender(Gender.OTHER)
                                        .email("old@example.com")
                                        .phone("9876543210")
                                        .build();

                        when(customerRepository.findByEmail(any())).thenReturn(Optional.empty());
                        when(customerRepository.findByPhone(any())).thenReturn(Collections.emptyList());
                        when(customerRepository.save(any(Customer.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Customer result = customerService.createCustomer(request);

                        // Then
                        assertThat(result).isNotNull();
                        verify(customerRepository).save(any(Customer.class));
                }

                @Test
                @DisplayName("Should fail when email already registered")
                void shouldFailWhenEmailAlreadyRegistered() {
                        // Given
                        Customer existingCustomer = Customer.builder()
                                        .customerId("EXISTING-001")
                                        .email("john.doe@example.com")
                                        .build();

                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("John")
                                        .lastName("Doe")
                                        .dateOfBirth(LocalDate.of(1990, 01, 15))
                                        .gender(Gender.MALE)
                                        .email("john.doe@example.com")
                                        .phone("9876543210")
                                        .build();

                        when(customerRepository.findByEmail("john.doe@example.com"))
                                        .thenReturn(Optional.of(existingCustomer));

                        // When/Then
                        assertThatThrownBy(() -> customerService.createCustomer(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(CustomerException.EMAIL_ALREADY_REGISTERED.getMessage());

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when phone already registered")
                void shouldFailWhenPhoneAlreadyRegistered() {
                        // Given
                        Customer existingCustomer = Customer.builder()
                                        .customerId("EXISTING-001")
                                        .phone("9876543210")
                                        .build();

                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("John")
                                        .lastName("Doe")
                                        .dateOfBirth(LocalDate.of(1990, 01, 15))
                                        .gender(Gender.MALE)
                                        .email("john.doe@example.com")
                                        .phone("9876543210")
                                        .build();

                        when(customerRepository.findByEmail(any())).thenReturn(Optional.empty());
                        when(customerRepository.findByPhone("9876543210"))
                                        .thenReturn(List.of(existingCustomer));

                        // When/Then
                        assertThatThrownBy(() -> customerService.createCustomer(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(CustomerException.PHONE_ALREADY_REGISTERED.getMessage());

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when first name is null")
                void shouldFailWhenFirstNameNull() {
                        // Given
                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName(null)
                                        .lastName("Doe")
                                        .dateOfBirth(LocalDate.of(1990, 01, 15))
                                        .gender(Gender.MALE)
                                        .email("john.doe@example.com")
                                        .phone("9876543210")
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> customerService.createCustomer(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("First name is required");

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when first name is blank")
                void shouldFailWhenFirstNameBlank() {
                        // Given
                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("   ")
                                        .lastName("Doe")
                                        .dateOfBirth(LocalDate.of(1990, 01, 15))
                                        .gender(Gender.MALE)
                                        .email("john.doe@example.com")
                                        .phone("9876543210")
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> customerService.createCustomer(request))
                                        .isInstanceOf(RuntimeException.class);

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when last name is null")
                void shouldFailWhenLastNameNull() {
                        // Given
                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("John")
                                        .lastName(null)
                                        .dateOfBirth(LocalDate.of(1990, 01, 15))
                                        .gender(Gender.MALE)
                                        .email("john.doe@example.com")
                                        .phone("9876543210")
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> customerService.createCustomer(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Last name is required");

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when email is invalid format")
                void shouldFailWhenEmailInvalidFormat() {
                        // Given
                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("John")
                                        .lastName("Doe")
                                        .dateOfBirth(LocalDate.of(1990, 01, 15))
                                        .gender(Gender.MALE)
                                        .email("invalid-email-format")
                                        .phone("9876543210")
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> customerService.createCustomer(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(CustomerException.INVALID_EMAIL_FORMAT.getMessage());

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail with various invalid email formats")
                void shouldFailWithVariousInvalidEmailFormats() {
                        String[] invalidEmails = {
                                        "plaintext",
                                        "@example.com",
                                        "user@",
                                        "user @example.com", // Space not allowed
                                        "user@.com"
                        };

                        for (String invalidEmail : invalidEmails) {
                                CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                                .firstName("John")
                                                .lastName("Doe")
                                                .dateOfBirth(LocalDate.of(1990, 01, 15))
                                                .gender(Gender.MALE)
                                                .email(invalidEmail)
                                                .phone("9876543210")
                                                .build();

                                assertThatThrownBy(() -> customerService.createCustomer(request))
                                                .isInstanceOf(RuntimeException.class)
                                                .withFailMessage("Should fail for email: " + invalidEmail);
                        }

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should accept valid email formats")
                void shouldAcceptValidEmailFormats() {
                        String[] validEmails = {
                                        "user@example.com",
                                        "user.name@example.com",
                                        "user+tag@example.co.in",
                                        "user_name@example.org",
                                        "user123@example.com"
                        };

                        for (String validEmail : validEmails) {
                                CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                                .firstName("John")
                                                .lastName("Doe")
                                                .dateOfBirth(LocalDate.of(1990, 01, 15))
                                                .gender(Gender.MALE)
                                                .email(validEmail)
                                                .phone("9876543210")
                                                .build();

                                when(customerRepository.findByEmail(validEmail)).thenReturn(Optional.empty());
                                when(customerRepository.findByPhone(any())).thenReturn(Collections.emptyList());
                                when(customerRepository.save(any(Customer.class)))
                                                .thenAnswer(invocation -> invocation.getArgument(0));

                                assertThatCode(() -> customerService.createCustomer(request))
                                                .doesNotThrowAnyException();

                                reset(customerRepository);
                        }
                }

                @Test
                @DisplayName("Should fail when phone is not 10 digits")
                void shouldFailWhenPhoneInvalidFormat() {
                        // Given
                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("John")
                                        .lastName("Doe")
                                        .dateOfBirth(LocalDate.of(1990, 01, 15))
                                        .gender(Gender.MALE)
                                        .email("john.doe@example.com")
                                        .phone("123") // Too short
                                        .build();

                        // When/Then
                        assertThatThrownBy(() -> customerService.createCustomer(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(CustomerException.INVALID_PHONE_FORMAT.getMessage());

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @org.junit.jupiter.api.Disabled("Relies on Spring AOP validation not present in unit test")
                @DisplayName("Should fail with various invalid phone formats")
                void shouldFailWithVariousInvalidPhoneFormats() {
                        String[] invalidPhones = {
                                        "123", // Too short
                                        "12345678901", // Too long
                                        "98765432ab", // Contains letters
                                        "9876-543210", // Contains hyphen
                                        "+919876543210", // Contains +
                                        "9876 543210" // Contains space
                        };

                        for (String invalidPhone : invalidPhones) {
                                CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                                .firstName("John")
                                                .lastName("Doe")
                                                .dateOfBirth(LocalDate.of(1990, 01, 15))
                                                .gender(Gender.MALE)
                                                .email("john.doe@example.com")
                                                .phone(invalidPhone)
                                                .build();

                                assertThatThrownBy(() -> customerService.createCustomer(request))
                                                .isInstanceOf(RuntimeException.class)
                                                .withFailMessage("Should fail for phone: " + invalidPhone);
                        }

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when gender is invalid")
                void shouldFailWhenGenderInvalid() {
                        // Given
                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("John")
                                        .lastName("Doe")
                                        .dateOfBirth(LocalDate.of(1990, 01, 15))
                                        .gender(null)
                                        .email("john.doe@example.com")
                                        .phone("9876543210")
                                        .build();

                        // When/Then - No need to mock repository since validation fails before
                        // uniqueness check
                        assertThatThrownBy(() -> customerService.createCustomer(request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Invalid gender");

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should accept all valid gender values")
                void shouldAcceptAllValidGenderValues() {
                        Gender[] validGenders = { Gender.MALE, Gender.FEMALE, Gender.OTHER };

                        for (Gender gender : validGenders) {
                                CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                                .firstName("Test")
                                                .lastName("User")
                                                .dateOfBirth(LocalDate.of(1990, 01, 15))
                                                .gender(gender)
                                                .email("test" + gender + "@example.com")
                                                .phone("9876543210")
                                                .build();

                                when(customerRepository.findByEmail(any())).thenReturn(Optional.empty());
                                when(customerRepository.findByPhone(any())).thenReturn(Collections.emptyList());
                                when(customerRepository.save(any(Customer.class)))
                                                .thenAnswer(invocation -> invocation.getArgument(0));

                                assertThatCode(() -> customerService.createCustomer(request))
                                                .doesNotThrowAnyException();

                                reset(customerRepository);
                        }
                }

                @Test
                @DisplayName("Should generate unique customer number")
                void shouldGenerateUniqueCustomerNumber() {
                        // Given
                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("John")
                                        .lastName("Doe")
                                        .dateOfBirth(LocalDate.of(1990, 01, 15))
                                        .gender(Gender.MALE)
                                        .email("john@example.com")
                                        .phone("9876543210")
                                        .build();

                        when(customerRepository.findByEmail(any())).thenReturn(Optional.empty());
                        when(customerRepository.findByPhone(any())).thenReturn(Collections.emptyList());
                        when(customerRepository.save(any(Customer.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Customer result1 = customerService.createCustomer(request);

                        request.setEmail("john2@example.com");
                        Customer result2 = customerService.createCustomer(request);

                        // Then
                        assertThat(result1.getCustomerNumber()).startsWith("CUST");
                        assertThat(result2.getCustomerNumber()).startsWith("CUST");
                        assertThat(result1.getCustomerNumber()).isNotEqualTo(result2.getCustomerNumber());
                }

                @Test
                @DisplayName("Should create customer without address")
                void shouldCreateCustomerWithoutAddress() {
                        // Given
                        CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                                        .firstName("John")
                                        .lastName("Doe")
                                        .dateOfBirth(LocalDate.of(1990, 01, 15))
                                        .gender(Gender.MALE)
                                        .email("john.doe@example.com")
                                        .phone("9876543210")
                                        .address(null)
                                        .build();

                        when(customerRepository.findByEmail(any())).thenReturn(Optional.empty());
                        when(customerRepository.findByPhone(any())).thenReturn(Collections.emptyList());
                        when(customerRepository.save(any(Customer.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Customer result = customerService.createCustomer(request);

                        // Then
                        assertThat(result).isNotNull();
                        assertThat(result.getAddressId()).isNull();

                        // Verify no address was created
                        verify(addressRepository, never()).save(any(Address.class));
                }
        }

        @Nested
        @DisplayName("Get Customer Tests")
        class GetCustomerTests {

                @Test
                @DisplayName("Should retrieve customer successfully by ID")
                void shouldRetrieveCustomerById() {
                        // Given
                        Customer existingCustomer = Customer.builder()
                                        .customerId("CUST-001")
                                        .customerNumber("CUST20250101123456")
                                        .firstName("John")
                                        .lastName("Doe")
                                        .email("john.doe@example.com")
                                        .customerStatus(Customer.CustomerStatus.ACTIVE)
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(existingCustomer));

                        // When
                        Customer result = customerService.getCustomer("CUST-001");

                        // Then
                        assertThat(result).isNotNull();
                        assertThat(result.getCustomerId()).isEqualTo("CUST-001");
                        assertThat(result.getFirstName()).isEqualTo("John");
                        verify(customerRepository).findById("CUST-001");
                }

                @Test
                @DisplayName("Should throw exception when customer not found")
                void shouldThrowExceptionWhenCustomerNotFound() {
                        // Given
                        when(customerRepository.findById("NONEXISTENT"))
                                        .thenReturn(Optional.empty());

                        // When/Then
                        assertThatThrownBy(() -> customerService.getCustomer("NONEXISTENT"))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(CustomerException.CUSTOMER_NOT_FOUND.getMessage());

                        verify(customerRepository).findById("NONEXISTENT");
                }
        }

        @Nested
        @DisplayName("Update Customer Tests")
        class UpdateCustomerTests {

                private Customer activeCustomer;

                @BeforeEach
                void setUp() {
                        activeCustomer = Customer.builder()
                                        .customerId("CUST-001")
                                        .customerNumber("CUST20250101123456")
                                        .firstName("John")
                                        .lastName("Doe")
                                        .email("john.doe@example.com")
                                        .phone("9876543210")
                                        .customerStatus(Customer.CustomerStatus.ACTIVE)
                                        .build();
                }

                @Test
                @DisplayName("Should update email successfully")
                void shouldUpdateEmailSuccessfully() {
                        // Given
                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                                        .email("newemail@example.com")
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(customerRepository.findByEmail("newemail@example.com"))
                                        .thenReturn(Optional.empty());
                        when(customerRepository.save(any(Customer.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Customer result = customerService.updateCustomer("CUST-001", request);

                        // Then
                        assertThat(result.getEmail()).isEqualTo("newemail@example.com");
                        verify(customerRepository).save(activeCustomer);
                }

                @Test
                @DisplayName("Should fail when updating to duplicate email")
                void shouldFailWhenUpdatingToDuplicateEmail() {
                        // Given
                        Customer anotherCustomer = Customer.builder()
                                        .customerId("CUST-002")
                                        .email("another@example.com")
                                        .build();

                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                                        .email("another@example.com")
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(customerRepository.findByEmail("another@example.com"))
                                        .thenReturn(Optional.of(anotherCustomer));

                        // When/Then
                        assertThatThrownBy(() -> customerService.updateCustomer("CUST-001", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(CustomerException.EMAIL_ALREADY_REGISTERED.getMessage());

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should allow updating email to same value")
                void shouldAllowUpdatingEmailToSameValue() {
                        // Given
                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                                        .email("john.doe@example.com")
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(customerRepository.findByEmail("john.doe@example.com"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(customerRepository.save(any(Customer.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Customer result = customerService.updateCustomer("CUST-001", request);

                        // Then
                        assertThat(result.getEmail()).isEqualTo("john.doe@example.com");
                        verify(customerRepository).save(activeCustomer);
                }

                @Test
                @DisplayName("Should update phone successfully")
                void shouldUpdatePhoneSuccessfully() {
                        // Given
                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                                        .phone("9999999999")
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(customerRepository.findByPhone("9999999999"))
                                        .thenReturn(Collections.emptyList());
                        when(customerRepository.save(any(Customer.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Customer result = customerService.updateCustomer("CUST-001", request);

                        // Then
                        assertThat(result.getPhone()).isEqualTo("9999999999");
                        verify(customerRepository).save(activeCustomer);
                }

                @Test
                @DisplayName("Should fail when updating to duplicate phone")
                void shouldFailWhenUpdatingToDuplicatePhone() {
                        // Given
                        Customer anotherCustomer = Customer.builder()
                                        .customerId("CUST-002")
                                        .phone("9999999999")
                                        .build();

                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                                        .phone("9999999999")
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(customerRepository.findByPhone("9999999999"))
                                        .thenReturn(List.of(anotherCustomer));

                        // When/Then
                        assertThatThrownBy(() -> customerService.updateCustomer("CUST-001", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(CustomerException.PHONE_ALREADY_REGISTERED.getMessage());

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should update address fields successfully")
                void shouldUpdateAddressSuccessfully() {
                        // Given
                        UpdateCustomerRequestDto.AddressDetails newAddress = UpdateCustomerRequestDto.AddressDetails
                                        .builder()
                                        .street("456 New Street")
                                        .city("Delhi")
                                        .state("Delhi")
                                        .country("India")
                                        .postalCode("110001")
                                        .build();

                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                                        .address(newAddress)
                                        .build();

                        // Setup existing address
                        Address existingAddress = Address.builder()
                                        .addressId("ADDR-001")
                                        .addressLine1("123 Old Street")
                                        .city("Mumbai")
                                        .state("Maharashtra")
                                        .postalCode("400001")
                                        .country("India")
                                        .isVerified(false)
                                        .build();
                        activeCustomer.setAddressId("ADDR-001");

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(addressRepository.findById("ADDR-001"))
                                        .thenReturn(Optional.of(existingAddress));
                        when(customerRepository.save(any(Customer.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Customer result = customerService.updateCustomer("CUST-001", request);

                        // Then
                        // Verify Address was updated (not customer)
                        ArgumentCaptor<Address> addressCaptor = ArgumentCaptor.forClass(Address.class);
                        verify(addressRepository).save(addressCaptor.capture());

                        Address updatedAddress = addressCaptor.getValue();
                        assertThat(updatedAddress.getAddressLine1()).isEqualTo("456 New Street");
                        assertThat(updatedAddress.getCity()).isEqualTo("Delhi");
                        assertThat(updatedAddress.getState()).isEqualTo("Delhi");

                        // Customer addressId should remain unchanged
                        assertThat(result.getAddressId()).isEqualTo("ADDR-001");
                        verify(customerRepository).save(activeCustomer);
                }

                @Test
                @DisplayName("Should update customer status to SUSPENDED with reason")
                void shouldUpdateStatusToSuspended() {
                        // Given
                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                                        .customerStatus("SUSPENDED")
                                        .statusChangeReason("Fraudulent activity detected")
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));
                        when(customerRepository.save(any(Customer.class)))
                                        .thenAnswer(invocation -> invocation.getArgument(0));

                        // When
                        Customer result = customerService.updateCustomer("CUST-001", request);

                        // Then
                        assertThat(result.getCustomerStatus()).isEqualTo(Customer.CustomerStatus.SUSPENDED);
                        verify(customerRepository).save(activeCustomer);
                }

                @Test
                @DisplayName("Should fail when suspending without reason")
                void shouldFailWhenSuspendingWithoutReason() {
                        // Given
                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                                        .customerStatus("SUSPENDED")
                                        .statusChangeReason(null)
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));

                        // When/Then
                        assertThatThrownBy(() -> customerService.updateCustomer("CUST-001", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("Status change reason is required");

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when closing without reason")
                void shouldFailWhenClosingWithoutReason() {
                        // Given
                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                                        .customerStatus("CLOSED")
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));

                        // When/Then
                        assertThatThrownBy(() -> customerService.updateCustomer("CUST-001", request))
                                        .isInstanceOf(RuntimeException.class);

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when customer not found")
                void shouldFailWhenCustomerNotFound() {
                        // Given
                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                                        .email("new@example.com")
                                        .build();

                        when(customerRepository.findById("NONEXISTENT"))
                                        .thenReturn(Optional.empty());

                        // When/Then
                        assertThatThrownBy(() -> customerService.updateCustomer("NONEXISTENT", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessage(CustomerException.CUSTOMER_NOT_FOUND.getMessage());

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should fail when customer is closed")
                void shouldFailWhenCustomerClosed() {
                        // Given
                        Customer closedCustomer = Customer.builder()
                                        .customerId("CUST-001")
                                        .customerStatus(Customer.CustomerStatus.CLOSED)
                                        .build();

                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                                        .email("new@example.com")
                                        .build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(closedCustomer));

                        // When/Then
                        assertThatThrownBy(() -> customerService.updateCustomer("CUST-001", request))
                                        .isInstanceOf(RuntimeException.class)
                                        .hasMessageContaining("closed");

                        verify(customerRepository, never()).save(any());
                }

                @Test
                @DisplayName("Should return unchanged customer when no fields to update")
                void shouldReturnUnchangedWhenNoFields() {
                        // Given
                        UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder().build();

                        when(customerRepository.findById("CUST-001"))
                                        .thenReturn(Optional.of(activeCustomer));

                        // When
                        Customer result = customerService.updateCustomer("CUST-001", request);

                        // Then
                        assertThat(result).isEqualTo(activeCustomer);
                        verify(customerRepository, never()).save(any());
                }
        }

        @Nested
        @DisplayName("Search Customers Tests")
        class SearchCustomersTests {

                @Test
                @DisplayName("Should search customer by email")
                void shouldSearchByEmail() {
                        // Given
                        Customer customer = Customer.builder()
                                        .customerId("CUST-001")
                                        .email("john@example.com")
                                        .build();

                        when(customerRepository.findByEmail("john@example.com"))
                                        .thenReturn(Optional.of(customer));

                        // When
                        List<Customer> result = customerService.searchCustomers("john@example.com", null, null);

                        // Then
                        assertThat(result).hasSize(1);
                        assertThat(result.get(0).getCustomerId()).isEqualTo("CUST-001");
                        verify(customerRepository).findByEmail("john@example.com");
                }

                @Test
                @DisplayName("Should search customer by phone")
                void shouldSearchByPhone() {
                        // Given
                        Customer customer = Customer.builder()
                                        .customerId("CUST-001")
                                        .phone("9876543210")
                                        .build();

                        when(customerRepository.findByPhone("9876543210"))
                                        .thenReturn(List.of(customer));

                        // When
                        List<Customer> result = customerService.searchCustomers(null, "9876543210", null);

                        // Then
                        assertThat(result).hasSize(1);
                        assertThat(result.get(0).getCustomerId()).isEqualTo("CUST-001");
                        verify(customerRepository).findByPhone("9876543210");
                }

                @Test
                @DisplayName("Should search customer by customer number")
                void shouldSearchByCustomerNumber() {
                        // Given
                        Customer customer = Customer.builder()
                                        .customerId("CUST-001")
                                        .customerNumber("CUST20250101123456")
                                        .build();

                        when(customerRepository.findByCustomerNumber("CUST20250101123456"))
                                        .thenReturn(Optional.of(customer));

                        // When
                        List<Customer> result = customerService.searchCustomers(null, null, "CUST20250101123456");

                        // Then
                        assertThat(result).hasSize(1);
                        assertThat(result.get(0).getCustomerId()).isEqualTo("CUST-001");
                        verify(customerRepository).findByCustomerNumber("CUST20250101123456");
                }

                @Test
                @DisplayName("Should remove duplicates when searching by multiple criteria")
                void shouldRemoveDuplicates() {
                        // Given
                        Customer customer = Customer.builder()
                                        .customerId("CUST-001")
                                        .email("john@example.com")
                                        .phone("9876543210")
                                        .customerNumber("CUST20250101123456")
                                        .build();

                        when(customerRepository.findByEmail("john@example.com"))
                                        .thenReturn(Optional.of(customer));
                        when(customerRepository.findByPhone("9876543210"))
                                        .thenReturn(List.of(customer));
                        when(customerRepository.findByCustomerNumber("CUST20250101123456"))
                                        .thenReturn(Optional.of(customer));

                        // When
                        List<Customer> result = customerService.searchCustomers(
                                        "john@example.com", "9876543210", "CUST20250101123456");

                        // Then - Should return only 1 customer despite matching all 3 criteria
                        assertThat(result).hasSize(1);
                        assertThat(result.get(0).getCustomerId()).isEqualTo("CUST-001");
                }

                @Test
                @DisplayName("Should return empty list when no matches found")
                void shouldReturnEmptyListWhenNoMatches() {
                        // Given
                        when(customerRepository.findByEmail("nonexistent@example.com"))
                                        .thenReturn(Optional.empty());

                        // When
                        List<Customer> result = customerService.searchCustomers("nonexistent@example.com", null, null);

                        // Then
                        assertThat(result).isEmpty();
                }

                @Test
                @DisplayName("Should handle null search parameters")
                void shouldHandleNullParameters() {
                        // When
                        List<Customer> result = customerService.searchCustomers(null, null, null);

                        // Then
                        assertThat(result).isEmpty();
                        verify(customerRepository, never()).findByEmail(any());
                        verify(customerRepository, never()).findByPhone(any());
                        verify(customerRepository, never()).findByCustomerNumber(any());
                }

                @Test
                @DisplayName("Should handle blank search parameters")
                void shouldHandleBlankParameters() {
                        // When
                        List<Customer> result = customerService.searchCustomers("", "  ", "   ");

                        // Then
                        assertThat(result).isEmpty();
                        verify(customerRepository, never()).findByEmail(any());
                        verify(customerRepository, never()).findByPhone(any());
                        verify(customerRepository, never()).findByCustomerNumber(any());
                }
        }
}
