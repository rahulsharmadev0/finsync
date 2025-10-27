package com.finsync.bankingsystem.gateway.dto.account;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for updating account details.
 * Only non-null fields will be updated.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UpdateAccountRequest {
    
    /**
     * Branch ID to transfer the account to.
     * Optional - only if changing branch.
     */
    private String branchId;
    
    /**
     * Update account status.
     * Valid values: ACTIVE, INACTIVE, FROZEN
     * Note: CLOSED status must use the close endpoint.
     */
    private String accountStatus;
    
    /**
     * Reason for status change.
     * Required when changing status to FROZEN or INACTIVE.
     */
    private String statusChangeReason;
    
    /**
     * Additional remarks for the update.
     */
    private String remarks;
}
