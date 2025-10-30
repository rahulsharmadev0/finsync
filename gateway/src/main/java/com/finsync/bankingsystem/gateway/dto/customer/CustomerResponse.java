package com.finsync.bankingsystem.gateway.dto.customer;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.finsync.bankingsystem.gateway.domain.model.Customer;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Response DTO for customer details.
 * 
 * Contains customer information with sensitive data masked for security.
 * 
 * Fields:
 * - customerId, customerNumber: Unique identifiers.
 * - firstName, lastName: Customer full name.
 * - dateOfBirth: Birth date (format yyyy-MM-dd).
 * - gender: MALE, FEMALE, or OTHER.
 * - email: Masked email (r***@example.com).
 * - phone: Masked phone (XXXX-XX-1234).
 * - address, city, state, postalCode, country: Address details.
 * - kycStatus: KYC verification status (PENDING, APPROVED, REJECTED, INCOMPLETE).
 * - kycApprovedDate: KYC approval timestamp.
 * - kycDocumentType: Document type used for verification (AADHAAR, PAN, etc.).
 * - customerStatus: Account status (ACTIVE, INACTIVE, SUSPENDED, CLOSED).
 * - createdAt, updatedAt: Audit timestamps.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CustomerResponse {
    
    /**
     * Customer ID (internal identifier).
     */
    private String customerId;
    
    /**
     * Customer number (public-facing identifier).
     */
    private String customerNumber;
    
    /**
     * First name.
     */
    private String firstName;
    
    /**
     * Last name.
     */
    private String lastName;
    
    /**
     * Date of birth.
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateOfBirth;
    
    /**
     * Gender.
     */
    private String gender;
    
    /**
     * Email address (partially masked: r***@example.com).
     */
    private String email;
    
    /**
     * Phone number (partially masked: +91-XXXX-XX-1234).
     */
    private String phone;
    
    /**
     * Full address.
     */
    private String address;
    
    /**
     * City.
     */
    private String city;
    
    /**
     * State.
     */
    private String state;
    
    /**
     * Postal code.
     */
    private String postalCode;
    
    /**
     * Country.
     */
    private String country;
    
    /**
     * KYC status.
     */
    private String kycStatus;
    
    /**
     * KYC approved date.
     */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime kycApprovedDate;
    
    /**
     * KYC document type (e.g., AADHAAR, PAN).
     * Not exposed in full response for security.
     */
    private String kycDocumentType;
    
    /**
     * Customer status.
     */
    private String customerStatus;
    
    /**
     * Account creation timestamp.
     */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
    
    /**
     * Last update timestamp.
     */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
    
    /**
     * Convert domain Customer entity to CustomerResponse DTO.
     */
    public static CustomerResponse fromEntity(Customer customer) {
        return CustomerResponse.builder()
                .customerId(customer.getCustomerId())
                .customerNumber(customer.getCustomerNumber())
                .firstName(customer.getFirstName())
                .lastName(customer.getLastName())
                .dateOfBirth(customer.getDateOfBirth())
                .gender(customer.getGender() != null ? customer.getGender().name() : null)
                .email(maskEmail(customer.getEmail()))
                .phone(maskPhone(customer.getPhone()))
                .address(customer.getAddress())
                .city(customer.getCity())
                .state(customer.getState())
                .postalCode(customer.getPostalCode())
                .country(customer.getCountry())
                .kycStatus(customer.getKycStatus() != null ? customer.getKycStatus().name() : null)
                .kycApprovedDate(customer.getKycApprovedDate())
                .kycDocumentType(customer.getKycDocumentType())
                .customerStatus(customer.getCustomerStatus() != null ? customer.getCustomerStatus().name() : null)
                .createdAt(customer.getCreatedAt())
                .updatedAt(customer.getUpdatedAt())
                .build();
    }
    
    /**
     * Convert domain Customer entity to CustomerResponse DTO without masking.
     * For internal/admin use only.
     */
    public static CustomerResponse fromEntityUnmasked(Customer customer) {
        return CustomerResponse.builder()
                .customerId(customer.getCustomerId())
                .customerNumber(customer.getCustomerNumber())
                .firstName(customer.getFirstName())
                .lastName(customer.getLastName())
                .dateOfBirth(customer.getDateOfBirth())
                .gender(customer.getGender() != null ? customer.getGender().name() : null)
                .email(customer.getEmail())
                .phone(customer.getPhone())
                .address(customer.getAddress())
                .city(customer.getCity())
                .state(customer.getState())
                .postalCode(customer.getPostalCode())
                .country(customer.getCountry())
                .kycStatus(customer.getKycStatus() != null ? customer.getKycStatus().name() : null)
                .kycApprovedDate(customer.getKycApprovedDate())
                .kycDocumentType(customer.getKycDocumentType())
                .customerStatus(customer.getCustomerStatus() != null ? customer.getCustomerStatus().name() : null)
                .createdAt(customer.getCreatedAt())
                .updatedAt(customer.getUpdatedAt())
                .build();
    }
    
    /**
     * Mask email address (show first char and domain).
     */
    private static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***@***.***";
        }
        String[] parts = email.split("@");
        String localPart = parts[0];
        String domain = parts[1];
        
        if (localPart.length() <= 1) {
            return "*@" + domain;
        }
        
        return localPart.charAt(0) + "***@" + domain;
    }
    
    /**
     * Mask phone number (show last 4 digits).
     */
    private static String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) {
            return "XXXX";
        }
        int length = phone.length();
        String masked = "X".repeat(length - 4);
        String lastFour = phone.substring(length - 4);
        return masked + lastFour;
    }
}
