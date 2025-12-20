package com.finsync.reporting.generator;

import com.finsync.reporting.dto.AccountSummaryData;
import com.finsync.reporting.dto.TransactionStatementData;
import com.finsync.reporting.engine.DataBinder;
import com.finsync.reporting.engine.JasperEngine;
import com.finsync.reporting.exception.PdfGenerationException;
import com.finsync.reporting.template.TemplateRegistry;
import com.finsync.reporting.template.TemplateResolver;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JREmptyDataSource;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfGeneratorTest {

    private StubTemplateRegistry templateRegistry;
    private StubTemplateResolver templateResolver;
    private StubJasperEngine jasperEngine;
    private StubDataBinder dataBinder;
    private ExecutorService executorService;
    private PdfGenerator pdfGenerator;

    @BeforeEach
    void setUp() {
        templateRegistry = new StubTemplateRegistry();
        templateResolver = new StubTemplateResolver();
        jasperEngine = new StubJasperEngine();
        dataBinder = new StubDataBinder();
        executorService = Executors.newSingleThreadExecutor();

        pdfGenerator = new PdfGenerator(
                templateRegistry,
                templateResolver,
                jasperEngine,
                dataBinder,
                executorService);
    }

    @AfterEach
    void tearDown() {
        executorService.shutdownNow();
    }

    @Test
    void generateAccountSummary_Success() throws Exception {
        // Arrange
        String correlationId = "test-123";
        AccountSummaryData data = new AccountSummaryData(
                "123", "John Doe", "Savings", "Active", "Addr",
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "USD",
                "2023-01-01", null, "Main Branch", "IFSC", "BrAddr", "1234", "email",
                true, 1, "2023-12-21");

        // Act
        byte[] result = pdfGenerator.generateAccountSummary(data, correlationId);

        // Assert
        assertThat(result).as("Should return stubbed PDF bytes").isEqualTo(new byte[] { 1, 2, 3 });
        assertThat(jasperEngine.generateCalled).isTrue();
    }

    @Test
    void generateTransactionStatement_Success() throws Exception {
        // Arrange
        String correlationId = "test-456";
        TransactionStatementData data = new TransactionStatementData(
                "123", "John Doe", "Savings", "Addr", "2023-01", "2023-02",
                "Branch", "BrAddr", "1234", "email", "IFSC", "USD", true, "2023-12-21", Collections.emptyList());

        // Act
        byte[] result = pdfGenerator.generateTransactionStatement(data, correlationId);

        // Assert
        assertThat(result).as("Should return stubbed PDF bytes").isEqualTo(new byte[] { 1, 2, 3 });
        assertThat(jasperEngine.generateCalled).isTrue();
    }

    @Test
    void generateDocument_HandlesExceptionInExecution() {
        // Arrange
        String docType = "test_doc";
        String correlationId = "test-error";
        Object data = new Object();

        // Configure stub to fail
        jasperEngine.shouldFail = true;

        // Act & Assert
        assertThatThrownBy(() -> pdfGenerator.generateDocument(docType, null, data, correlationId))
                .isInstanceOf(PdfGenerationException.class);
    }

    // --- Manual Stubs ---

    static class StubTemplateRegistry extends TemplateRegistry {
        @Override
        public boolean exists(String documentType, String version) {
            return true;
        }

        @Override
        public JasperReport getTemplate(String documentType, String version) {
            // StubJasperEngine doesn't use the report object, so we can return null
            // to avoid complex checking of the JasperReport class/interface.
            return null;
        }

        @Override
        public void loadTemplate(String documentType, String version, String templatePath) {
            // no-op
        }
    }

    static class StubTemplateResolver extends TemplateResolver {
        @Override
        public String resolvePath(String documentType, String version) {
            return "stub/path";
        }

        @Override
        public String getDefaultVersion() {
            return "v1";
        }
    }

    static class StubJasperEngine extends JasperEngine {
        boolean generateCalled = false;
        boolean shouldFail = false;

        @Override
        public byte[] generatePdf(JasperReport jasperReport, Map<String, Object> parameters, JRDataSource dataSource)
                throws PdfGenerationException {
            if (shouldFail) {
                throw new PdfGenerationException("Stubbed failure", new RuntimeException());
            }
            generateCalled = true;
            return new byte[] { 1, 2, 3 };
        }
    }

    static class StubDataBinder extends DataBinder {
        @Override
        public Map<String, Object> prepareParameters(Object dto) {
            return Collections.emptyMap();
        }

        @Override
        public void validateRequiredFields(Object dto, String... requiredFields) {
            // no-op, always valid
        }

        @Override
        public JRBeanCollectionDataSource createDataSource(Collection<?> collection) {
            return new JRBeanCollectionDataSource(collection != null ? collection : Collections.emptyList());
        }
    }
}
