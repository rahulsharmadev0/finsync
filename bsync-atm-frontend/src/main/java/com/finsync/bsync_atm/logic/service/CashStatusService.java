package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.domain.dao.CashInventoryDao;
import com.finsync.bsync_atm.domain.dao.CassetteDao;
import com.finsync.bsync_atm.domain.model.AtmCassette;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import lombok.Data;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for retrieving cash status information for the engineer dashboard.
 * Provides summary and breakdown views of ATM cash inventory.
 */
@Slf4j
public class CashStatusService {

    private CashInventoryDao cashInventoryDao;
    private CassetteDao cassetteDao;

    /** No-arg constructor for Spring XML bean instantiation */
    public CashStatusService() {
    }

    public void setCashInventoryDao(CashInventoryDao cashInventoryDao) {
        this.cashInventoryDao = cashInventoryDao;
    }

    public void setCassetteDao(CassetteDao cassetteDao) {
        this.cassetteDao = cassetteDao;
    }

    /**
     * Get cash status summary for an ATM.
     * Used for the main cash status panel.
     */
    public CashStatusSummary getCashStatusSummary(String atmId) {
        log.debug("Loading cash status summary for ATM: {}", atmId);

        List<AtmCassette> cassettes = cassetteDao.findActiveByAtmId(atmId);

        if (cassettes.isEmpty()) {
            log.warn("No active cassettes found for ATM: {}", atmId);
            return CashStatusSummary.builder()
                    .currentBalance(BigDecimal.ZERO)
                    .totalCapacity(BigDecimal.ZERO)
                    .fillPercentage(0.0)
                    .formattedBalance("₹0")
                    .formattedCapacity("₹0")
                    .formattedPercentage("0%")
                    .build();
        }

        // Calculate totals
        long totalCash = 0;
        long totalCapacity = 0;

        for (AtmCassette cassette : cassettes) {
            int denomination = cassette.getDenomination();
            int noteCount = cassette.getNoteCount();
            int maxCapacity = cassette.getMaxCapacity();

            totalCash += (long) denomination * noteCount;
            totalCapacity += (long) denomination * maxCapacity;
        }

        double fillPercentage = totalCapacity > 0 
                ? (double) totalCash / totalCapacity * 100 
                : 0.0;

        return CashStatusSummary.builder()
                .currentBalance(BigDecimal.valueOf(totalCash))
                .totalCapacity(BigDecimal.valueOf(totalCapacity))
                .fillPercentage(fillPercentage)
                .formattedBalance("₹" + FormatUtil.formatAmount(totalCash))
                .formattedCapacity("₹" + FormatUtil.formatAmount(totalCapacity))
                .formattedPercentage(String.format("%.1f%%", fillPercentage))
                .build();
    }

    /**
     * Get detailed cash breakdown by denomination.
     * Used for the flip/breakdown view.
     */
    public CashBreakdown getCashBreakdown(String atmId) {
        log.debug("Loading cash breakdown for ATM: {}", atmId);

        List<AtmCassette> cassettes = cassetteDao.findActiveByAtmId(atmId);
        List<DenominationRow> rows = new ArrayList<>();
        long totalAmount = 0;

        // Sort by denomination descending (₹2000 first)
        cassettes.sort((a, b) -> Integer.compare(b.getDenomination(), a.getDenomination()));

        for (AtmCassette cassette : cassettes) {
            int denomination = cassette.getDenomination();
            int noteCount = cassette.getNoteCount();
            int maxCapacity = cassette.getMaxCapacity();
            long amount = (long) denomination * noteCount;
            totalAmount += amount;

            DenominationRow row = DenominationRow.builder()
                    .denomination(denomination)
                    .denominationLabel("₹" + FormatUtil.formatAmount(denomination) + " Notes")
                    .noteCount(noteCount)
                    .maxCapacity(maxCapacity)
                    .countDisplay(noteCount + "/" + maxCapacity)
                    .amount(BigDecimal.valueOf(amount))
                    .formattedAmount("₹" + FormatUtil.formatAmount(amount))
                    .isLow(noteCount < cassette.getMinThreshold())
                    .build();

            rows.add(row);
        }

        return CashBreakdown.builder()
                .denominationRows(rows)
                .totalAmount(BigDecimal.valueOf(totalAmount))
                .formattedTotal("₹" + FormatUtil.formatAmount(totalAmount))
                .build();
    }

    // ========== DTOs ==========

    @Data
    @Builder
    public static class CashStatusSummary {
        private BigDecimal currentBalance;
        private BigDecimal totalCapacity;
        private double fillPercentage;
        private String formattedBalance;
        private String formattedCapacity;
        private String formattedPercentage;
    }

    @Data
    @Builder
    public static class CashBreakdown {
        private List<DenominationRow> denominationRows;
        private BigDecimal totalAmount;
        private String formattedTotal;
    }

    @Data
    @Builder
    public static class DenominationRow {
        private int denomination;
        private String denominationLabel;
        private int noteCount;
        private int maxCapacity;
        private String countDisplay;
        private BigDecimal amount;
        private String formattedAmount;
        private boolean isLow;
    }
}
