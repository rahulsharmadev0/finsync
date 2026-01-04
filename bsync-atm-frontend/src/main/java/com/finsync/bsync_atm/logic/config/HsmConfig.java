package com.finsync.bsync_atm.logic.config;

import com.banking.hsm.HsmException;
import com.banking.hsm.HsmModule;
import org.springframework.beans.factory.DisposableBean;

import java.io.InputStream;
import java.util.Arrays;
import java.util.Properties;
import java.util.logging.Logger;
import java.util.logging.Level;

/**
 * HSM Configuration for ATM Frontend.
 * 
 * Manages the ATM transaction master key used for PIN encryption before
 * sending to the gateway. This key must match the masterTransactionDemoKey
 * configured in the gateway.
 * 
 * Now a Spring-managed singleton bean that implements DisposableBean for
 * secure cleanup of sensitive key material on application shutdown.
 * 
 * Security Notes:
 * - Key is stored as byte[] for memory wiping capability
 * - Key is loaded from atm.properties file
 * - Key is wiped from memory on application shutdown
 */
public class HsmConfig implements DisposableBean {

    private static final Logger log = Logger.getLogger(HsmConfig.class.getName());

    private byte[] masterTransactionDemoKey;
    private byte[] masterKey;

    public HsmConfig() {
        try {
            Properties props = new Properties();
            try (InputStream input = getClass().getClassLoader().getResourceAsStream("atm.properties")) {
                if (input == null) {
                    throw new RuntimeException("Unable to find atm.properties");
                }
                props.load(input);
            }

            String transactionKeyBase64 = props.getProperty("hsm.master-transaction-demo-key");
            if (transactionKeyBase64 == null || transactionKeyBase64.isEmpty()) {
                throw new RuntimeException("hsm.master-transaction-demo-key not configured in atm.properties");
            }

            String masterKeyBase64 = props.getProperty("hsm.master-key");
            if (masterKeyBase64 == null || masterKeyBase64.isEmpty()) {
                throw new RuntimeException("hsm.master-key not configured in atm.properties");
            }

            this.masterTransactionDemoKey = HsmModule.decodeKey(transactionKeyBase64);
            this.masterKey = HsmModule.decodeKey(masterKeyBase64);

            log.info("HSM Configuration initialized for ATM");
            log.info("Transaction key size: " + this.masterTransactionDemoKey.length + " bytes");

        } catch (Exception e) {
            log.log(Level.SEVERE, "Failed to initialize HSM configuration", e);
            throw new RuntimeException("HSM initialization failed", e);
        }
    }

    public byte[] getMasterTransactionDemoKey() {
        return masterTransactionDemoKey;
    }

    public byte[] getMasterKey() {
        return masterKey;
    }

    /**
     * Spring lifecycle method - called on application shutdown.
     * Securely wipes sensitive key material from memory.
     */
    @Override
    public void destroy() {
        log.info("Wiping HSM keys from memory");
        if (masterTransactionDemoKey != null) {
            Arrays.fill(masterTransactionDemoKey, (byte) 0);
        }
        if (masterKey != null) {
            Arrays.fill(masterKey, (byte) 0);
        }
    }
}
