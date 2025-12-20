package com.finsync.bankingsystem.gateway.feature.customer.dto;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.finsync.bankingsystem.gateway.domain.entity.Customer.Gender;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for customer onboarding request.
 *
 * Contains personal, contact, address, and KYC details.
 * 
 * Fields:
 * - firstName, lastName: Required customer names.
 * - dateOfBirth: Required (format yyyy-MM-dd), must indicate age ≥ 18.
 * - gender: One of MALE, FEMALE, OTHER.
 * - email, phone: Required and must be unique.
 * - address: Nested address details.
 * - kycDocuments: Attached KYC verification documents.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CreateCustomerRequestDto {
    @NotBlank(message = "First name is required")
    @Pattern(regexp = "^[A-Za-z\\s]{2,50}$", message = "First name must be 2-50 alphabetic characters")
    private String firstName;
    
    @NotBlank(message = "Last name is required")
    @Pattern(regexp = "^[A-Za-z\\s]{2,50}$", message = "Last name must be 2-50 alphabetic characters")
    private String lastName;
    
    @NotNull(message = "Gender is required")
    private Gender gender;
    
    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;
    
    @NotBlank(message = "Phone is required")
    @Pattern(regexp = "^\\d{10}$", message = "Phone must be 10 digits")
    private String phone;
    
    @NotNull(message = "Date of birth is required")
    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;
    
    @Valid
    private AddressDetails address;
    
    @Valid
    private KycDocuments kycDocuments;

    

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AddressDetails {
        @NotBlank(message = "Street is required")
        private String street;
        
        @NotBlank(message = "City is required")
        private String city;
        
        @NotBlank(message = "State is required")
        private String state;
        
        @NotBlank(message = "Postal code is required")
        @Pattern(regexp = "^\\d{6}$", message = "Postal code must be 6 digits")
        private String postalCode;
        
        @NotBlank(message = "Country is required")
        private String country;
    }

    /**
     * Nested class for KYC documents.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class KycDocuments {
        private String documentType; // AADHAAR, PAN, PASSPORT, DRIVING_LICENSE, VOTER_ID
        private String documentNumber;
        private String documentFrontUrl; // S3/Cloud storage URL
        private String documentBackUrl;
        private String selfieUrl;
        private String addressProofUrl;
    }
}
