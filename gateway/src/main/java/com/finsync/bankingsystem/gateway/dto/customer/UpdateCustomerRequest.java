package com.finsync.bankingsystem.gateway.dto.customer;

import com.fasterxml.jackson.annotation.JsonInclude;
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
 * - address: Updated address details (street, city, state, postalCode, country).
 * - customerStatus: Status change (ACTIVE, INACTIVE, SUSPENDED).
 * - statusChangeReason: Reason for status change (required when changing status).
 * 
 * Note: CLOSED status requires admin approval and cannot be set via this API.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UpdateCustomerRequest {
    
    /**
     * Email address (if changing).
     */
    private String email;
    
    /**
     * Phone number (if changing).
     */
    private String phone;
    
    /**
     * Address details (if changing).
     */
    private AddressDetails address;
    
    /**
     * Customer status update.
     * Valid values: ACTIVE, INACTIVE, SUSPENDED
     * Note: CLOSED status requires admin approval.
     */
    private String customerStatus;
    
    /**
     * Reason for status change.
     * Required when changing status.
     */
    private String statusChangeReason;
    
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
}
