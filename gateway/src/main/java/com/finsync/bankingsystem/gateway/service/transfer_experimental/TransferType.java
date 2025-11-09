package com.finsync.bankingsystem.gateway.service.transfer_experimental;

/**
 * Enum representing different types of fund transfers.
 * 
 * Simplified to 2 strategies based on actual usage patterns:
 * - INTERNAL: Same-bank transfers (80-90% of traffic)
 * - EXTERNAL: Inter-bank transfers via Card Network (10-20% of traffic)
 */
public enum TransferType {
    /**
     * Internal transfer where both sender and receiver are in our bank.
     * This is the most common scenario and doesn't require Card Network.
     */
    INTERNAL,
    
    /**
     * External transfer via Card Network.
     * Covers all inter-bank scenarios (sender, receiver, or facilitation).
     */
    EXTERNAL
}
