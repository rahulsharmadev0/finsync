package com.finsync.bankingsystem.gateway.feature.customer.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for updating customer information.
 * 
 * Supports partial updates (only non-null fields are updated).
 * 
 * Fields:
 * - email: New email address (must be unique).
 * - phone: New phone number (must be unique).
 * - address: Updated address details (street, city, state, postalCode,
 * country).
 * - customerStatus: Status change (ACTIVE, INACTIVE, SUSPENDED).
 * - statusChangeReason: Reason for status change (required when changing
 * status).
 * 
 * Note: CLOSED status requires admin approval and cannot be set via this API.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UpdateCustomerRequestDto {
    @Email(message = "Invalid email format")
    private String email;
    
    @Pattern(regexp = "^\\d{10}$", message = "Phone must be 10 digits")
    private String phone;
    
    @Valid
    private AddressDetails address;
    
    @Pattern(regexp = "^(ACTIVE|SUSPENDED|CLOSED)$", message = "Invalid customer status")
    private String customerStatus;
    
    private String statusChangeReason;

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
}
