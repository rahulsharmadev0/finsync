package com.finsync.reporting.generator;

import com.finsync.reporting.dto.TransactionItemData;
import com.finsync.reporting.dto.TransactionStatementData;
import com.finsync.reporting.engine.DataBinder;
import com.finsync.reporting.engine.JasperEngine;
import com.finsync.reporting.template.TemplateRegistry;
import com.finsync.reporting.template.TemplateResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

class PdfGenerationIntegrationTest {

    private PdfGenerator pdfGenerator;
    private ExecutorService executorService;

    @BeforeEach
    void setUp() {
        // Use REAL components
        TemplateRegistry registry = new TemplateRegistry();
        TemplateResolver resolver = new TemplateResolver();
        JasperEngine engine = new JasperEngine();
        DataBinder binder = new DataBinder();
        executorService = Executors.newFixedThreadPool(2);

        pdfGenerator = new PdfGenerator(registry, resolver, engine, binder, executorService);
    }

    @AfterEach
    void tearDown() {
        if (executorService != null) {
            executorService.shutdownNow();
        }
    }

    @Test
    void generateAndSaveTransactionStatementPdf() throws Exception {
        // 1. Create Sample Data matching the JRXML
        List<TransactionItemData> transactions = Arrays.asList(
                new TransactionItemData("2023-10-01", "Opening Balance", "REF001", "CREDIT", new BigDecimal("5000.00"),
                        new BigDecimal("5000.00")),
                new TransactionItemData("2023-10-05", "ATM Withdrawal", "TXN1002", "DEBIT", new BigDecimal("2000.00"),
                        new BigDecimal("3000.00")),
                new TransactionItemData("2023-10-10", "Salary Credit", "SAL_OCT", "CREDIT", new BigDecimal("10000.00"),
                        new BigDecimal("13000.00")),
                new TransactionItemData("2023-10-15", "Online Purchase", "AMZN123", "DEBIT", new BigDecimal("1500.50"),
                        new BigDecimal("11499.50")));

        TransactionStatementData data = new TransactionStatementData(
                "1234567890", // accountNumber
                "Rahul Sharma", // accountHolderName
                "Savings Account", // accountType
                "123, Tech Park, City", // address
                "2023-10-01", // periodFrom
                "2023-10-31", // periodTo
                "Downtown Branch", // branchName
                "456, Market St", // branchAddress
                "+1-555-0199", // branchPhone
                "branch@finsync.com", // branchEmail
                "FINS0001234", // ifscCode
                "USD", // currency
                true, // nomineeRegistered
                "2023-12-21", // generatedDate
                transactions // transactions
        );

        // 2. Generate PDF
        String correlationId = "sample-gen-001";
        System.out.println("Generating PDF...");
        byte[] pdfBytes = pdfGenerator.generateTransactionStatement(data, correlationId);

        assertThat(pdfBytes).isNotNull().isNotEmpty();

        // 3. Save to file
        File outputFile = new File("target/transaction_statement_sample.pdf");
        // Ensure target directory exists
        outputFile.getParentFile().mkdirs();

        try (FileOutputStream fos = new FileOutputStream(outputFile)) {
            fos.write(pdfBytes);
        }

        System.out.println("PDF generated successfully at: " + outputFile.getAbsolutePath());
        assertThat(outputFile).exists().isNotEmpty();
    }

    @Test
    void generateLargeTransactionStatementPdf() throws Exception {
        // 1. Generate 100 random transactions
        List<TransactionItemData> transactions = new java.util.ArrayList<>();
        BigDecimal balance = new BigDecimal("50000.00");

        for (int i = 1; i <= 100; i++) {
            boolean isCredit = Math.random() > 0.5;
            BigDecimal amount = new BigDecimal(String.format("%.2f", Math.random() * 1000));

            if (isCredit) {
                balance = balance.add(amount);
            } else {
                balance = balance.subtract(amount);
            }

            transactions.add(new TransactionItemData(
                    "2023-10-" + String.format("%02d", (i % 30) + 1),
                    "Random Transaction " + i,
                    "REF" + String.format("%04d", i),
                    isCredit ? "CREDIT" : "DEBIT",
                    amount,
                    balance));
        }

        TransactionStatementData data = new TransactionStatementData(
                "1234567890",
                "Rahul Sharma (Large)",
                "Savings Account",
                "123, Tech Park, City",
                "2023-10-01",
                "2023-12-31",
                "Downtown Branch",
                "456, Market St",
                "+1-555-0199",
                "branch@finsync.com",
                "FINS0001234",
                "USD",
                true,
                "2023-12-21",
                transactions);

        // 2. Generate PDF
        String correlationId = "large-sample-001";
        System.out.println("Generating Large PDF...");
        byte[] pdfBytes = pdfGenerator.generateTransactionStatement(data, correlationId);

        assertThat(pdfBytes).isNotNull().isNotEmpty();

        // 3. Save to file
        File outputFile = new File("target/transaction_statement_large.pdf");
        outputFile.getParentFile().mkdirs();

        try (FileOutputStream fos = new FileOutputStream(outputFile)) {
            fos.write(pdfBytes);
        }

        System.out.println("Large PDF generated successfully at: " + outputFile.getAbsolutePath());
        assertThat(outputFile).exists().isNotEmpty();
    }
}
