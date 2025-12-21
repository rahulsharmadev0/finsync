package com.finsync.bankingsystem.gateway.integration.pdf;

import com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto;
import com.finsync.bankingsystem.gateway.core.util.Loggable;
import com.finsync.reporting.dto.TransactionItemData;
import com.finsync.reporting.dto.TransactionStatementData;
import com.finsync.reporting.generator.PdfGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * PDF Client - Integration adapter for the doc-reporting-module.
 * 
 * Provides gateway-specific facade over PdfGenerator for banking documents.
 * Follows the same pattern as HsmClient and MailClient.
 * 
 * Features:
 * - DTO conversion from Gateway models to Reporting models
 * - Correlation ID generation for tracking
 * - Logging with @Loggable annotation
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PdfClient {

    private final PdfGenerator pdfGenerator;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy");
    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss");

    /**
     * Generate mini-statement PDF for account.
     * 
     * @param accountNumber Account number
     * @param accountHolder Account holder name
     * @param accountType   Account type (e.g., "SAVINGS", "CURRENT")
     * @param branch        Branch name
     * @param ifscCode      IFSC code
     * @param transactions  List of transactions
     * @param periodDays    Number of days covered (e.g., 30)
     * @return PDF as byte array
     */
    @Loggable
    public byte[] generateMiniStatementPdf(
            String accountNumber,
            String accountHolder,
            String accountType,
            String branch,
            String ifscCode,
            List<MiniStatementDto.TransactionItemDto> transactions,
            int periodDays) {

        String correlationId = UUID.randomUUID().toString();
        log.info("Generating mini-statement PDF for account: {}, period: {} days, correlationId: {}",
                maskAccountNumber(accountNumber), periodDays, correlationId);

        try {
            TransactionStatementData data = buildStatementData(
                    accountNumber, accountHolder, accountType, branch, ifscCode, transactions, periodDays);

            byte[] pdf = pdfGenerator.generateTransactionStatement(data, correlationId);

            log.info("Mini-statement PDF generated successfully: {} bytes, correlationId: {}",
                    pdf.length, correlationId);
            return pdf;

        } catch (Exception e) {
            log.error("Failed to generate mini-statement PDF for account: {}, correlationId: {}",
                    maskAccountNumber(accountNumber), correlationId, e);
            throw new RuntimeException("PDF generation failed", e);
        }
    }

    /**
     * Build TransactionStatementData from Gateway DTOs.
     */
    private TransactionStatementData buildStatementData(
            String accountNumber,
            String accountHolder,
            String accountType,
            String branch,
            String ifscCode,
            List<MiniStatementDto.TransactionItemDto> transactions,
            int periodDays) {

        LocalDate today = LocalDate.now();
        LocalDate periodStart = today.minusDays(periodDays);

        List<TransactionItemData> transactionItems = convertTransactions(transactions);

        return new TransactionStatementData(
                accountNumber,
                accountHolder,
                accountType,
                "FinSync Bank, India", // Address (could be from config)
                periodStart.format(DATE_FORMATTER),
                today.format(DATE_FORMATTER),
                branch,
                "FinSync Bank Branch", // Branch address
                "1800-XXX-XXXX", // Branch phone
                "support@finsync.com", // Branch email
                ifscCode,
                "INR",
                false, // Nominee registered
                LocalDateTime.now().format(DATETIME_FORMATTER),
                transactionItems);
    }

    /**
     * Convert Gateway transaction DTOs to Reporting transaction items.
     */
    private List<TransactionItemData> convertTransactions(
            List<MiniStatementDto.TransactionItemDto> transactions) {

        if (transactions == null || transactions.isEmpty()) {
            return new ArrayList<>();
        }

        List<TransactionItemData> items = new ArrayList<>();
        for (MiniStatementDto.TransactionItemDto txn : transactions) {
            TransactionItemData item = new TransactionItemData(
                    txn.getDate(),
                    txn.getNarration(),
                    txn.getReferenceNumber(),
                    txn.getTransactionType(),
                    txn.getAmount(),
                    txn.getBalance());
            items.add(item);
        }
        return items;
    }

    /**
     * Mask account number for logging (show last 4 digits).
     */
    private String maskAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.length() < 4) {
            return "****";
        }
        return "****" + accountNumber.substring(accountNumber.length() - 4);
    }
}
