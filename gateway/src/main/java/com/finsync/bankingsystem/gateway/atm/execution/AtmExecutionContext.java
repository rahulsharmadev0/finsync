package com.finsync.bankingsystem.gateway.atm.execution;

import com.finsync.bankingsystem.gateway.core.executor.BaseExecutionContext;
import com.finsync.bankingsystem.gateway.domain.entity.AtmSession;
import com.finsync.bankingsystem.gateway.domain.entity.IfscCode;
import com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto;
import com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * ATM-specific execution context extending the generic BaseExecutionContext.
 * 
 * <p>
 * Provides ATM-specific typed fields for compile-time safety.
 * </p>
 */
@Getter
@Setter
public class AtmExecutionContext extends BaseExecutionContext {

    private final String atmId;

    // ========== TYPED INPUT FIELDS ==========
    private String sessionToken;
    private String accountId;
    private BigDecimal amount;
    private String encryptedPin;
    private String recipientAccountNumber;
    private IfscCode recipientIfsc;
    private AtmSession session;
    private String transactionType;
    private Integer daysAgo;

    // ========== TYPED OUTPUT FIELDS ==========
    private TransactionResponseDto transactionResponse;
    private BalanceResponseDto balanceResponse;
    private String networkTxnId;

    public AtmExecutionContext(String txnId, String idempotencyKey, String atmId) {
        super(txnId, idempotencyKey);
        this.atmId = atmId;
    }

    public static AtmExecutionContext of(String txnId, String idempotencyKey, String atmId) {
        return new AtmExecutionContext(txnId, idempotencyKey, atmId);
    }

    public String getAtmId() {
        return atmId;
    }

    // Legacy method compatibility
    public String atmId() {
        return atmId;
    }

    // Legacy method compatibility
    public String txnId() {
        return getExecutionId();
    }

    // Legacy method compatibility
    public String idempotencyKey() {
        return getIdempotencyKey();
    }

    public boolean isExternal() {
        return Boolean.TRUE.equals(session.getIsExternalCard());
    }

    // Legacy method compatibility - delegates to parent
    public void putData(String key, Object value) {
        store(key, value);
    }

    // Legacy method compatibility - delegates to parent
    public <T> T getData(String key) {
        return get(key);
    }

    // Legacy method compatibility
    public void response(Object response) {
        setResponse(response);
    }

    // Legacy method compatibility
    public <T> T response() {
        return getResponse();
    }

    // ========== REQUIRED FIELD ACCESSORS ==========

    public String requireAccountId() {
        if (accountId == null) {
            throw new IllegalStateException("accountId not set in context");
        }
        return accountId;
    }

    public BigDecimal requireAmount() {
        if (amount == null) {
            throw new IllegalStateException("amount not set in context");
        }
        return amount;
    }

    public String requireCardNumber() {
        if (session.getCardNumber() == null) {
            throw new IllegalStateException("cardNumber not set in context");
        }
        return session.getCardNumber();
    }

    /**
     * Resolves the transaction ID from various sources in priority order:
     * 1. networkTxnId (from external calls)
     * 2. transactionResponse.transactionId (from internal processing)
     * 3. executionId (fallback)
     */
    public String resolveTransactionId() {
        if (networkTxnId != null) {
            return networkTxnId;
        }
        if (transactionResponse != null && transactionResponse.getTransactionId() != null) {
            return transactionResponse.getTransactionId();
        }
        return getExecutionId();
    }

    /**
     * Resolves balance after transaction from transactionResponse.
     */
    public BigDecimal resolveBalanceAfter() {
        if (transactionResponse != null) {
            return transactionResponse.getSenderBalanceAfter();
        }
        return null;
    }
}
