package com.finsync.bankingsystem.gateway.dto.customer;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for customer registration/onboarding.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CreateCustomerRequest {
    
    /**
     * First name.
     * Required field.
     */
    private String firstName;
    
    /**
     * Last name.
     * Required field.
     */
    private String lastName;
    
    /**
     * Date of birth (format: yyyy-MM-dd).
     * Required - customer must be at least 18 years old.
     */
    private String dateOfBirth;
    
    /**
     * Gender.
     * Valid values: MALE, FEMALE, OTHER
     */
    private String gender;
    
    /**
     * Email address.
     * Required and must be unique.
     */
    private String email;
    
    /**
     * Phone number with country code.
     * Required and must be unique.
     */
    private String phone;
    
    /**
     * Address details.
     */
    private AddressDetails address;
    
    /**
     * KYC documents.
     */
    private KycDocuments kycDocuments;
    
    /**
     * Nested class for address information.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AddressDetails {
        private String street;
        private String city;
        private String state;
        private String postalCode;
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
