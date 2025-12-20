package com.finsync.bankingsystem.gateway.integration.hsm;

import com.banking.hsm.HsmModule;
import com.finsync.bankingsystem.gateway.core.config.HsmConfig;
import com.finsync.bankingsystem.gateway.feature.card.CardException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.finsync.bankingsystem.gateway.core.util.Loggable;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * HSM Service - Business logic wrapper around HsmModule.
 * 
 * Provides high-level PIN encryption/decryption/verification operations for:
 * 1. Card Issuance: Encrypt PIN for storage in database
 * 2. ATM Transactions: Encrypt/decrypt PIN for ATM-to-Bank transmission
 * 3. PIN Verification: Validate user-entered PIN against stored encrypted PIN
 * 4. PIN Change: Re-encrypt PIN with same or new master key
 * 
 * Key Management:
 * - Card PINs: Encrypted with masterKey + AAD (card_number|key_version)
 * - ATM Transaction PINs: Encrypted with masterTransactionDemoKey + AAD
 * (atm_id)
 * 
 * Security Features:
 * - PINs handled as char[] (wiped after use)
 * - Constant-time PIN comparison
 * - AAD binding prevents tampering
 * - Key versioning support for key rotation
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HsmClient {

    private final HsmConfig hsmConfig;

    // ==================== Card PIN Operations ====================

    /**
     * Encrypt PIN for card storage (used during card issuance).
     * 
     * @param pin        PIN as char array (will be wiped by HsmModule)
     * @param cardNumber Card number for AAD binding
     * @param keyVersion Key version for AAD binding
     * @return Base64-encoded encrypted PIN block (IV||ciphertext)
     */
    @Loggable(maskedParams = { "pin" })
    public String encryptPinForCardStorage(char[] pin, String cardNumber, int keyVersion) {
        try {
            byte[] aad = buildCardAad(cardNumber, keyVersion);
            String encrypted = HsmModule.encryptPINBlock(hsmConfig.getMasterKey(), pin, aad);
            log.debug("PIN encrypted for card: ***{}, keyVersion: {}",
                    maskCardNumber(cardNumber), keyVersion);
            return encrypted;
        } catch (Exception e) {
            log.error("Failed to encrypt PIN for card storage", e);
            throw CardException.PIN_ENCRYPTION_FAILED.toException();
        }
    }

    /**
     * Verify PIN against stored encrypted PIN (used during authentication).
     * 
     * @param inputPin           User-entered PIN (will be wiped by HsmModule)
     * @param storedEncryptedPin Encrypted PIN from database (Base64 string)
     * @param cardNumber         Card number for AAD binding
     * @param keyVersion         Key version for AAD binding
     * @return true if PIN matches
     */
    @Loggable(maskedParams = { "inputPin", "storedEncryptedPin" })
    public boolean verifyPinForCard(char[] inputPin, String storedEncryptedPin,
            String cardNumber, int keyVersion) {
        try {
            byte[] aad = buildCardAad(cardNumber, keyVersion);
            boolean valid = HsmModule.verifyPIN(hsmConfig.getMasterKey(), inputPin, storedEncryptedPin, aad);
            log.debug("PIN verification for card: ***{} - result: {}",
                    maskCardNumber(cardNumber), valid);
            return valid;
        } catch (Exception e) {
            log.error("PIN verification failed for card: {}", maskCardNumber(cardNumber), e);
            return false;
        }
    }

    // ==================== ATM Transaction PIN Operations [commonly juice at ATM
    // site] ====================

    /**
     * 
     * Encrypt PIN for ATM transaction (ATM → Bank transmission).
     * This simulates ATM-side encryption using the shared masterTransactionDemoKey.
     * 
     * @param pin   PIN as char array (will be wiped by HsmModule)
     * @param atmId ATM identifier for AAD binding
     * @return Base64-encoded encrypted PIN block (IV||ciphertext)
     */
    @Loggable(maskedParams = { "pin" })
    public String encryptPinForAtmTransaction(char[] pin, String atmId) {
        try {
            byte[] aad = buildAtmAad(atmId);
            String encrypted = HsmModule.encryptPINBlock(hsmConfig.getMasterTransactionDemoKey(), pin, aad);
            log.debug("PIN encrypted for ATM transaction: atmId={}", atmId);
            return encrypted;
        } catch (Exception e) {
            log.error("Failed to encrypt PIN for ATM transaction", e);
            throw CardException.PIN_ENCRYPTION_FAILED.toException();
        }
    }

    /**
     * Decrypt PIN from ATM transaction (Bank-side decryption).
     * Decrypts PIN encrypted by ATM using masterTransactionDemoKey.
     * 
     * SECURITY: Caller MUST wipe returned char[] after use!
     * 
     * @param encryptedPin Encrypted PIN from ATM request (Base64 string)
     * @param atmId        ATM identifier for AAD verification
     * @return Decrypted PIN as char[] (CALLER MUST WIPE AFTER USE)
     */
    public char[] decryptPinFromAtmTransaction(String encryptedPin, String atmId) {
        try {
            byte[] aad = buildAtmAad(atmId);
            char[] decryptedPin = HsmModule.decryptPINBlock(hsmConfig.getMasterTransactionDemoKey(), encryptedPin, aad);
            log.debug("PIN decrypted from ATM transaction: atmId={}", atmId);
            return decryptedPin;
        } catch (Exception e) {
            // Safe diagnostic logging: mask the Base64 prefix and log AAD/key sizes to help
            // identify mismatches without exposing secrets.
            String masked = encryptedPin == null ? "<null>" : maskBase64Prefix(encryptedPin, 12);
            int aadLen = atmId == null ? 0 : buildAtmAad(atmId).length;
            int keyLen = (hsmConfig.getMasterTransactionDemoKey() == null) ? 0
                    : hsmConfig.getMasterTransactionDemoKey().length;
            log.error("Failed to decrypt PIN from ATM transaction: atmId={}, maskedPrefix={}, aadLen={}, txKeyLen={}",
                    atmId, masked, aadLen, keyLen, e);
            throw CardException.PIN_DECRYPTION_FAILED.toException();
        }
    }

    /**
     * Verify ATM transaction PIN (decrypt + verify against card storage).
     * This is the complete ATM transaction PIN verification flow:
     * 1. Decrypt PIN from ATM transaction (using masterTransactionDemoKey + atm_id)
     * 2. Verify decrypted PIN against card storage (using masterKey +
     * card_number|key_version)
     * 
     * @param atmEncryptedPin    Encrypted PIN from ATM request
     * @param atmId              ATM identifier for transaction decryption
     * @param storedEncryptedPin Encrypted PIN from card database
     * @param cardNumber         Card number for storage verification
     * @param keyVersion         Key version for storage verification
     * @return true if PIN matches
     */
    @Loggable(maskedParams = { "atmEncryptedPin", "storedEncryptedPin" })
    public boolean verifyAtmTransactionPin(String atmEncryptedPin, String atmId,
            String storedEncryptedPin, String cardNumber, int keyVersion) {
        char[] decryptedPin = null;
        try {
            // Step 1: Decrypt PIN from ATM transaction
            decryptedPin = decryptPinFromAtmTransaction(atmEncryptedPin, atmId);

            // Step 2: Verify decrypted PIN against card storage
            boolean valid = verifyPinForCard(decryptedPin, storedEncryptedPin, cardNumber, keyVersion);
            // Diagnostic info (safe): masked prefixes and AAD/key sizes
            String atmMasked = atmEncryptedPin == null ? "<null>" : maskBase64Prefix(atmEncryptedPin, 12);
            String storedMasked = storedEncryptedPin == null ? "<null>" : maskBase64Prefix(storedEncryptedPin, 12);
            int atmAadLen = buildAtmAad(atmId).length;
            int cardAadLen = buildCardAad(cardNumber, keyVersion).length;
            int masterKeyLen = (hsmConfig.getMasterKey() == null) ? 0 : hsmConfig.getMasterKey().length;
            log.info(
                    "HSM verify result: atmMasked={}, storedMasked={}, atmAadLen={}, cardAadLen={}, txKeyLen={}, masterKeyLen={}, result={}",
                    atmMasked, storedMasked, atmAadLen, cardAadLen, (hsmConfig.getMasterTransactionDemoKey() == null ? 0
                            : hsmConfig.getMasterTransactionDemoKey().length),
                    masterKeyLen, valid);
            return valid;

        } finally {
            // CRITICAL: Wipe PIN from memory
            if (decryptedPin != null) {
                Arrays.fill(decryptedPin, '\0');
            }
        }
    }

    /**
     * Mask Base64 string by showing only a small prefix and suffix (if available).
     * This avoids logging secrets while making it easier to correlate values during
     * debugging.
     */
    private String maskBase64Prefix(String b64, int prefixLen) {
        if (b64 == null)
            return "<null>";
        if (b64.length() <= prefixLen)
            return b64;
        return b64.substring(0, prefixLen) + "..." + b64.substring(Math.max(b64.length() - 4, prefixLen));
    }

    // ==================== Helper Methods ====================

    /**
     * Build AAD for card PIN encryption/decryption.
     * Format: CARD_NUMBER|KEY_VERSION
     */
    private byte[] buildCardAad(String cardNumber, int keyVersion) {
        String aad = cardNumber + "|" + keyVersion;
        return aad.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Build AAD for ATM transaction PIN encryption/decryption.
     * Format: atm_id
     */
    private byte[] buildAtmAad(String atmId) {
        return atmId.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Mask card number for logging (show first 6 and last 4).
     */
    private String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 10) {
            return "****";
        }
        return cardNumber.substring(0, 6) + "******" + cardNumber.substring(cardNumber.length() - 4);
    }

    /**
     * Generate a random 4-digit PIN for new card issuance.
     * Caller MUST wipe the returned char[] after use.
     * 
     * @return 4-digit PIN as char[]
     */
    public char[] generateRandomPin() {
        int pin = 1000 + new java.util.Random().nextInt(9000); // 1000-9999
        return String.valueOf(pin).toCharArray();
    }
}
