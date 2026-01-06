package com.banking.hsm;

import java.io.Serializable;
import java.util.Arrays;

/**
 * Immutable wrapper for encrypted PIN block data with secure handling.
 * 
 * This class encapsulates encrypted PIN block bytes produced by HSM operations.
 * All sensitive data is defensively copied to prevent external modification.
 * 
 * <p>Security features:
 * <ul>
 *   <li>Defensive copying prevents external modification</li>
 *   <li>toString() redacts sensitive data</li>
 *   <li>Immutable design ensures thread safety</li>
 *   <li>Proper equals() and hashCode() for collections</li>
 * </ul>
 */
final class EncryptedPinBlock implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    private final byte[] data;
    
    /**
     * Creates a new encrypted PIN block.
     * 
     * @param ciphertext Base64-encoded encrypted data (legacy format)
     * @param iv Base64-encoded initialization vector (legacy format)
     * @deprecated Use constructor with byte[] data for better type safety
     */
    @Deprecated
    public EncryptedPinBlock(String ciphertext, String iv) {
        if (ciphertext == null || ciphertext.isEmpty()) {
            throw new IllegalArgumentException("Ciphertext cannot be null or empty");
        }
        if (iv == null || iv.isEmpty()) {
            throw new IllegalArgumentException("IV cannot be null or empty");
        }
        
        this.data = (ciphertext + "|" + iv).getBytes();
    }
    
    /**
     * Creates a new encrypted PIN block from raw encrypted bytes.
     * Defensive copy is made to prevent external modification.
     * 
     * @param data Encrypted data bytes (never null)
     */
    EncryptedPinBlock(byte[] data) {
        if (data == null) {
            throw new IllegalArgumentException("Data cannot be null");
        }
        this.data = data.clone();
    }
    
    /**
     * Returns a defensive copy of the encrypted data.
     * 
     * @return Copy of encrypted bytes
     */
    byte[] getData() {
        return data.clone();
    }
    
    /**
     * Gets the encrypted ciphertext (legacy API).
     * 
     * @return Base64-encoded ciphertext
     * @deprecated Use getData() for raw bytes
     */
    @Deprecated
    String getCiphertext() {
        String combined = new String(data);
        int idx = combined.indexOf('|');
        return idx > 0 ? combined.substring(0, idx) : combined;
    }
    
    /**
     * Gets the initialization vector (legacy API).
     * 
     * @return Base64-encoded IV
     * @deprecated Use getData() for raw bytes
     */
    @Deprecated
    String getIv() {
        String combined = new String(data);
        int idx = combined.indexOf('|');
        return idx > 0 ? combined.substring(idx + 1) : "";
    }
    
    /**
     * Returns size of encrypted data without exposing sensitive content.
     */
    @Override
    public String toString() {
        return "EncryptedPinBlock{length=" + data.length + "}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EncryptedPinBlock that = (EncryptedPinBlock) o;
        return Arrays.equals(data, that.data);
    }
    
    @Override
    public int hashCode() {
        return Arrays.hashCode(data);
    }
}
