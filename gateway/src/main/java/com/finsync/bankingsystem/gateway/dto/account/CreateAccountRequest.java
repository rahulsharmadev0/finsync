package com.finsync.bankingsystem.gateway.dto.account;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request DTO for creating a new account.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CreateAccountRequest {
    
    /**
     * Customer ID who will own this account.
     * Required field.
     */
    private String customerId;
    
    /**
     * Type of account to create.
     * Valid values: SAVINGS, CURRENT, FIXED_DEPOSIT
     */
    private String accountType;
    
    /**
     * Initial deposit amount.
     * Must be greater than or equal to minimum balance requirements.
     */
    private BigDecimal initialDeposit;
    
    /**
     * Branch ID where account is being opened.
     * Optional - defaults to customer's home branch.
     */
    private String branchId;
    
    /**
     * Currency code (ISO 4217).
     * Optional - defaults to INR.
     */
    private String currency;
    
    /**
     * Nominee details for the account.
     * Optional but recommended.
     */
    private NomineeDetails nomineeDetails;
    
    /**
     * Nested class for nominee information.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class NomineeDetails {
        
        private String name;
        private String relationship;
        private String dateOfBirth;
        private String contactNumber;
    }
}
