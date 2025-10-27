package com.finsync.bankingsystem.gateway.dto.customer;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for updating customer information.
 * Only non-null fields will be updated.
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
