package com.finsync.bankingsystem.gateway.core.config;

import com.finsync.reporting.generator.PdfGenerator;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for DocReporting Module integration.
 * Creates and manages the PdfGenerator bean for generating transaction
 * statements.
 */
@Slf4j
@Configuration
public class DocReportingConfig {

    private PdfGenerator pdfGenerator;

    @Bean
    public PdfGenerator pdfGenerator() {
        log.info("Initializing PDF Generator...");

        // PdfGenerator uses default constructor
        this.pdfGenerator = new PdfGenerator();

        log.info("PDF Generator initialized successfully");
        return this.pdfGenerator;
    }

    @PreDestroy
    public void onDestroy() {
        log.info("PDF Generator shutdown - managed internally");
    }
}
