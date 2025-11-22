package com.finsync.bankingsystem.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Response DTO for balance inquiry.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BalanceResponseDto {
    private String accountNumber;
    private String accountType;
    private BigDecimal balance;
    private BigDecimal holdAmount;
    private BigDecimal availableBalance;
    private String currency;
}
