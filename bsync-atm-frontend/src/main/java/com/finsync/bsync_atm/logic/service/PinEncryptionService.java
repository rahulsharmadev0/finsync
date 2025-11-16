package com.finsync.bsync_atm.logic.service;

import java.util.Base64;

/**
 * Service for encrypting PIN before sending to Gateway.
 * In production, this would use proper HSM encryption.
 * For now, using simple Base64 encoding as placeholder.
 */
public class PinEncryptionService {
    
    /**
     * Encrypt PIN for transmission to Gateway.
     * TODO: Replace with actual HSM encryption in production
     * 
     * @param pin Plain text PIN
     * @return Encrypted PIN string
     */
    public static String encryptPin(String pin) {
        // PLACEHOLDER: In production, this should use HSM to encrypt the PIN
        // For now, just Base64 encode it (NOT SECURE - for demo only)
        return Base64.getEncoder().encodeToString(pin.getBytes());
    }
    
    /**
     * Decrypt PIN (for testing purposes only).
     * In production, decryption happens only at HSM level.
     * 
     * @param encryptedPin Encrypted PIN string
     * @return Decrypted PIN
     */
    public static String decryptPin(String encryptedPin) {
        // PLACEHOLDER: For testing only
        return new String(Base64.getDecoder().decode(encryptedPin));
    }
}
