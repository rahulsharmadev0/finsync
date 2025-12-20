package com.finsync.reporting.generator;

import com.finsync.reporting.dto.AccountSummaryData;
import com.finsync.reporting.dto.TransactionStatementData;
import com.finsync.reporting.engine.DataBinder;
import com.finsync.reporting.engine.JasperEngine;
import com.finsync.reporting.exception.InvalidDataException;
import com.finsync.reporting.exception.PdfGenerationException;
import com.finsync.reporting.template.TemplateRegistry;
import com.finsync.reporting.template.TemplateResolver;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JasperReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ExecutionException;

/**
 * Main PDF generator orchestrator.
 * This is the public API of the doc-reporting-module.
 */
public class PdfGenerator {

    private static final Logger log = LoggerFactory.getLogger(PdfGenerator.class);

    private final TemplateRegistry templateRegistry;
    private final TemplateResolver templateResolver;
    private final JasperEngine jasperEngine;
    private final DataBinder dataBinder;
    private final ExecutorService executorService;

    // Document type constants
    private static final String DOCTYPE_TRANSACTION_STATEMENT = "transaction_statement";
    private static final String DOCTYPE_ACCOUNT_SUMMARY = "account_summary";

    // Default thread pool size
    private static final int DEFAULT_POOL_SIZE = 10;

    /**
     * Constructor with all dependencies.
     */
    public PdfGenerator(
            TemplateRegistry templateRegistry,
            TemplateResolver templateResolver,
            JasperEngine jasperEngine,
            DataBinder dataBinder,
            ExecutorService executorService) {
        this.templateRegistry = templateRegistry;
        this.templateResolver = templateResolver;
        this.jasperEngine = jasperEngine;
        this.dataBinder = dataBinder;
        this.executorService = executorService;

        // Pre-load common templates
        initializeTemplates();
    }

    /**
     * Default constructor with default components.
     */
    public PdfGenerator() {
        this(
                new TemplateRegistry(),
                new TemplateResolver(),
                new JasperEngine(),
                new DataBinder(),
                Executors.newFixedThreadPool(DEFAULT_POOL_SIZE));
    }

    /**
     * Pre-load commonly used templates into cache.
     */
    private void initializeTemplates() {
        try {
            log.info("Initializing PDF generator and loading templates");

            // Load transaction statement template
            loadTemplateIfExists(DOCTYPE_TRANSACTION_STATEMENT, "v1");

            // Load account summary template
            loadTemplateIfExists(DOCTYPE_ACCOUNT_SUMMARY, "v1");

            log.info("Template initialization complete");

        } catch (Exception e) {
            log.warn("Some templates could not be loaded during initialization: {}", e.getMessage());
            // Don't fail initialization if templates are missing
            // They will be loaded on-demand when needed
        }
    }

    /**
     * Load template if it exists (doesn't throw exception if missing).
     */
    private void loadTemplateIfExists(String documentType, String version) {
        try {
            String templatePath = templateResolver.resolvePath(documentType, version);
            templateRegistry.loadTemplate(documentType, version, templatePath);
        } catch (Exception e) {
            log.debug("Template not available: {} v{}", documentType, version);
        }
    }

    /**
     * Generate Transaction Statement PDF.
     * 
     * @param data          Transaction statement data
     * @param correlationId Correlation ID for tracking
     * @return PDF as byte array
     * @throws PdfGenerationException if generation fails
     */
    public byte[] generateTransactionStatement(
            TransactionStatementData data,
            String correlationId) throws PdfGenerationException {

        log.info("[{}] Generating transaction statement PDF", correlationId);

        // Validate required fields
        validateTransactionStatementData(data);

        // Generate using generic method
        return generateDocument(
                DOCTYPE_TRANSACTION_STATEMENT,
                null, // Use default version
                data,
                correlationId);
    }

    /**
     * Generate Account Summary PDF.
     * 
     * @param data          Account summary data
     * @param correlationId Correlation ID for tracking
     * @return PDF as byte array
     * @throws PdfGenerationException if generation fails
     */
    public byte[] generateAccountSummary(
            AccountSummaryData data,
            String correlationId) throws PdfGenerationException {

        log.info("[{}] Generating account summary PDF", correlationId);

        // Validate required fields
        validateAccountSummaryData(data);

        // Generate using generic method
        return generateDocument(
                DOCTYPE_ACCOUNT_SUMMARY,
                null, // Use default version
                data,
                correlationId);
    }

