package com.finsync.bankingsystem.gateway.core.config;

import com.banking.hsm.HsmException;
import com.banking.hsm.HsmModule;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PreDestroy;
import java.util.Arrays;

/**
 * HSM Configuration for PIN Encryption/Decryption.
 * 
 * Manages master keys for:
 * 1. Card PIN storage (masterKey) - Used during card issuance/PIN change
 * 2. ATM transaction PIN encryption (masterTransactionDemoKey) - Used for ATM-to-Bank PIN transmission
 * 
 * Security Notes:
 * - Keys are stored as byte[] for memory wiping capability
 * - In production, load keys from secure vault (AWS Secrets Manager, Azure Key Vault, etc.)
 * - Keys are wiped from memory on application shutdown
 * - This demo uses Base64-encoded keys from configuration for simplicity
 * 
 * Key Derivation for ATM Transactions:
 * - Each ATM derives a unique encryption key using masterTransactionDemoKey + atm_id as AAD
 * - This ensures ATM-specific encryption without storing individual keys per ATM
 */
@Slf4j
@Configuration
public class HsmConfig {

    @Getter
    private byte[] masterKey;

    @Getter
    private byte[] masterTransactionDemoKey;

    /**
     * Initialize master key for card PIN storage.
     * 
     * Priority order:
     * 1. Load from environment variable HSM_MASTER_KEY
     * 2. Load from application.properties hsm.master-key
     * 3. Generate new key (development/testing only - NOT for production)
     * 
     * @param masterKeyBase64 Base64-encoded master key from configuration
     */
    public HsmConfig(
            @Value("${hsm.master-key:#{null}}") String masterKeyBase64,
            @Value("${hsm.master-transaction-demo-key:#{null}}") String transactionKeyBase64) {
        
        try {
            // Initialize Card PIN Master Key
            String envMasterKey = System.getenv("HSM_MASTER_KEY");
            if (envMasterKey != null && !envMasterKey.isEmpty()) {
                log.info("Loading master key from environment variable HSM_MASTER_KEY");
                this.masterKey = HsmModule.decodeKey(envMasterKey);
            } else if (masterKeyBase64 != null && !masterKeyBase64.isEmpty()) {
                log.info("Loading master key from application.properties");
                this.masterKey = HsmModule.decodeKey(masterKeyBase64);
            } else {
                log.warn("No master key configured - generating new key (DEVELOPMENT ONLY - NOT FOR PRODUCTION)");
                this.masterKey = HsmModule.generateMasterKey();
                String encoded = HsmModule.encodeKey(this.masterKey);
                log.warn("Generated master key (store securely): {}", encoded);
                log.warn("Add to application.properties: hsm.master-key={}", encoded);
            }

            // Initialize ATM Transaction Master Key
            String envTransactionKey = System.getenv("HSM_MASTER_TRANSACTION_DEMO_KEY");
            if (envTransactionKey != null && !envTransactionKey.isEmpty()) {
                log.info("Loading ATM transaction master key from environment variable HSM_MASTER_TRANSACTION_DEMO_KEY");
                this.masterTransactionDemoKey = HsmModule.decodeKey(envTransactionKey);
            } else if (transactionKeyBase64 != null && !transactionKeyBase64.isEmpty()) {
                log.info("Loading ATM transaction master key from application.properties");
                this.masterTransactionDemoKey = HsmModule.decodeKey(transactionKeyBase64);
            } else {
                log.warn("No ATM transaction master key configured - generating new key (DEVELOPMENT ONLY)");
                this.masterTransactionDemoKey = HsmModule.generateMasterKey();
                String encoded = HsmModule.encodeKey(this.masterTransactionDemoKey);
                log.warn("Generated ATM transaction master key (store securely): {}", encoded);
                log.warn("Add to application.properties: hsm.master-transaction-demo-key={}", encoded);
            }

            log.info("HSM Configuration initialized successfully");
            log.info("Master key size: {} bytes", this.masterKey.length);
            log.info("Transaction key size: {} bytes", this.masterTransactionDemoKey.length);

        } catch (HsmException e) {
            log.error("Failed to initialize HSM configuration", e);
            throw new RuntimeException("HSM initialization failed", e);
        }
    }

    /**
     * Wipe keys from memory on application shutdown for security.
     */
    @PreDestroy
    public void destroy() {
        log.info("Wiping HSM keys from memory");
        if (masterKey != null) {
            Arrays.fill(masterKey, (byte) 0);
        }
        if (masterTransactionDemoKey != null) {
            Arrays.fill(masterTransactionDemoKey, (byte) 0);
        }
    }

    /**
     * Validates HSM configuration on startup.
     */
    @Bean
    public HsmConfigValidator hsmConfigValidator() {
        return new HsmConfigValidator(this);
    }

    /**
     * Validator to ensure HSM is properly configured.
     */
    public static class HsmConfigValidator {
        public HsmConfigValidator(HsmConfig config) {
            if (config.getMasterKey() == null || config.getMasterKey().length != 32) {
                throw new IllegalStateException("Invalid master key configuration");
            }
            if (config.getMasterTransactionDemoKey() == null || config.getMasterTransactionDemoKey().length != 32) {
                throw new IllegalStateException("Invalid ATM transaction master key configuration");
            }
            log.info("HSM configuration validation passed");
        }
    }
}
