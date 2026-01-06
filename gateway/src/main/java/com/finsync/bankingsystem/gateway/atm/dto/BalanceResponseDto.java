package com.finsync.bankingsystem.gateway.atm.dto;

import java.math.BigDecimal;

/**
 * Response DTO for balance inquiry.
 */
public record BalanceResponseDto(
        String accountNumber,
        String accountType,
        BigDecimal balance,
        BigDecimal holdAmount,
        BigDecimal availableBalance,
        String currency) {
}
