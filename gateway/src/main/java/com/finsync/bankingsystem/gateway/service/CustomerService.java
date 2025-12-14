package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.Address;
import com.finsync.bankingsystem.gateway.domain.model.Customer;
import com.finsync.bankingsystem.gateway.domain.model.IdentityVerification;
import com.finsync.bankingsystem.gateway.domain.repository.AddressRepository;
import com.finsync.bankingsystem.gateway.domain.repository.CustomerRepository;
import com.finsync.bankingsystem.gateway.domain.repository.IdentityVerificationRepository;
import com.finsync.bankingsystem.gateway.dto.customer.CreateCustomerRequestDto;
import com.finsync.bankingsystem.gateway.dto.customer.UpdateCustomerRequestDto;
import com.finsync.bankingsystem.gateway.exception.CustomerException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Service layer for customer management operations.
 */
@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final AddressRepository addressRepository;
    private final IdentityVerificationRepository identityVerificationRepository;

    /**
     * Create a new customer.
     */
    @Transactional
    public Customer createCustomer(@Valid CreateCustomerRequestDto request) {
        log.info("Creating new customer: email={}", request.getEmail());

        // 1. Check for duplicate email
        if (customerRepository.findByEmail(request.getEmail()).isPresent())
            throw CustomerException.EMAIL_ALREADY_REGISTERED.toException();

        // 2. Check for duplicate phone
        if (!customerRepository.findByPhone(request.getPhone()).isEmpty())
            throw CustomerException.PHONE_ALREADY_REGISTERED.toException();

        // 3. Create Address entity first if provided
        String addressId = null;
        if (request.getAddress() != null) {
            Address address = Address.builder()
                    .addressId(UUID.randomUUID().toString())
                    .addressLine1(request.getAddress().getStreet())
                    .city(request.getAddress().getCity())
                    .state(request.getAddress().getState())
                    .postalCode(request.getAddress().getPostalCode())
                    .country(request.getAddress().getCountry() != null
                            ? request.getAddress().getCountry()
                            : "India")
                    .isVerified(false)
                    .build();

            Address savedAddress = addressRepository.save(address);
            addressId = savedAddress.getAddressId();

            log.debug("Created address: {}", addressId);
        }

        // 4. Generate customer number
        String customerNumber = generateCustomerNumber();

        // 5. Create customer entity with address FK
        String generatedId = UUID.randomUUID().toString();
        Customer customer = Customer.builder()
                .customerId(generatedId) // Pre-generate UUID for INSERT
                .customerNumber(customerNumber)
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .dateOfBirth(request.getDateOfBirth())
                .gender(request.getGender())
                .email(request.getEmail())
                .phone(request.getPhone())
                .addressId(addressId) // NEW: FK reference to address table
                .customerStatus(Customer.CustomerStatus.ACTIVE)
                .build();

        // 6. Save customer to database
        Customer savedCustomer = customerRepository.save(customer);

        log.info("Customer created successfully: customerId={}, customerNumber={}",
                savedCustomer.getCustomerId(), savedCustomer.getCustomerNumber());

        // 7. Create KYC verification record if documents provided
        if (request.getKycDocuments() != null) {
            IdentityVerification kyc = IdentityVerification.builder()
                    .verificationId(UUID.randomUUID().toString())
                    .entityType(IdentityVerification.EntityType.CUSTOMER)
                    .entityId(savedCustomer.getCustomerId())
                    .verificationType(IdentityVerification.VerificationType.KYC)
                    .documentType(request.getKycDocuments().getDocumentType())
                    .documentNumber(request.getKycDocuments().getDocumentNumber())
                    .status(IdentityVerification.VerificationStatus.PENDING)
                    .build();

            identityVerificationRepository.save(kyc);
            log.info("KYC verification created: {}", kyc.getVerificationId());
        }

        return savedCustomer;
    }

    /**
     * Get customer details by ID.
     */
    @Transactional(readOnly = true)
    public Customer getCustomer(String customerId) {
        log.info("Fetching customer details: customerId={}", customerId);

        return customerRepository.findById(customerId)
                .orElseThrow(() -> CustomerException.CUSTOMER_NOT_FOUND.toException());
    }

    /**
     * Update customer details.
     */
    @Transactional
    public Customer updateCustomer(String customerId, @Valid UpdateCustomerRequestDto request) {
        log.info("Updating customer: customerId={}", customerId);

        // 1. Fetch existing customer
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> CustomerException.CUSTOMER_NOT_FOUND.toException());
        customer.markPersisted();

        // 2. Validate customer is not closed
        if (customer.getCustomerStatus() == Customer.CustomerStatus.CLOSED) {
            throw CustomerException.CUSTOMER_INACTIVE.toException("Customer account is closed");
        }

        // 3. Update fields
        boolean updated = false;

        if (request.getEmail() != null) {
            // Check if email already exists for another customer
            customerRepository.findByEmail(request.getEmail())
                    .ifPresent(existing -> {
                        if (!existing.getCustomerId().equals(customerId)) {
                            throw CustomerException.EMAIL_ALREADY_REGISTERED.toException();
                        }
                    });

            customer.setEmail(request.getEmail());
            updated = true;
        }

        if (request.getPhone() != null) {
            // Check if phone already exists for another customer
            List<Customer> existingPhone = customerRepository.findByPhone(request.getPhone());
            if (!existingPhone.isEmpty()) {
                Customer existing = existingPhone.get(0);
                if (!existing.getCustomerId().equals(customerId)) {
                    throw CustomerException.PHONE_ALREADY_REGISTERED.toException();
                }
            }

            customer.setPhone(request.getPhone());
            updated = true;
        }

        // Update address separately if provided
        if (request.getAddress() != null) {
            if (customer.getAddressId() != null) {
                // Update existing address
                Address address = addressRepository.findById(customer.getAddressId())
                        .orElseThrow(() -> CustomerException.INVALID_CUSTOMER_DATA.toException(
                                "Address not found: " + customer.getAddressId()));
                address.markAsNotNew();

                if (request.getAddress().getStreet() != null) {
                    address.setAddressLine1(request.getAddress().getStreet());
                }
                if (request.getAddress().getCity() != null) {
                    address.setCity(request.getAddress().getCity());
                }
                if (request.getAddress().getState() != null) {
                    address.setState(request.getAddress().getState());
                }
                if (request.getAddress().getPostalCode() != null) {
                    address.setPostalCode(request.getAddress().getPostalCode());
                }
                if (request.getAddress().getCountry() != null) {
                    address.setCountry(request.getAddress().getCountry());
                }

                addressRepository.save(address);
                updated = true;
                log.debug("Updated address: {}", address.getAddressId());

            } else {
                // Create new address if customer doesn't have one
                Address newAddress = Address.builder()
                        .addressId(UUID.randomUUID().toString())
                        .addressLine1(request.getAddress().getStreet())
                        .city(request.getAddress().getCity())
                        .state(request.getAddress().getState())
                        .postalCode(request.getAddress().getPostalCode())
                        .country(request.getAddress().getCountry())
                        .isVerified(false)
                        .build();

                Address savedAddress = addressRepository.save(newAddress);
                customer.setAddressId(savedAddress.getAddressId());
                updated = true;
                log.debug("Created new address: {}", savedAddress.getAddressId());
            }
        }

        if (request.getCustomerStatus() != null) {
            Customer.CustomerStatus newStatus = Customer.CustomerStatus.valueOf(request.getCustomerStatus());

            // Validate status change reason for SUSPENDED/CLOSED
            if ((newStatus == Customer.CustomerStatus.SUSPENDED || newStatus == Customer.CustomerStatus.CLOSED)
                    && request.getStatusChangeReason() == null) {
                throw CustomerException.INVALID_CUSTOMER_DATA.toException(
                        "Status change reason is required for status " + newStatus);
            }

            customer.setCustomerStatus(newStatus);
            updated = true;
        }

        if (!updated) {
            log.warn("No fields to update for customer: {}", customerId);
            return customer;
        }

        // 3.5. Save updated customer
        Customer updatedCustomer = customerRepository.save(customer);

        log.info("Customer updated successfully: customerId={}", customerId);

        return updatedCustomer;
    }

    /**
     * Search customers by various criteria.
     */
    @Transactional(readOnly = true)
    public List<Customer> searchCustomers(String email, String phone, String customerNumber) {
        log.info("Searching customers: email={}, phone={}, customerNumber={}",
                email, phone, customerNumber);

        List<Customer> results = new ArrayList<>();

        // Search by email
        if (email != null && !email.isBlank()) {
            customerRepository.findByEmail(email).ifPresent(results::add);
        }

        // Search by phone
        if (phone != null && !phone.isBlank()) {
            results.addAll(customerRepository.findByPhone(phone));
        }

        // Search by customer number
        if (customerNumber != null && !customerNumber.isBlank()) {
            customerRepository.findByCustomerNumber(customerNumber).ifPresent(results::add);
        }

        // Remove duplicates
        Set<String> seenIds = new HashSet<>();
        results.removeIf(customer -> !seenIds.add(customer.getCustomerId()));

        log.info("Search returned {} customers", results.size());

        return results;
    }

    /**
     * Generate unique customer number.
     * Format: CUST + YYYYMMDD + 6 random digits
     */
    private String generateCustomerNumber() {
        String datePart = LocalDateTime.now().toString()
                .replaceAll("[^0-9]", "")
                .substring(0, 8);

        String randomPart = String.format("%06d", new Random().nextInt(1000000));

        return "CUST" + datePart + randomPart;
    }
}
