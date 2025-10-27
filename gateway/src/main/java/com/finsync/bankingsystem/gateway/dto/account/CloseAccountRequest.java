package com.finsync.bankingsystem.gateway.dto.account;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for closing an account.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CloseAccountRequest {
    
    /**
     * Reason for closing the account.
     * Required field.
     */
    private String reason;
    
    /**
     * Additional remarks or notes.
     */
    private String remarks;
    
    /**
     * Transfer remaining balance to this account ID.
     * Required if account has remaining balance.
     */
    private String transferToAccountId;
    
    /**
     * Confirmation that customer acknowledges account closure.
     */
    private Boolean customerAcknowledgement;
}
