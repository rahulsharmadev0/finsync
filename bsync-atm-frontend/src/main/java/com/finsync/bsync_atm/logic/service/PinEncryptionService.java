package com.finsync.bsync_atm.logic.service;

import org.springframework.stereotype.Service;

import com.finsync.bsync_atm.logic.service.IAtmSessionManager;

import java.util.Arrays;
import java.util.logging.Logger;
import java.util.logging.Level;

/**
 * Service for encrypting PIN before sending to Gateway.
 * Uses HSM Module with AES-256-GCM encryption for secure PIN transmission.
 * Now a Spring @Service component for dependency injection.
 * 
 * Security Features:
 * - PINs handled as char[] (wiped after use)
 * - AAD binding with ATM ID prevents tampering
 * - Uses the same masterTransactionDemoKey as the gateway
 */
@Service
public class PinEncryptionService {

    private static final Logger log = Logger.getLogger(PinEncryptionService.class.getName());

    private IAtmSessionManager atmSessionManager;
    private HsmService hsmService;

    // Setters for XML Dependency Injection
    public void setAtmSessionManager(IAtmSessionManager atmSessionManager) {
        this.atmSessionManager = atmSessionManager;
    }

    public void setHsmService(HsmService hsmService) {
        this.hsmService = hsmService;
    }

    /**
     * Encrypt PIN for transmission to Gateway using HSM.
     * 
     * @param pin Plain text PIN
     * @return Encrypted PIN string (Base64-encoded IV||ciphertext)
     */
    public String encryptPin(String pin) {
        char[] pinChars = null;
        try {
            // Convert PIN to char array
            pinChars = pin.toCharArray();

            // Get ATM ID from session
            String atmId = atmSessionManager.getBoundAtmId();

            // Encrypt using HSM
            String encryptedPin = hsmService.encryptPinForAtmTransaction(pinChars, atmId);

            log.fine("PIN encrypted for ATM transaction");
            return encryptedPin;

        } catch (Exception e) {
            log.log(Level.SEVERE, "Failed to encrypt PIN", e);
            throw new RuntimeException("PIN encryption failed: " + e.getMessage(), e);
        } finally {
            // Wipe PIN from memory
            if (pinChars != null) {
                Arrays.fill(pinChars, '\0');
            }
        }
    }
}
