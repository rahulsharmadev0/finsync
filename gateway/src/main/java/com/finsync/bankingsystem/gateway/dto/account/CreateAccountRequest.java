package com.finsync.bankingsystem.gateway.dto.account;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request DTO for creating a new account.
 * 
 * Contains customer, account type, and initial deposit information.
 * 
 * Fields:
 * - customerId: Required - Customer who will own the account.
 * - accountType: Required - SAVINGS, CURRENT, or FIXED_DEPOSIT.
 * - initialDeposit: Required - Must meet minimum balance (₹1000 SAVINGS, ₹5000 CURRENT, ₹10000 FD).
 * - branchId: Optional - Branch where account is opened (defaults to customer's home branch).
 * - currency: Optional - Currency code (ISO 4217, defaults to INR).
 * - nomineeDetails: Optional - Nominee information (name, relationship, DOB, contact).
 * 
 * Business Rules:
 * - Customer must exist and be ACTIVE.
 * - Customer KYC must be APPROVED.
 * - Initial deposit must be >= minimum balance for account type.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CreateAccountRequest {
    
    private String customerId;
    
    private String accountType;
    
    private BigDecimal initialDeposit;
    
    private String ifscCode;
    
    private String currency;
    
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
