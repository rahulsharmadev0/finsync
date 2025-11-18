package com.finsync.bankingsystem.gateway.dto.customer;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.finsync.bankingsystem.gateway.domain.model.Customer.Gender;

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
public class CreateCustomerRequest {
    private String firstName;
    private String lastName;
    private Gender gender;
    private String email;
    private String phone;
    private LocalDate dateOfBirth;
    private AddressDetails address;
    private KycDocuments kycDocuments;

    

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
