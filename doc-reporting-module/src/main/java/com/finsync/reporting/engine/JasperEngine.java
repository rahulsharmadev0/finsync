package com.finsync.reporting.engine;

import com.finsync.reporting.exception.PdfGenerationException;
import net.sf.jasperreports.engine.*;
import net.sf.jasperreports.engine.export.JRPdfExporter;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleOutputStreamExporterOutput;
import net.sf.jasperreports.export.SimplePdfExporterConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.util.Map;

/**
 * Core PDF rendering engine using JasperReports.
 * Handles the actual PDF generation from templates and data.
 */
public class JasperEngine {

    private static final Logger log = LoggerFactory.getLogger(JasperEngine.class);

    /**
     * Generate PDF from a Jasper template and data.
     * 
     * @param jasperReport Compiled Jasper report template
     * @param parameters   Parameters map for the report
     * @param dataSource   Data source for the report
     * @return PDF as byte array
     * @throws PdfGenerationException if PDF generation fails
     */
    public byte[] generatePdf(
            JasperReport jasperReport,
            Map<String, Object> parameters,
            JRDataSource dataSource) throws PdfGenerationException {

        try {
            log.debug("Starting PDF generation");

            // Step 1: Fill the report with data
            JasperPrint jasperPrint = fillReport(jasperReport, parameters, dataSource);

            // Step 2: Export to PDF
            byte[] pdfBytes = exportToPdf(jasperPrint);

            log.info("PDF generated successfully, size: {} bytes", pdfBytes.length);

            return pdfBytes;

        } catch (JRException e) {
            log.error("PDF generation failed", e);
            throw new PdfGenerationException("Failed to generate PDF", e);
        }
    }

    /**
     * Fill the Jasper report with data.
     * 
     * @param jasperReport Compiled report
     * @param parameters   Parameters
     * @param dataSource   Data source
     * @return Filled JasperPrint object
     * @throws JRException if filling fails
     */
    private JasperPrint fillReport(
            JasperReport jasperReport,
            Map<String, Object> parameters,
            JRDataSource dataSource) throws JRException {

        log.debug("Filling report with data");

        // If no data source provided, use empty one
        JRDataSource actualDataSource = (dataSource != null)
                ? dataSource
                : new JREmptyDataSource();

        // Fill report
        JasperPrint jasperPrint = JasperFillManager.fillReport(
                jasperReport,
                parameters,
                actualDataSource);

        log.debug("Report filled successfully, pages: {}", jasperPrint.getPages().size());

        return jasperPrint;
    }

    /**
     * Export JasperPrint to PDF bytes.
     * 
     * @param jasperPrint Filled report
     * @return PDF as byte array
     * @throws JRException if export fails
     */
    private byte[] exportToPdf(JasperPrint jasperPrint) throws JRException {

        log.debug("Exporting to PDF");

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        // Create PDF exporter
        JRPdfExporter exporter = new JRPdfExporter();

        // Set input
        exporter.setExporterInput(new SimpleExporterInput(jasperPrint));

        // Set output
        exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(outputStream));

        // Configure PDF settings
        SimplePdfExporterConfiguration configuration = new SimplePdfExporterConfiguration();
        configuration.setMetadataAuthor("Banking System");
        configuration.setMetadataCreator("Document Reporting Module");

        exporter.setConfiguration(configuration);

        // Export
        exporter.exportReport();

        byte[] pdfBytes = outputStream.toByteArray();

        log.debug("PDF export completed");

        return pdfBytes;
    }
}
