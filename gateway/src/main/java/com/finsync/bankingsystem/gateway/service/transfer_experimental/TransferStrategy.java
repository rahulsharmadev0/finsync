package com.finsync.bankingsystem.gateway.service.transfer_experimental;

import com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponse;

/**
 * Strategy interface for different transfer scenarios.
 * 
 * This interface defines the contract for executing fund transfers.
 * Implementations handle specific transfer types (internal vs external).
 */
public interface TransferStrategy {
    
    /**
     * Execute the transfer according to this strategy.
     * 
     * @param context Transfer execution context with all needed data
     * @return Transfer response with transaction ID and status
     */
    TransferResponse execute(TransferContext context);
    
    /**
     * Get the transfer type this strategy handles.
     */
    TransferType getTransferType();
    
    /**
     * Strategy identifier for logging and debugging.
     */
    default String getStrategyName() {
        return getTransferType().name();
    }
}
