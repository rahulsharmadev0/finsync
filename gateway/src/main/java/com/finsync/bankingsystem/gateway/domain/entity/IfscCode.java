package com.finsync.bankingsystem.gateway.domain.entity;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.util.regex.Pattern;

/**
 * Value object representing an IFSC (Indian Financial System Code).
 * 
 * IFSC Structure: AAAA0BBBBBB (11 characters)
 * - AAAA: 4-character bank code (e.g., SBIN = State Bank of India)
 * - 0: Reserved character (always zero)
 * - BBBBBB: 6-character branch code
 * 
 * Example: SBIN0123456
 * - Bank: SBIN (State Bank of India)
 * - Reserved: 0
 * - Branch: 123456
 * 
 * Validation Rules:
 * - Exactly 11 characters
 * - Uppercase alphanumeric only
 * - 5th character must be '0'
 * - First 4 characters must be letters (bank code)
 * - Last 6 characters can be alphanumeric (branch code)
 */
@Getter
@EqualsAndHashCode
public class IfscCode {
    
    private static final int IFSC_LENGTH = 11;
    private static final int RESERVED_POSITION = 4; // 5th character (0-indexed)
    private static final char RESERVED_CHAR = '0';
    
    // Pattern: 4 letters + '0' + 6 alphanumeric characters
    private static final Pattern IFSC_PATTERN = Pattern.compile("^[A-Z]{4}0[A-Z0-9]{6}$");
    
    private final String code;
    private final String bankCode;
    private final String branchCode;
    
    /**
     * Private constructor - use of() factory method instead.
     */
    private IfscCode(String code) {
        this.code = code.toUpperCase();
        this.bankCode = code.substring(0, 4);
        this.branchCode = code.substring(5, 11);
    }
    
    /**
     * Creates an IfscCode instance from a string.
     * 
     * @param code IFSC code string
     * @return IfscCode instance
     * @throws IllegalArgumentException if code is invalid
     */
    public static IfscCode of(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("IFSC code cannot be null or empty");
        }
        
        String normalized = code.trim().toUpperCase();
        
        // Length check
        if (normalized.length() != IFSC_LENGTH) {
            throw new IllegalArgumentException(
                String.format("IFSC code must be exactly %d characters. Provided: '%s' (%d characters)",
                    IFSC_LENGTH, code, normalized.length())
            );
        }
        
        // Reserved character check
        if (normalized.charAt(RESERVED_POSITION) != RESERVED_CHAR) {
            throw new IllegalArgumentException(
                String.format("IFSC code 5th character must be '0'. Provided: '%s' (5th char: '%c')",
                    code, normalized.charAt(RESERVED_POSITION))
            );
        }
        
        // Pattern validation
        if (!IFSC_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                String.format("Invalid IFSC code format. Expected: AAAA0BBBBBB (4 letters + '0' + 6 alphanumeric). Provided: '%s'",
                    code)
            );
        }
        
        return new IfscCode(normalized);
    }
    
    /**
     * Creates an IfscCode instance without validation (for trusted sources).
     * USE WITH CAUTION - only for pre-validated data.
     */
    public static IfscCode ofUnchecked(String code) {
        return new IfscCode(code.toUpperCase());
    }
    
    /**
     * Validates if a string is a valid IFSC code without creating an instance.
     * 
     * @param code IFSC code string to validate
     * @return true if valid, false otherwise
     */
    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        
        String normalized = code.trim().toUpperCase();
        
        return normalized.length() == IFSC_LENGTH
            && normalized.charAt(RESERVED_POSITION) == RESERVED_CHAR
            && IFSC_PATTERN.matcher(normalized).matches();
    }
    
    /**
     * Gets the full IFSC code.
     */
    public String getCode() {
        return code;
    }
    
    /**
     * Gets the bank code (first 4 characters).
     */
    public String getBankCode() {
        return bankCode;
    }
    
    /**
     * Gets the branch code (last 6 characters).
     */
    public String getBranchCode() {
        return branchCode;
    }
    
    /**
     * Returns the IFSC code as a string.
     */
    @Override
    public String toString() {
        return code;
    }
    
    /**
     * Returns a formatted representation with structure breakdown.
     */
    public String toFormattedString() {
        return String.format("%s-%s-%s (Bank: %s, Branch: %s)",
            bankCode, RESERVED_CHAR, branchCode, bankCode, branchCode);
    }
}
