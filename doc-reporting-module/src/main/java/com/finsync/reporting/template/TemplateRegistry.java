package com.finsync.reporting.template;

import com.finsync.reporting.exception.TemplateNotFoundException;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.util.JRLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory cache of compiled Jasper reports.
 * Thread-safe singleton that loads and caches .jasper files.
 */
public class TemplateRegistry {

    private static final Logger log = LoggerFactory.getLogger(TemplateRegistry.class);
    private final ConcurrentHashMap<String, JasperReport> cache = new ConcurrentHashMap<>();

    /**
     * Load a template from classpath and cache it.
     * 
     * @param documentType Document type (e.g., "transaction_statement")
     * @param version      Template version (e.g., "v1")
     * @param templatePath Classpath path to .jasper file
     * @throws TemplateNotFoundException if template file not found
     */
    public void loadTemplate(String documentType, String version, String templatePath) {
        String key = getCacheKey(documentType, version);

        if (cache.containsKey(key)) {
            log.debug("Template already cached: {}", key);
            return;
        }

        try {
            log.info("Loading template: {} from {}", key, templatePath);

            InputStream inputStream = getClass().getClassLoader().getResourceAsStream(templatePath);
            if (inputStream == null) {
                throw new TemplateNotFoundException(
                        String.format("Template file not found: %s", templatePath));
            }

            JasperReport jasperReport = (JasperReport) JRLoader.loadObject(inputStream);
            cache.put(key, jasperReport);

            log.info("Template loaded and cached: {}", key);

        } catch (Exception e) {
            log.error("Failed to load template: {}", key, e);
            throw new TemplateNotFoundException(
                    String.format("Failed to load template %s: %s", key, e.getMessage()));
        }
    }

    /**
     * Get a cached template.
     * 
     * @param documentType Document type
     * @param version      Template version
     * @return JasperReport object
     * @throws TemplateNotFoundException if template not cached
     */
    public JasperReport getTemplate(String documentType, String version) {
        String key = getCacheKey(documentType, version);

        JasperReport report = cache.get(key);
        if (report == null) {
            throw new TemplateNotFoundException(documentType, version);
        }

        return report;
    }

    /**
     * Check if a template exists in cache.
     */
    public boolean exists(String documentType, String version) {
        return cache.containsKey(getCacheKey(documentType, version));
    }

    /**
     * Clear all cached templates (useful for testing).
     */
    public void clearCache() {
        log.info("Clearing template cache");
        cache.clear();
    }

    /**
     * Get cache statistics.
     */
    public int getCacheSize() {
        return cache.size();
    }

    /**
     * Generate cache key from document type and version.
     */
    private String getCacheKey(String documentType, String version) {
        return documentType + ":" + version;
    }
}
