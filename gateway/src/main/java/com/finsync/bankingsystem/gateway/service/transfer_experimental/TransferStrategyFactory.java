package com.finsync.bankingsystem.gateway.service.transfer_experimental;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Factory for selecting the appropriate transfer strategy.
 * 
 * This factory uses a simple rule:
 * - If both sender AND receiver are in our bank → INTERNAL strategy
 * - Otherwise → EXTERNAL strategy (Card Network handles it)
 */
@Component
@RequiredArgsConstructor
public class TransferStrategyFactory {
    
    private final InternalTransferStrategy internalStrategy;
    private final ExternalTransferStrategy externalStrategy;
    
    /**
     * Select appropriate strategy based on transfer context.
     * 
     * Decision Logic:
     * - Both parties in our bank? → Internal (80-90% of cases)
     * - Any external party? → External via Card Network (10-20% of cases)
     * 
     * @param context Transfer context with resolved accounts
     * @return Appropriate strategy for this transfer
     */
    public TransferStrategy selectStrategy(TransferContext context) {
        if (context.isInternal()) {
            return internalStrategy;
        } else {
            return externalStrategy;
        }
    }
}
