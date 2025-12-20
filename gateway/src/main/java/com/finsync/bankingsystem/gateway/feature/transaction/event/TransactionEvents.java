package com.finsync.bankingsystem.gateway.feature.transaction.event;

public class TransactionEvents {

    public record TransactionInitiated(String txnId) {
    }

    public record TransactionApproved(String txnId) {
    }

    public record TransactionFailed(String txnId, String reason) {
    }
}
