package com.finsync.bankingsystem.gateway.dto.account;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for updating account details.
 * 
 * Supports partial updates (only non-null fields are updated).
 * 
 * Fields:
 * - branchId: Transfer account to different branch.
 * - accountStatus: Change status (ACTIVE, INACTIVE, FROZEN).
 * - statusChangeReason: Required when changing to FROZEN or INACTIVE.
 * - remarks: Additional notes for the update.
 * 
 * Note: Use the close endpoint (/accounts/{id}/close) to CLOSE an account.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UpdateAccountRequest {
    
    private String branchId;
    
    private String accountStatus;
    
    private String statusChangeReason;
    
    private String remarks;
}
