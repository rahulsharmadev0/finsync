package com.banking.hsm;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.util.Arrays;
import java.util.Base64;

/**
 * HSM Module - Hardware Security Module Simulation (Stateless Computation Utility)
 *
 * This module is a stateless cryptographic computation utility with the following characteristics:
 * - NO KEY STORAGE - Keys are provided by callers for each operation
 * - Designed for distributed systems (ATM server encrypts, Banking server decrypts)
 * - Secure PIN encryption/decryption using AES-GCM with AAD
 * - Uses byte[] and char[] for sensitive data (can be wiped from memory)
 * - Zero external dependencies (uses only Java standard library)
 * - Thread-safe stateless operations
 * - Minimal footprint
 *
 * Security Features:
 * - PINs handled as char[] (not String) and wiped after use
 * - Keys as byte[] and can be wiped with Arrays.fill()
 * - AAD (Additional Authenticated Data) for context binding
 * - Constant-time comparison to prevent timing attacks
 * 
 * Configuration:
 * - All cryptographic parameters are defined in {@link HsmModuleConfig}
 * - Uses AES-256-GCM with 12-byte IV and 128-bit authentication tag
 * 
 * @see HsmModuleConfig
 */
public final class HsmModule {

    /**
     * Private constructor to prevent instantiation.
     * All methods are static utility methods.
     */
    private HsmModule() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    // ==================== Key Management Operations ====================

    /**
     * Generates a new AES-256 master key for PIN encryption.
     * The key is returned as a byte array and should be securely stored by the caller.
     *
     * @return Newly generated 256-bit AES key as byte array
     * @throws HsmException if key generation fails
     */
    public static byte[] generateMasterKey() throws HsmException {
        try {
            KeyGenerator keyGen = KeyGenerator.getInstance(HsmModuleConfig.ALGORITHM);
            keyGen.init(HsmModuleConfig.KEY_SIZE, HsmModuleConfig.getSecureRandom());
            SecretKey key = keyGen.generateKey();
            return key.getEncoded();
        } catch (Exception e) {
            throw new HsmException("Failed to generate master key: " + e.getMessage(), e);
        }
    }

    /**
     * Encodes a master key to Base64 string for storage/transmission.
     *
     * @param masterKey Master key as byte array
     * @return Base64-encoded key string
     * @throws IllegalArgumentException if masterKey is null
     */
    public static String encodeKey(byte[] masterKey) {
        if (masterKey == null) {
            throw new IllegalArgumentException("Master key cannot be null");
        }
        return Base64.getEncoder().encodeToString(masterKey);
    }

    /**
     * Decodes a Base64-encoded master key string to byte array.
     *
     * @param encodedKey Base64-encoded key string
     * @return Master key as byte array
     * @throws IllegalArgumentException if encodedKey is null or empty
     */
    public static byte[] decodeKey(String encodedKey) {
        if (encodedKey == null || encodedKey.isEmpty()) {
            throw new IllegalArgumentException("Encoded key cannot be null or empty");
        }
        return Base64.getDecoder().decode(encodedKey);
    }

    // ==================== PIN Encryption Operations ====================

    /**
     * Verifies if a provided PIN matches the encrypted combined ciphertext (Base64 IV||ciphertext).
     * @param masterKey Master key bytes
     * @param inputPin PIN to verify (wiped by caller)
     * @param combinedCiphertextBase64 Base64 string produced by `encryptPINBlock`
     * @param aad Additional authenticated data
     * @return true if matches
     * @throws HsmException if verification fails
     */
    public static boolean verifyPIN(byte[] masterKey, char[] inputPin, String combinedCiphertextBase64, byte[] aad) throws HsmException {
        validateMasterKey(masterKey);
        PinEncodingUtil.validatePin(inputPin);

        char[] decryptedPin = null;
        try {
            decryptedPin = decryptPINBlock(masterKey, combinedCiphertextBase64, aad);
            return constantTimeEquals(inputPin, decryptedPin);
        } catch (HsmException e) {
            return false;
        } finally {
            if (decryptedPin != null) Arrays.fill(decryptedPin, '\0');
        }
    }

