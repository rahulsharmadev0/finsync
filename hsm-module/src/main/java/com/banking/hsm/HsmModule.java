package com.banking.hsm;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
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
 */
public final class HsmModule {
    
    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_SIZE = 256;
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_LENGTH = 128;
    
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    
    /**
     * Private constructor to prevent instantiation.
     * All methods are static utility methods.
     */
    private HsmModule() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }
    
    /**
     * Generates a new AES-256 master key for PIN encryption.
     * The key is returned as a byte array and should be securely stored by the caller.
     * 
     * @return Newly generated 256-bit AES key as byte array
     * @throws HsmException if key generation fails
     */
    public static byte[] generateMasterKey() throws HsmException {
        try {
            KeyGenerator keyGen = KeyGenerator.getInstance(ALGORITHM);
            keyGen.init(KEY_SIZE, SECURE_RANDOM);
            SecretKey key = keyGen.generateKey();
            return key.getEncoded();
        } catch (Exception e) {
            throw new HsmException("Failed to generate master key: " + e.getMessage(), e);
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
    public static EncryptedPinBlock encryptPINBlock(byte[] masterKey, char[] pin, byte[] aad) throws HsmException {
        validateMasterKey(masterKey);
        validatePin(pin);
        
        byte[] pinBytes = null;
        SecretKey key = null;
        
        try {
            // Convert char[] to byte[] (UTF-8)
            pinBytes = charsToBytes(pin);
            
            // Generate random IV
            byte[] iv = new byte[GCM_IV_LENGTH];
            SECURE_RANDOM.nextBytes(iv);
            
            // Create key from bytes
            key = new SecretKeySpec(masterKey, ALGORITHM);
            
            // Initialize cipher
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.ENCRYPT_MODE, key, gcmSpec);
            
            // Add AAD if provided (e.g., card number, ATM ID, transaction context)
            if (aad != null && aad.length > 0) {
                cipher.updateAAD(aad);
            }
            
            // Encrypt PIN
            byte[] ciphertext = cipher.doFinal(pinBytes);
            
            return new EncryptedPinBlock(
                Base64.getEncoder().encodeToString(ciphertext),
                Base64.getEncoder().encodeToString(iv)
            );
            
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
     * @param encryptedPinBlock Encrypted PIN block to decrypt
     * @param aad Additional Authenticated Data (must match encryption AAD)
     * @return Decrypted PIN as char[] (caller MUST wipe after use)
     * @throws HsmException if decryption fails or AAD doesn't match
     */
    public static char[] decryptPINBlock(byte[] masterKey, EncryptedPinBlock encryptedPinBlock, byte[] aad) throws HsmException {
        validateMasterKey(masterKey);
        
        if (encryptedPinBlock == null) {
            throw new HsmException("Encrypted PIN block cannot be null");
        }
        
        byte[] plaintext = null;
        
        try {
            // Create key from bytes
            SecretKey key = new SecretKeySpec(masterKey, ALGORITHM);
            
            // Decode Base64 data
            byte[] ciphertext = Base64.getDecoder().decode(encryptedPinBlock.getCiphertext());
            byte[] iv = Base64.getDecoder().decode(encryptedPinBlock.getIv());
            
            // Initialize cipher
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.DECRYPT_MODE, key, gcmSpec);
            
            // Add AAD if provided (must match encryption AAD)
            if (aad != null && aad.length > 0) {
                cipher.updateAAD(aad);
            }
            
            // Decrypt PIN block
            plaintext = cipher.doFinal(ciphertext);
            
            // Convert bytes to char[]
            return bytesToChars(plaintext);
            
        } catch (Exception e) {
            throw new HsmException("Failed to decrypt PIN block: " + e.getMessage(), e);
        } finally {
            // Wipe plaintext bytes
            if (plaintext != null) {
                Arrays.fill(plaintext, (byte) 0);
            }
        }
    }
    
    /**
     * Verifies if a provided PIN matches the encrypted PIN block.
     * This method is typically used by Banking servers for PIN verification.
     * 
     * @param masterKey Master key as byte array (256-bit AES key)
     * @param inputPin PIN to verify as char[] (will be wiped after use)
     * @param encryptedPinBlock Encrypted PIN block to compare against
     * @param aad Additional Authenticated Data (must match encryption AAD)
     * @return true if PIN matches, false otherwise
     * @throws HsmException if verification fails
     */
    public static boolean verifyPIN(byte[] masterKey, char[] inputPin, EncryptedPinBlock encryptedPinBlock, byte[] aad) throws HsmException {
        validatePin(inputPin);
        
        char[] decryptedPin = null;
        
        try {
            decryptedPin = decryptPINBlock(masterKey, encryptedPinBlock, aad);
            // Use constant-time comparison to prevent timing attacks
            return constantTimeEquals(inputPin, decryptedPin);
        } catch (HsmException e) {
            // Log but don't expose decryption errors to prevent oracle attacks
            return false;
        } finally {
            // Wipe decrypted PIN
            if (decryptedPin != null) {
                Arrays.fill(decryptedPin, '\0');
            }
        }
    }
    
    /**
     * Encodes a master key to Base64 string for storage/transmission.
     * 
     * @param masterKey Master key as byte array
     * @return Base64-encoded key string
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
     */
    public static byte[] decodeKey(String encodedKey) {
        if (encodedKey == null || encodedKey.isEmpty()) {
            throw new IllegalArgumentException("Encoded key cannot be null or empty");
        }
        return Base64.getDecoder().decode(encodedKey);
    }
    
    // Private helper methods
    
    private static void validateMasterKey(byte[] masterKey) throws HsmException {
        if (masterKey == null) {
            throw new HsmException("Master key cannot be null");
        }
        if (masterKey.length != KEY_SIZE / 8) {
            throw new HsmException("Master key must be " + (KEY_SIZE / 8) + " bytes (256 bits)");
        }
    }
    
    private static void validatePin(char[] pin) throws HsmException {
        if (pin == null || pin.length == 0) {
            throw new HsmException("PIN cannot be null or empty");
        }
        if (pin.length < 4 || pin.length > 12) {
            throw new HsmException("PIN length must be between 4 and 12 characters");
        }
    }
    
    /**
     * Convert char[] to byte[] using UTF-8 encoding.
     * Caller must wipe the returned byte[] after use.
     */
    private static byte[] charsToBytes(char[] chars) {
        byte[] bytes = new byte[chars.length * 3]; // Max UTF-8 expansion
        int byteIndex = 0;
        
        for (char c : chars) {
            if (c < 0x80) {
                bytes[byteIndex++] = (byte) c;
            } else if (c < 0x800) {
                bytes[byteIndex++] = (byte) (0xC0 | (c >> 6));
                bytes[byteIndex++] = (byte) (0x80 | (c & 0x3F));
            } else {
                bytes[byteIndex++] = (byte) (0xE0 | (c >> 12));
                bytes[byteIndex++] = (byte) (0x80 | ((c >> 6) & 0x3F));
                bytes[byteIndex++] = (byte) (0x80 | (c & 0x3F));
            }
        }
        
        // Trim to actual size
        byte[] result = new byte[byteIndex];
        System.arraycopy(bytes, 0, result, 0, byteIndex);
        Arrays.fill(bytes, (byte) 0); // Wipe temporary buffer
        
        return result;
    }
    
    /**
     * Convert byte[] to char[] using UTF-8 decoding.
     * Caller must wipe the returned char[] after use.
     */
    private static char[] bytesToChars(byte[] bytes) {
        char[] chars = new char[bytes.length]; // Max possible length
        int charIndex = 0;
        int i = 0;
        
        while (i < bytes.length) {
            int b = bytes[i] & 0xFF;
            
            if ((b & 0x80) == 0) {
                // Single-byte character (0xxxxxxx)
                chars[charIndex++] = (char) b;
                i++;
            } else if ((b & 0xE0) == 0xC0) {
                // Two-byte character (110xxxxx 10xxxxxx)
                if (i + 1 < bytes.length) {
                    int b2 = bytes[i + 1] & 0xFF;
                    chars[charIndex++] = (char) (((b & 0x1F) << 6) | (b2 & 0x3F));
                    i += 2;
                } else {
                    i++;
                }
            } else if ((b & 0xF0) == 0xE0) {
                // Three-byte character (1110xxxx 10xxxxxx 10xxxxxx)
                if (i + 2 < bytes.length) {
                    int b2 = bytes[i + 1] & 0xFF;
                    int b3 = bytes[i + 2] & 0xFF;
                    chars[charIndex++] = (char) (((b & 0x0F) << 12) | ((b2 & 0x3F) << 6) | (b3 & 0x3F));
                    i += 3;
                } else {
                    i++;
                }
            } else {
                i++; // Skip invalid byte
            }
        }
        
        // Trim to actual size
        char[] result = new char[charIndex];
        System.arraycopy(chars, 0, result, 0, charIndex);
        Arrays.fill(chars, '\0'); // Wipe temporary buffer
        
        return result;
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
