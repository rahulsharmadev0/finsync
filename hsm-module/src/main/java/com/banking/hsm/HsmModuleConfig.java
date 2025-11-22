package com.banking.hsm;

import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/**
 * Configuration class for HSM Module cryptographic operations.
 * 
 * This class centralizes all cryptographic parameters and constants used by the HSM Module,
 * ensuring consistent configuration across encryption, decryption, and key management operations.
 * 
 * <p>Configuration includes:
 * <ul>
 *   <li>AES-256 encryption algorithm</li>
 *   <li>GCM (Galois/Counter Mode) with NoPadding (AEAD recommended)</li>
 *   <li>12-byte initialization vector (IV) length</li>
 *   <li>128-bit GCM authentication tag</li>
 *   <li>Strong secure random number generator for IV generation</li>
 * </ul>
 * 
 * <p>All fields are package-private and immutable to ensure configuration integrity.
 * 
 * @see HsmModule
 */
final class HsmModuleConfig {

    /**
     * Encryption algorithm: Advanced Encryption Standard (AES)
     */
    static final String ALGORITHM = "AES";

    /**
     * Cipher transformation: AES with Galois/Counter Mode and no padding
     * Format: Algorithm/Mode/Padding
     */
    static final String TRANSFORMATION = "AES/GCM/NoPadding";

    /**
     * AES key size in bits (256-bit for AES-256)
     */
    static final int KEY_SIZE = 256;

    /**
     * AES key size in bytes (32 bytes for 256 bits)
     */
    static final int KEY_SIZE_BYTES = KEY_SIZE / 8;

    /**
     * GCM Initialization Vector (IV) length in bytes
     * Standard GCM IV length is 12 bytes (96 bits)
     */
    static final int GCM_IV_LENGTH = 12;

    /**
     * GCM authentication tag length in bits
     * 128-bit tag provides strong authentication
     */
    static final int GCM_TAG_LENGTH = 128;

    /**
     * Encrypted blob format version for future compatibility
     */
    static final byte BLOB_VERSION = 1;

    /**
     * Secure random number generator for cryptographic operations.
     * Uses SecureRandom.getInstanceStrong() for enhanced security.
     * Thread-safe singleton instance used for IV generation.
     */
    private static final SecureRandom SECURE_RANDOM;

    static {
        SecureRandom sr;
        try {
            // Attempt to use the strongest available SecureRandom implementation
            sr = SecureRandom.getInstanceStrong();
        } catch (NoSuchAlgorithmException e) {
            // Fallback to default SecureRandom if strong instance not available
            sr = new SecureRandom();
        }
        SECURE_RANDOM = sr;
    }

    /**
     * Private constructor to prevent instantiation.
     * This is a configuration class with only static constants.
     */
    private HsmModuleConfig() {
        throw new UnsupportedOperationException("Configuration class cannot be instantiated");
    }

    /**
     * Returns the secure random instance.
     * Package-private accessor to allow controlled access and test injection.
     * 
     * @return Secure random number generator
     */
    static SecureRandom getSecureRandom() {
        return SECURE_RANDOM;
    }
}