    /**
     * Generic PDF generation for any document type.
     * 
     * @param documentType  Document type identifier
     * @param version       Template version (null for latest)
     * @param data          Data object
     * @param correlationId Correlation ID for tracking
     * @return PDF as byte array
     * @throws PdfGenerationException if generation fails
     */
    public byte[] generateDocument(
            String documentType,
            String version,
            Object data,
            String correlationId) throws PdfGenerationException {

        long startTime = System.currentTimeMillis();

        try {
            log.info("[{}] Submitting PDF generation task: type={}, version={}",
                    correlationId, documentType, version);

            // Submit task to thread pool
            Future<byte[]> future = executorService.submit(() -> {
                return executeGeneration(documentType, version, data, correlationId);
            });

            // Wait for result (Caller remains synchronous)
            byte[] result = future.get();

            long totalDuration = System.currentTimeMillis() - startTime;
            log.info("[{}] PDF generation request completed in {} ms", correlationId, totalDuration);

            return result;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PdfGenerationException("PDF generation interrupted", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof PdfGenerationException) {
                throw (PdfGenerationException) cause;
            }
            throw new PdfGenerationException("PDF generation failed: " + cause.getMessage(), cause);
        } catch (Exception e) {
            throw new PdfGenerationException("Unexpected error during PDF generation", e);
        }
    }

    /**
     * Internal method to execute the actual generation logic.
     * This runs inside the thread pool.
     */
    private byte[] executeGeneration(String documentType, String version, Object data, String correlationId)
            throws PdfGenerationException {
        long startTime = System.currentTimeMillis();
        try {
            log.debug("[{}] Starting PDF generation execution on thread: {}",
                    correlationId, Thread.currentThread().getName());

            // Resolve version
            String actualVersion = (version != null)
                    ? version
                    : templateResolver.getDefaultVersion();

            // Get or load template
            JasperReport jasperReport = getOrLoadTemplate(documentType, actualVersion);

            // Prepare parameters from data
            Map<String, Object> parameters = dataBinder.prepareParameters(data);

            // For transaction statement, we need to pass transactions as a data source
            JRDataSource dataSource = null;
            if (data instanceof TransactionStatementData statementData) {
                if (statementData.transactions() != null && !statementData.transactions().isEmpty()) {
                    dataSource = dataBinder.createDataSource(statementData.transactions());
                } else {
                    // Empty transactions list
                    dataSource = dataBinder.createDataSource(Collections.emptyList());
                }
            }

            // Generate PDF
            byte[] pdfBytes = jasperEngine.generatePdf(jasperReport, parameters, dataSource);

            long duration = System.currentTimeMillis() - startTime;
            log.debug("[{}] Inner generation logic completed in {} ms, size: {} bytes",
                    correlationId, duration, pdfBytes.length);

            return pdfBytes;

        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            log.error("[{}] Inner generation logic failed after {} ms: {}",
                    correlationId, duration, e.getMessage(), e);
            throw new PdfGenerationException(
                    String.format("Failed to generate %s PDF: %s", documentType, e.getMessage()), e);
        }
    }

    /**
     * Get template from cache or load it.
     */
    private JasperReport getOrLoadTemplate(String documentType, String version) {
        // Check cache first
        if (templateRegistry.exists(documentType, version)) {
            return templateRegistry.getTemplate(documentType, version);
        }

        // Not in cache, load it
        String templatePath = templateResolver.resolvePath(documentType, version);
        templateRegistry.loadTemplate(documentType, version, templatePath);

        return templateRegistry.getTemplate(documentType, version);
    }

    /**
     * Validate transaction statement data.
     */
    private void validateTransactionStatementData(TransactionStatementData data) {
        if (data == null) {
            throw new InvalidDataException("Transaction statement data cannot be null");
        }

        dataBinder.validateRequiredFields(data,
                "accountNumber",
                "accountHolderName",
                "periodFrom",
                "periodTo");

        if (data.transactions() == null) {
            throw new InvalidDataException("Transactions list cannot be null (use empty list for no transactions)");
        }
    }

    /**
     * Validate account summary data.
     */
    private void validateAccountSummaryData(AccountSummaryData data) {
        if (data == null) {
            throw new InvalidDataException("Account summary data cannot be null");
        }

        dataBinder.validateRequiredFields(data,
                "accountNumber",
                "accountHolderName",
                "accountType");
    }
}
