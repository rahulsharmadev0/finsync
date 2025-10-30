package com.finsync.bankingsystem.gateway.dto.account;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for closing an account.
 * 
 * Contains closure reason and balance transfer information.
 * 
 * Fields:
 * - reason: Required - Reason for account closure.
 * - remarks: Optional - Additional notes.
 * - transferToAccountId: Required if balance > 0 - Target account for balance transfer.
 * - customerAcknowledgement: Required - Confirmation that customer approves closure.
 * 
 * Business Rules:
 * - Account must not have pending transactions.
 * - If balance > 0, must specify transferToAccountId.
 * - Customer acknowledgement required.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CloseAccountRequest {
    
    private String reason;
    
    private String remarks;
    
    private String transferToAccountId;
    
    private Boolean customerAcknowledgement;
}
