package com.finsync.bankingsystem.gateway.feature.account.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.finsync.bankingsystem.gateway.core.validation.Valids;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for updating an account.
 * 
 * All fields are optional - only provided fields will be updated.
 * 
 * Fields:
 * - accountStatus: Change account status (ACTIVE, INACTIVE, FROZEN, CLOSED).
 * - ifscCode: Transfer account to different branch using IFSC code.
 * - currency: Update currency (rarely used, usually set at creation).
 * 
 * Business Rules:
 * - Account must exist.
 * - Cannot activate CLOSED account.
 * - Status transitions must follow business rules (e.g., FROZEN → ACTIVE requires approval).
 * - IFSC code must be valid if provided.
 * 
 * Validation:
 * - Account status must be valid enum if provided.
 * - IFSC code validated by IfscCode.isValid() if provided.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UpdateAccountRequestDto {
    
    @Valids.Ifsc
    private String ifscCode;
    
    @Pattern(regexp = "ACTIVE|INACTIVE|FROZEN|CLOSED", message = "Account status must be ACTIVE, INACTIVE, FROZEN, or CLOSED")
    private String accountStatus;
    
    private String statusChangeReason;
    
    private String remarks;
}
