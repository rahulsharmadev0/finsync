package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.Customer;
import com.finsync.bankingsystem.gateway.domain.repository.CustomerRepository;
import com.finsync.bankingsystem.gateway.dto.customer.CreateCustomerRequest;
import com.finsync.bankingsystem.gateway.dto.customer.UpdateCustomerRequest;
import com.finsync.bankingsystem.gateway.exception.BusinessException;
import com.finsync.bankingsystem.gateway.exception.CustomerException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.*;

/**
 * Service layer for customer management operations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerService {
    
    private final CustomerRepository customerRepository;
    
    private static final int MINIMUM_AGE = 18;
    
    /**
     * Create a new customer.
     */
    @Transactional
    public Customer createCustomer(CreateCustomerRequest request) {
        log.info("Creating new customer: email={}", request.getEmail());
        
        // 1. Validate request
        validateCreateCustomerRequest(request);
        
        // 2. Parse and validate date of birth
        LocalDate dob = parseDate(request.getDateOfBirth());
        validateAge(dob);
        
        // 3. Check for duplicate email
        if (customerRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new BusinessException(CustomerException.EMAIL_ALREADY_REGISTERED,
                    Map.of("email", request.getEmail()));
        }
        
        // 4. Check for duplicate phone
        List<Customer> existingPhone = customerRepository.findByPhone(request.getPhone());
        if (!existingPhone.isEmpty()) {
            throw new BusinessException(CustomerException.PHONE_ALREADY_REGISTERED,
                    Map.of("phone", request.getPhone()));
        }
        
        // 5. Generate customer number
        String customerNumber = generateCustomerNumber();
        
        // 6. Create customer entity
        Customer customer = Customer.builder()
                .customerId(UUID.randomUUID().toString())
                .customerNumber(customerNumber)
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .dateOfBirth(dob)
                .gender(Customer.Gender.valueOf(request.getGender()))
                .email(request.getEmail())
                .phone(request.getPhone())
                .customerStatus(Customer.CustomerStatus.ACTIVE)
                .kycStatus(Customer.KycStatus.PENDING) // Initial status
                .createdAt(LocalDateTime.now())
                .build();
        
        // 7. Set address if provided
        if (request.getAddress() != null) {
            customer.setAddress(request.getAddress().getStreet());
            customer.setCity(request.getAddress().getCity());
            customer.setState(request.getAddress().getState());
            customer.setCountry(request.getAddress().getCountry());
            customer.setPostalCode(request.getAddress().getPostalCode());
        }
        
        // 8. Save to database
        Customer savedCustomer = customerRepository.save(customer);
        
        log.info("Customer created successfully: customerId={}, customerNumber={}", 
                savedCustomer.getCustomerId(), customerNumber);
        
        // 9. TODO: Initiate KYC process if documents provided
        if (request.getKycDocuments() != null) {
            log.info("KYC documents submitted for customer: {}", savedCustomer.getCustomerId());
            // In real system: queue KYC verification task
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
                .orElseThrow(() -> new BusinessException(CustomerException.CUSTOMER_NOT_FOUND,
                        Map.of("customerId", customerId)));
    }
    
    /**
     * Update customer details.
     */
    @Transactional
    public Customer updateCustomer(String customerId, UpdateCustomerRequest request) {
        log.info("Updating customer: customerId={}", customerId);
        
        // 1. Fetch existing customer
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new BusinessException(CustomerException.CUSTOMER_NOT_FOUND,
                        Map.of("customerId", customerId)));
        
        // 2. Validate customer is not closed
        if (customer.getCustomerStatus() == Customer.CustomerStatus.CLOSED) {
            throw new BusinessException(CustomerException.CUSTOMER_INACTIVE,
                    "Customer account is closed");
        }
        
        // 3. Update fields
        boolean updated = false;
        
        if (request.getEmail() != null) {
            // Check if email already exists for another customer
            customerRepository.findByEmail(request.getEmail())
                    .ifPresent(existing -> {
                        if (!existing.getCustomerId().equals(customerId)) {
                            throw new BusinessException(CustomerException.EMAIL_ALREADY_REGISTERED,
                                    Map.of("email", request.getEmail()));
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
                    throw new BusinessException(CustomerException.PHONE_ALREADY_REGISTERED,
                            Map.of("phone", request.getPhone()));
                }
            }
            
            customer.setPhone(request.getPhone());
            updated = true;
        }
        
        if (request.getAddress() != null) {
            if (request.getAddress().getStreet() != null) {
                customer.setAddress(request.getAddress().getStreet());
                updated = true;
            }
            if (request.getAddress().getCity() != null) {
                customer.setCity(request.getAddress().getCity());
                updated = true;
            }
            if (request.getAddress().getState() != null) {
                customer.setState(request.getAddress().getState());
                updated = true;
            }
            if (request.getAddress().getCountry() != null) {
                customer.setCountry(request.getAddress().getCountry());
                updated = true;
            }
            if (request.getAddress().getPostalCode() != null) {
                customer.setPostalCode(request.getAddress().getPostalCode());
                updated = true;
            }
        }
        
        if (request.getCustomerStatus() != null) {
            Customer.CustomerStatus newStatus = Customer.CustomerStatus.valueOf(request.getCustomerStatus());
            
            // Validate status change reason for SUSPENDED/CLOSED
            if ((newStatus == Customer.CustomerStatus.SUSPENDED || newStatus == Customer.CustomerStatus.CLOSED)
                    && request.getStatusChangeReason() == null) {
                throw new BusinessException(CustomerException.INVALID_CUSTOMER_DATA,
                        "Status change reason is required");
            }
            
            customer.setCustomerStatus(newStatus);
            updated = true;
        }
        
        if (!updated) {
            log.warn("No fields to update for customer: {}", customerId);
            return customer;
        }
        
        // 4. Save updated customer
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
    
    // ===== Validation Methods =====
    
    private void validateCreateCustomerRequest(CreateCustomerRequest request) {
        if (request.getFirstName() == null || request.getFirstName().isBlank()) {
            throw new BusinessException(CustomerException.INVALID_CUSTOMER_DATA, "First name is required");
        }
        
        if (request.getLastName() == null || request.getLastName().isBlank()) {
            throw new BusinessException(CustomerException.INVALID_CUSTOMER_DATA, "Last name is required");
        }
        
        if (request.getDateOfBirth() == null) {
            throw new BusinessException(CustomerException.INVALID_CUSTOMER_DATA, "Date of birth is required");
        }
        
        if (request.getGender() == null || request.getGender().isBlank()) {
            throw new BusinessException(CustomerException.INVALID_CUSTOMER_DATA, "Gender is required");
        }
        
        if (request.getEmail() == null || request.getEmail().isBlank()) {
            throw new BusinessException(CustomerException.INVALID_CUSTOMER_DATA, "Email is required");
        }
        
        if (request.getPhone() == null || request.getPhone().isBlank()) {
            throw new BusinessException(CustomerException.INVALID_CUSTOMER_DATA, "Phone is required");
        }
        
        // Validate email format
        if (!request.getEmail().matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new BusinessException(CustomerException.INVALID_EMAIL_FORMAT);
        }
        
        // Validate phone format (10 digits)
        if (!request.getPhone().matches("^\\d{10}$")) {
            throw new BusinessException(CustomerException.INVALID_PHONE_FORMAT);
        }
        
        // Validate gender
        try {
            Customer.Gender.valueOf(request.getGender());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(CustomerException.INVALID_CUSTOMER_DATA,
                    "Invalid gender: " + request.getGender());
        }
    }
    
    private void validateAge(LocalDate dateOfBirth) {
        LocalDate today = LocalDate.now();
        int age = Period.between(dateOfBirth, today).getYears();
        
        if (age < MINIMUM_AGE) {
            throw new BusinessException(CustomerException.CUSTOMER_UNDERAGE,
                    Map.of(
                            "minimumAge", MINIMUM_AGE,
                            "actualAge", age
                    ));
        }
    }
    
    /**
     * Parse date string to LocalDate.
     */
    private LocalDate parseDate(String dateString) {
        try {
            return LocalDate.parse(dateString);
        } catch (Exception e) {
            throw new BusinessException(CustomerException.INVALID_CUSTOMER_DATA,
                    "Invalid date format. Use yyyy-MM-dd");
        }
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