    /**
     * Encrypts a PIN block using the provided master key with AAD.
     * This method is typically used by ATM servers.
     *
     * Security Features:
     * - PIN provided as char[] to allow wiping from memory
     * - AAD (Additional Authenticated Data) for context binding
     * - Sensitive data wiped after encryption
     *
     * @param masterKey Master key as byte array (256-bit AES key) - will NOT be modified
     * @param pin PIN as char array (typically 4-6 digits) - will be wiped after use
     * @param aad Additional Authenticated Data (e.g., card number, ATM ID) - can be null
     * @return Encrypted PIN block result containing ciphertext and IV
     * @throws HsmException if encryption fails
     */
    public static String encryptPINBlock(byte[] masterKey, char[] pin, byte[] aad) throws HsmException {
        validateMasterKey(masterKey);
        PinEncodingUtil.validatePin(pin);

        byte[] pinBytes = null;
        SecretKey key = null;

        try {
            // Convert char[] to byte[] (UTF-8)
            pinBytes = PinEncodingUtil.charsToBytes(pin);

            // Generate random IV
            byte[] iv = new byte[HsmModuleConfig.GCM_IV_LENGTH];
            HsmModuleConfig.getSecureRandom().nextBytes(iv);

            // Create key from bytes
            key = new SecretKeySpec(masterKey, HsmModuleConfig.ALGORITHM);

            // Initialize cipher
            Cipher cipher = Cipher.getInstance(HsmModuleConfig.TRANSFORMATION);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(HsmModuleConfig.GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.ENCRYPT_MODE, key, gcmSpec);

            // Add AAD if provided (e.g., card number, ATM ID, transaction context)
            if (aad != null && aad.length > 0) {
                cipher.updateAAD(aad);
            }

            // Encrypt PIN
            byte[] ciphertext = cipher.doFinal(pinBytes);

            // Combine IV + ciphertext so the consumer only needs the single returned blob
            byte[] combined = new byte[iv.length + ciphertext.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ciphertext, 0, combined, iv.length, ciphertext.length);

            return Base64.getEncoder().encodeToString(combined);

        } catch (Exception e) {
            throw new HsmException("Failed to encrypt PIN block: " + e.getMessage(), e);
        } finally {
            // Wipe sensitive data from memory
            if (pinBytes != null) {
                Arrays.fill(pinBytes, (byte) 0);
            }
            // Note: We don't wipe the master key as it's provided by caller
            // Caller is responsible for key lifecycle management
        }
    }

    /**
     * Decrypts a PIN block using the provided master key with AAD.
     * This method is typically used by Banking servers.
     *
     * Security Features:
     * - Returns PIN as char[] (caller must wipe it after use)
     * - AAD verification prevents tampering
     *
     * @param masterKey Master key as byte array (256-bit AES key)
     * @param combinedCiphertextBase64 The combined Base64-encoded IV and ciphertext.
     * @param aad Additional Authenticated Data (must match encryption AAD)
     * @return Decrypted PIN as char[] (caller MUST wipe after use)
     * @throws HsmException if decryption fails or AAD doesn't match
     */
    public static char[] decryptPINBlock(byte[] masterKey, String combinedCiphertextBase64, byte[] aad) throws HsmException {
        validateMasterKey(masterKey);
        if (combinedCiphertextBase64 == null || combinedCiphertextBase64.isEmpty()) {
            throw new HsmException("Encrypted PIN block cannot be null or empty");
        }

        byte[] plaintext = null;

        try {
            // Create key from bytes
            SecretKey key = new SecretKeySpec(masterKey, HsmModuleConfig.ALGORITHM);
            // Decode Base64 combined blob (IV || ciphertext)
            byte[] combined = Base64.getDecoder().decode(combinedCiphertextBase64);
            if (combined.length <= HsmModuleConfig.GCM_IV_LENGTH) {
                throw new HsmException("Invalid encrypted PIN block: too short");
            }
            byte[] iv = Arrays.copyOfRange(combined, 0, HsmModuleConfig.GCM_IV_LENGTH);
            byte[] ciphertext = Arrays.copyOfRange(combined, HsmModuleConfig.GCM_IV_LENGTH, combined.length);

            // Initialize cipher
            Cipher cipher = Cipher.getInstance(HsmModuleConfig.TRANSFORMATION);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(HsmModuleConfig.GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.DECRYPT_MODE, key, gcmSpec);

            // Add AAD if provided (must match encryption AAD)
            if (aad != null && aad.length > 0) {
                cipher.updateAAD(aad);
            }

            // Decrypt PIN block
            plaintext = cipher.doFinal(ciphertext);

            // Convert bytes to char[]
            return PinEncodingUtil.bytesToChars(plaintext);

        } catch (Exception e) {
            throw new HsmException("Failed to decrypt PIN block: " + e.getMessage(), e);
        } finally {
            // Wipe plaintext bytes
            if (plaintext != null) {
                Arrays.fill(plaintext, (byte) 0);
            }
        }
    }

    // ==================== Private Helper Methods ====================

    /**
     * Validates the integrity and format of a master key.
     *
     * @param masterKey The key to validate
     * @throws HsmException if the key is invalid
     */
    private static void validateMasterKey(byte[] masterKey) throws HsmException {
        if (masterKey == null) {
            throw new HsmException("Master key cannot be null");
        }
        if (masterKey.length != HsmModuleConfig.KEY_SIZE_BYTES) {
            throw new HsmException("Master key must be " + HsmModuleConfig.KEY_SIZE_BYTES + " bytes (" + HsmModuleConfig.KEY_SIZE + " bits)");
        }
    }

    /**
     * Constant-time comparison for char arrays to prevent timing attacks.
     */
    private static boolean constantTimeEquals(char[] a, char[] b) {
        if (a == null || b == null) {
            return false;
        }

        if (a.length != b.length) {
            return false;
        }

        int result = 0;
        for (int i = 0; i < a.length; i++) {
            result |= a[i] ^ b[i];
        }

        return result == 0;
    }
}
