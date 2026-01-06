package com.finsync.bankingsystem.gateway.feature.account.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.finsync.bankingsystem.gateway.core.validation.Valids;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
public class CreateAccountRequestDto {
    
    @NotBlank(message = "Customer ID is required")
    private String customerId;
    
    @NotBlank(message = "Account type is required")
    @Pattern(regexp = "SAVINGS|CURRENT|FIXED_DEPOSIT", message = "Account type must be SAVINGS, CURRENT, or FIXED_DEPOSIT")
    private String accountType;
    
    @NotNull(message = "Initial deposit is required")
    @DecimalMin(value = "0.01", message = "Initial deposit must be greater than zero")
    private BigDecimal initialDeposit;
    
    @Valids.Ifsc
    private String ifscCode;
    
    @Pattern(regexp = "[A-Z]{3}", message = "Currency must be a valid 3-letter ISO code")
    private String currency;
    
    @Valid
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
        
        @NotBlank(message = "Nominee name is required")
        @Pattern(regexp = "^[a-zA-Z\\s]{2,100}$", message = "Nominee name must be 2-100 alphabetic characters")
        private String name;
        
        @NotBlank(message = "Relationship is required")
        private String relationship;
        
        @NotBlank(message = "Date of birth is required")
        @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$", message = "Date of birth must be in YYYY-MM-DD format")
        private String dateOfBirth;
        
        @Pattern(regexp = "^\\d{10}$", message = "Contact number must be 10 digits")
        private String contactNumber;
    }
}
