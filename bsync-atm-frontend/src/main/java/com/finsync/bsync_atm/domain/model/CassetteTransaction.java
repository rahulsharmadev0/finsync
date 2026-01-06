package com.finsync.bsync_atm.domain.model;

import com.finsync.bsync_atm.domain.enums.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Immutable audit log of cassette-level cash movements.
 * Maps to cassette_transaction table.
 * 
 * Records all dispense, accept, replenish, and manual adjustment operations.
 * Maintains before/after note counts for full traceability.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CassetteTransaction {

    /**
     * Unique transaction ID
     */
    private Long id;

    /**
     * ATM identifier
     */
    private String atmId;

    /**
     * Cassette ID this transaction affects
     */
    private Long cassetteId;

    /**
     * Note denomination
     */
    private Integer denomination;

    /**
     * Type of transaction (DISPENSE, ACCEPT, REPLENISH, MANUAL_ADJUSTMENT)
     */
    private TransactionType transactionType;

    /**
     * Number of notes in this transaction
     */
    private Integer noteCount;

    /**
     * Note count before transaction
     */
    private Integer previousCount;

    /**
     * Note count after transaction
     */
    private Integer newCount;

    /**
     * Reference ID linking to Gateway transaction (for dispense/accept)
     */
    private String referenceId;

    /**
     * Engineer ID (for replenish/manual adjustment)
     */
    private String engineerId;

    /**
     * Reason for transaction (e.g., "Low cash alert", "Manual correction")
     */
    private String reason;

    /**
     * Transaction timestamp (immutable)
     */
    private LocalDateTime createdAt;
}
