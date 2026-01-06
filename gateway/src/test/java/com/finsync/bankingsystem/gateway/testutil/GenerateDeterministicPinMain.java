package com.finsync.bankingsystem.gateway.testutil;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import com.banking.hsm.HsmModule;
import com.finsync.bankingsystem.gateway.feature.card.CardException;

/**
 * Small test main to produce encrypted PINs for manual tests using only
 * HsmModule.
 * Usage example (no args): generates demo keys and prints encrypted blobs.
 * Optionally pass two Base64 keys as args: <masterKeyBase64>
 * <transactionKeyBase64>
 */
public class GenerateDeterministicPinMain {

    // Default to the keys you provided for reproducible test values
    static String defaultMasterKeyB64 = "z836uH4oWqVKCPbWF/fYBJf3S6XPgnm0KZyrng+ejmk=";
    static String defaultTransactionKeyB64 = "p6XkW3xBVGuZ+Hz7fhawGjf2IoEvBYQwh4FuRi7iUOc=";

    public static void main(String[] args) throws Exception {
        // Example inputs
        char[] pin = "2345".toCharArray();
        String cardNumber = "4532123456789001";
        int keyVersion = 1;
        String atmId = "ATM0000001";
        // Encrypt for card storage (bank-side storage)
        String storedEncrypted = encryptPinForCardStorage(pin, cardNumber, keyVersion);
        System.out.println("Master Pin PIN (Base64 IV||ciphertext): " + storedEncrypted);

        // Encrypt as ATM would (using transaction key + atm aad)
        String atmEncrypted = encryptPinForAtmTransaction(pin, atmId);
        System.out.println("ATM Transaction PIN (Base64 IV||ciphertext): " + atmEncrypted);

        // Simulate bank flow: decrypt ATM PIN and verify against stored encrypted PIN
        char[] decryptedFromAtm = decryptPinFromAtmTransaction(atmEncrypted, atmId);
        // NOTE: pass the storedEncrypted value (the card-storage blob) to the verifier
        boolean matches = verifyAtmTransactionPin(atmEncrypted, atmId, storedEncrypted, cardNumber, keyVersion);
        System.out.println("Decrypted PIN from ATM: " + new String(decryptedFromAtm));
        System.out.println("Verification result for Transaction(should be true): " + matches);
    }

    /**
     * Encrypt PIN for card storage (used during card issuance).
     * 
     * @param pin        PIN as char array (will be wiped by HsmModule)
     * @param cardNumber Card number for AAD binding
     * @param keyVersion Key version for AAD binding
     * @return Base64-encoded encrypted PIN block (IV||ciphertext)
     */
    static public String encryptPinForCardStorage(char[] pin, String cardNumber, int keyVersion) {
        try {
            byte[] aad = buildCardAad(cardNumber, keyVersion);
            String encrypted = HsmModule.encryptPINBlock(HsmModule.decodeKey(defaultMasterKeyB64), pin, aad);
            return encrypted;
        } catch (Exception e) {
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
    static public boolean verifyPinForCard(char[] inputPin, String storedEncryptedPin,
            String cardNumber, int keyVersion) {
        try {
            byte[] aad = buildCardAad(cardNumber, keyVersion);
            boolean valid = HsmModule.verifyPIN(HsmModule.decodeKey(defaultMasterKeyB64), inputPin, storedEncryptedPin,
                    aad);

            return valid;
        } catch (Exception e) {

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
    static public String encryptPinForAtmTransaction(char[] pin, String atmId) {
        try {
            byte[] aad = buildAtmAad(atmId);
            String encrypted = HsmModule.encryptPINBlock(HsmModule.decodeKey(defaultTransactionKeyB64), pin, aad);

            return encrypted;
        } catch (Exception e) {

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
    static public char[] decryptPinFromAtmTransaction(String encryptedPin, String atmId) {
        try {
            byte[] aad = buildAtmAad(atmId);
            char[] decryptedPin = HsmModule.decryptPINBlock(HsmModule.decodeKey(defaultTransactionKeyB64), encryptedPin,
                    aad);
            return decryptedPin;
        } catch (Exception e) {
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
    static public boolean verifyAtmTransactionPin(String atmEncryptedPin, String atmId,
            String storedEncryptedPin, String cardNumber, int keyVersion) {
        char[] decryptedPin = null;
        try {
            // Step 1: Decrypt PIN from ATM transaction
            decryptedPin = decryptPinFromAtmTransaction(atmEncryptedPin, atmId);

            // Step 2: Verify decrypted PIN against card storage
            return verifyPinForCard(decryptedPin, storedEncryptedPin, cardNumber, keyVersion);

        } finally {
            // CRITICAL: Wipe PIN from memory
            if (decryptedPin != null) {
                Arrays.fill(decryptedPin, '\0');
            }
        }
    }

    // ==================== Helper Methods ====================

    /**
     * Build AAD for card PIN encryption/decryption.
     * Format: CARD_NUMBER|KEY_VERSION
     */
    static private byte[] buildCardAad(String cardNumber, int keyVersion) {
        String aad = cardNumber + "|" + keyVersion;
        return aad.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Build AAD for ATM transaction PIN encryption/decryption.
     * Format: atm_id
     */
    static private byte[] buildAtmAad(String atmId) {
        return atmId.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Mask card number for logging (show first 6 and last 4).
     */
    static private String maskCardNumber(String cardNumber) {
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
    static public char[] generateRandomPin() {
        int pin = 1000 + new java.util.Random().nextInt(9000); // 1000-9999
        return String.valueOf(pin).toCharArray();
    }
}
