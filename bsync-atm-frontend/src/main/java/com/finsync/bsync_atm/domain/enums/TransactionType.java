package com.finsync.bsync_atm.domain.enums;

/**
 * Transaction types for cassette operations.
 * Maps to cassette_transaction.transaction_type ENUM in database.
 */
public enum TransactionType {
    /**
     * Cash dispensed to customer (withdrawal)
     */
    DISPENSE,

    /**
     * Cash accepted from customer (deposit)
     */
    ACCEPT,

    /**
     * Cash loaded by engineer (replenishment)
     */
    REPLENISH,

    /**
     * Manual correction by engineer
     */
    MANUAL_ADJUSTMENT
}
