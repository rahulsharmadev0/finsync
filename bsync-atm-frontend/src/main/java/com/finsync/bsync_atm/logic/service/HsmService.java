package com.finsync.bsync_atm.logic.service;

import com.banking.hsm.HsmModule;
import com.finsync.bsync_atm.logic.config.HsmConfig;

import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;
import java.util.logging.Level;

/**
 * HSM Service for ATM Frontend.
 * 
 * Provides PIN encryption for ATM-to-Gateway transmission.
 * Uses the same masterTransactionDemoKey as the gateway to ensure
 * the gateway can decrypt the PIN.
 * 
 * Now a Spring-managed singleton bean instead of using manual singleton pattern.
 * 
 * Security Features:
 * - PINs handled as char[] (wiped after use)
 * - AAD binding with ATM ID prevents tampering
 * - Uses AES-256-GCM encryption
 */
public class HsmService {
    
    private static final Logger log = Logger.getLogger(HsmService.class.getName());
    
    private HsmConfig hsmConfig;
    
    /** No-arg constructor for Spring XML bean instantiation */
    public HsmService() {
    }
    
    public HsmService(HsmConfig hsmConfig) {
        this.hsmConfig = hsmConfig;
    }
    
    /** Setter for Spring XML property injection */
    public void setHsmConfig(HsmConfig hsmConfig) {
        this.hsmConfig = hsmConfig;
    }
    
    /**
     * Encrypt PIN for ATM transaction (ATM → Gateway transmission).
     * 
     * @param pin PIN as char array (will be wiped by HsmModule)
     * @param atmId ATM identifier for AAD binding
     * @return Base64-encoded encrypted PIN block (IV||ciphertext)
     */
    public String encryptPinForAtmTransaction(char[] pin, String atmId) {
        try {
            byte[] aad = buildAtmAad(atmId);
            String encrypted = HsmModule.encryptPINBlock(
                hsmConfig.getMasterTransactionDemoKey(), 
                pin, 
                aad
            );
            log.fine("PIN encrypted for ATM transaction: atmId=" + atmId);
            return encrypted;
        } catch (Exception e) {
            log.log(Level.SEVERE, "Failed to encrypt PIN for ATM transaction", e);
            throw new RuntimeException("PIN encryption failed", e);
        }
    }
    
    /**
     * Build AAD for ATM transaction PIN encryption/decryption.
     * Format: atm_id
     */
    private byte[] buildAtmAad(String atmId) {
        return atmId.getBytes(StandardCharsets.UTF_8);
    }
}
