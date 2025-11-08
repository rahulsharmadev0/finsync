package com.finsync.bankingsystem.cardnetwork.model;

/**
 * Transaction status enumeration
 */
public enum TransactionStatus {
    PENDING,
    SUCCESS,
    FAILED,
    REVERSED,
    TIMEOUT,
    DECLINED
}
