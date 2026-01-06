package com.finsync.reporting.engine;

import com.finsync.reporting.exception.InvalidDataException;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Binds Java DTOs to Jasper data sources and parameters.
 */
public class DataBinder {

    private static final Logger log = LoggerFactory.getLogger(DataBinder.class);

    /**
     * Create a JRBeanCollectionDataSource from a collection of objects.
     * 
     * @param collection Collection of data objects
     * @return JRBeanCollectionDataSource
     */
    public JRBeanCollectionDataSource createDataSource(Collection<?> collection) {
        if (collection == null) {
            throw new InvalidDataException("Data collection cannot be null");
        }

        return new JRBeanCollectionDataSource(collection);
    }

    /**
     * Prepare parameters map from a DTO object.
     * This extracts all fields from the DTO and converts them to a Map.
     * 
     * @param dto Data transfer object
     * @return Map of parameter name to value
     */
    public Map<String, Object> prepareParameters(Object dto) {
        if (dto == null) {
            throw new InvalidDataException("DTO cannot be null");
        }

        Map<String, Object> parameters = new HashMap<>();

        try {
            Class<?> clazz = dto.getClass();
            Field[] fields = clazz.getDeclaredFields();

            for (Field field : fields) {
                field.setAccessible(true);
                Object value = field.get(dto);

                // Convert field name to parameter name (same in our case)
                parameters.put(field.getName(), value);
            }

            log.debug("Prepared {} parameters from DTO", parameters.size());

        } catch (IllegalAccessException e) {
            log.error("Failed to extract parameters from DTO", e);
            throw new InvalidDataException("Failed to process DTO: " + e.getMessage());
        }

        return parameters;
    }

    /**
     * Validate that required fields are present in the DTO.
     * 
     * @param dto            Data transfer object
     * @param requiredFields Array of required field names
     * @throws InvalidDataException if any required field is null or empty
     */
    public void validateRequiredFields(Object dto, String... requiredFields) {
        if (dto == null) {
            throw new InvalidDataException("DTO cannot be null");
        }

        try {
            Class<?> clazz = dto.getClass();

            for (String fieldName : requiredFields) {
                Field field = clazz.getDeclaredField(fieldName);
                field.setAccessible(true);
                Object value = field.get(dto);

                if (value == null) {
                    throw new InvalidDataException(
                            String.format("Required field '%s' is null", fieldName));
                }

                // Additional validation for strings (not empty)
                if (value instanceof String && ((String) value).trim().isEmpty()) {
                    throw new InvalidDataException(
                            String.format("Required field '%s' is empty", fieldName));
                }
            }

        } catch (NoSuchFieldException | IllegalAccessException e) {
            log.error("Field validation failed", e);
            throw new InvalidDataException("Validation error: " + e.getMessage());
        }
    }
}
