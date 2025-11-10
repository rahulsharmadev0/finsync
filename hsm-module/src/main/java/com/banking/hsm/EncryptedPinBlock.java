package com.banking.hsm;

import java.io.Serializable;
import java.util.Objects;

/**
 * Represents an encrypted PIN block with its initialization vector.
 * This class is immutable and thread-safe.
 */
public final class EncryptedPinBlock implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    private final String ciphertext;
    private final String iv;
    
    /**
     * Creates a new encrypted PIN block.
     * 
     * @param ciphertext Base64-encoded encrypted data
     * @param iv Base64-encoded initialization vector
     */
    public EncryptedPinBlock(String ciphertext, String iv) {
        if (ciphertext == null || ciphertext.isEmpty()) {
            throw new IllegalArgumentException("Ciphertext cannot be null or empty");
        }
        if (iv == null || iv.isEmpty()) {
            throw new IllegalArgumentException("IV cannot be null or empty");
        }
        
        this.ciphertext = ciphertext;
        this.iv = iv;
    }
    
    /**
     * Gets the encrypted ciphertext.
     * 
     * @return Base64-encoded ciphertext
     */
    public String getCiphertext() {
        return ciphertext;
    }
    
    /**
     * Gets the initialization vector.
     * 
     * @return Base64-encoded IV
     */
    public String getIv() {
        return iv;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EncryptedPinBlock that = (EncryptedPinBlock) o;
        return Objects.equals(ciphertext, that.ciphertext) &&
               Objects.equals(iv, that.iv);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(ciphertext, iv);
    }
    
    @Override
    public String toString() {
        return "EncryptedPinBlock{" +
               "ciphertext='[REDACTED]', " +
               "iv='" + iv + "'}";
    }
}
