package com.finsync.reporting.template;

import com.finsync.reporting.exception.TemplateNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;

/**
 * Resolves template paths based on naming and versioning strategy.
 * 
 * Template path format:
 * templates/{document_type}/{version}/{document_type}.jasper
 * Example: templates/transaction_statement/v1/transaction_statement.jasper
 */
public class TemplateResolver {

    private static final Logger log = LoggerFactory.getLogger(TemplateResolver.class);
    private static final String TEMPLATE_BASE_PATH = "templates";
    private static final String DEFAULT_VERSION = "v1";

    /**
     * Resolve full template path.
     * 
     * @param documentType Document type (e.g., "transaction_statement")
     * @param version      Template version (e.g., "v1"), null for default
     * @return Full classpath path to template
     */
    public String resolvePath(String documentType, String version) {
        String actualVersion = (version == null || version.isEmpty()) ? DEFAULT_VERSION : version;

        // Format: templates/{document_type}/{version}/{document_type}.jasper
        String path = String.format("%s/%s/%s/%s.jasper",
                TEMPLATE_BASE_PATH,
                documentType,
                actualVersion,
                documentType);

        log.debug("Resolved template path: {}", path);
        return path;
    }

    /**
     * Get the latest version for a document type.
     * For now, this returns the default version. In the future,
     * this could scan the classpath to find the highest version number.
     * 
     * @param documentType Document type
     * @return Latest version identifier
     */
    public String getLatestVersion(String documentType) {
        // TODO: Implement dynamic version detection by scanning classpath
        log.debug("Returning default version for {}: {}", documentType, DEFAULT_VERSION);
        return DEFAULT_VERSION;
    }

    /**
     * Validate that a template exists at the given path.
     * 
     * @param templatePath Classpath path to template
     * @throws TemplateNotFoundException if template doesn't exist
     */
    public void validateTemplate(String templatePath) throws TemplateNotFoundException {
        InputStream inputStream = getClass().getClassLoader().getResourceAsStream(templatePath);

        if (inputStream == null) {
            throw new TemplateNotFoundException(
                    String.format("Template not found at path: %s", templatePath));
        }

        log.debug("Template validated: {}", templatePath);
    }

    /**
     * Get the default version.
     */
    public String getDefaultVersion() {
        return DEFAULT_VERSION;
    }
}
