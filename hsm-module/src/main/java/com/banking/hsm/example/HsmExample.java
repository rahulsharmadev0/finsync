package com.banking.hsm.example;

import com.banking.hsm.HsmModule;
import com.banking.hsm.EncryptedPinBlock;
import com.banking.hsm.HsmException;
import java.util.Arrays;

/**
 * Example demonstrating secure stateless HSM module usage across ATM and Banking servers.
 * 
 * Key Features Demonstrated:
 * - Secure PIN handling using char[] (not String)
 * - AAD (Additional Authenticated Data) for context binding
 * - Proper memory cleanup after operations
 * - Key lifecycle management
 * 
 * In a real-world scenario:
 * - The master key is securely shared between ATM and Banking servers
 * - ATM server encrypts PINs before transmission
 * - Banking server decrypts and verifies PINs
 * - All sensitive data is wiped from memory after use
 */
public class HsmExample {
    
    public static void main(String[] args) {
        System.out.println("=== HSM Module Example (Secure & Stateless) ===\n");
        
        try {
            basicExample();
            aadExample();
            keyLifecycleExample();
            
            System.out.println("\n=== All operations completed successfully! ===");
            
        } catch (HsmException e) {
            System.err.println("ERROR: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Basic PIN encryption/decryption without AAD
     */
    private static void basicExample() throws HsmException {
        System.out.println("--- Example 1: Basic PIN Encryption ---");
        
        byte[] masterKey = null;
        char[] customerPin = null;
        char[] decryptedPin = null;
        
        try {
            // Step 1: Generate master key (shared securely between servers)
            masterKey = HsmModule.generateMasterKey();
            System.out.println("✓ Master key generated (256-bit AES, 32 bytes)");
            
            // Step 2: ATM Server - Encrypt PIN
            customerPin = "1234".toCharArray();
            EncryptedPinBlock encryptedPin = HsmModule.encryptPINBlock(masterKey, customerPin, null);
            System.out.println("✓ ATM: PIN encrypted");
            String cipherPreview = encryptedPin.getCiphertext();
            if (cipherPreview.length() > 30) {
                cipherPreview = cipherPreview.substring(0, 30) + "...";
            }
            System.out.println("  Ciphertext: " + cipherPreview);
            
            // Step 3: Banking Server - Decrypt PIN
            decryptedPin = HsmModule.decryptPINBlock(masterKey, encryptedPin, null);
            System.out.println("✓ Bank: PIN decrypted");
            
            // Step 4: Banking Server - Verify PIN
            char[] inputPin = "1234".toCharArray();
            boolean isValid = HsmModule.verifyPIN(masterKey, inputPin, encryptedPin, null);
            System.out.println("✓ Bank: PIN verification " + (isValid ? "SUCCESS" : "FAILED"));
            
            // Clean up input PIN
            Arrays.fill(inputPin, '\0');
            
        } finally {
            // Always wipe sensitive data
            if (customerPin != null) Arrays.fill(customerPin, '\0');
            if (decryptedPin != null) Arrays.fill(decryptedPin, '\0');
            if (masterKey != null) Arrays.fill(masterKey, (byte) 0);
        }
        
        System.out.println();
    }
    
    /**
     * PIN encryption with AAD (Additional Authenticated Data)
     */
    private static void aadExample() throws HsmException {
        System.out.println("--- Example 2: PIN Encryption with AAD ---");
        
        byte[] masterKey = null;
        char[] pin = null;
        char[] decryptedPin = null;
        byte[] aad = null;
        
        try {
            masterKey = HsmModule.generateMasterKey();
            pin = "5678".toCharArray();
            
            // AAD binds encryption to context (card number, ATM ID, timestamp, etc.)
            String cardNumber = "4532-1234-5678-9010";
            String atmId = "ATM-NYC-001";
            String context = cardNumber + "|" + atmId;
            aad = context.getBytes();
            
            System.out.println("✓ Context: Card=" + cardNumber + ", ATM=" + atmId);
            
            // Encrypt with AAD
            EncryptedPinBlock encrypted = HsmModule.encryptPINBlock(masterKey, pin, aad);
            System.out.println("✓ ATM: PIN encrypted with AAD");
            
            // Decrypt with same AAD
            decryptedPin = HsmModule.decryptPINBlock(masterKey, encrypted, aad);
            System.out.println("✓ Bank: PIN decrypted with matching AAD");
            
            // Try with wrong AAD (should fail)
            byte[] wrongAad = "WRONG-CONTEXT".getBytes();
            try {
                char[] wrongDecrypted = HsmModule.decryptPINBlock(masterKey, encrypted, wrongAad);
                Arrays.fill(wrongDecrypted, '\0');
                System.out.println("✗ Security Issue: AAD mismatch not detected!");
            } catch (HsmException e) {
                System.out.println("✓ Security: AAD mismatch correctly detected");
            }
            Arrays.fill(wrongAad, (byte) 0);
            
        } finally {
            if (pin != null) Arrays.fill(pin, '\0');
            if (decryptedPin != null) Arrays.fill(decryptedPin, '\0');
            if (masterKey != null) Arrays.fill(masterKey, (byte) 0);
            if (aad != null) Arrays.fill(aad, (byte) 0);
        }
        
        System.out.println();
    }
    
    /**
     * Demonstrates proper key lifecycle management
     */
    private static void keyLifecycleExample() throws HsmException {
        System.out.println("--- Example 3: Key Lifecycle Management ---");
        
        // Step 1: Generate key
        byte[] masterKey = HsmModule.generateMasterKey();
        System.out.println("✓ Key generated");
        
        // Step 2: Encode for storage
        String encodedKey = HsmModule.encodeKey(masterKey);
        String encodedPreview = encodedKey.length() > 30 ? encodedKey.substring(0, 30) + "..." : encodedKey;
        System.out.println("✓ Key encoded for secure storage: " + encodedPreview);
        
        // Step 3: Wipe original key
        Arrays.fill(masterKey, (byte) 0);
        System.out.println("✓ Original key wiped from memory");
        
        // Step 4: Later... decode key from storage
        byte[] decodedKey = HsmModule.decodeKey(encodedKey);
        System.out.println("✓ Key decoded from storage");
        
        // Step 5: Use the decoded key
        char[] pin = "9999".toCharArray();
        byte[] aad = "TEST".getBytes();
        EncryptedPinBlock encrypted = HsmModule.encryptPINBlock(decodedKey, pin, aad);
        System.out.println("✓ Key used for encryption");
        
        // Step 6: Verify
        boolean valid = HsmModule.verifyPIN(decodedKey, pin, encrypted, aad);
        System.out.println("✓ PIN verification: " + (valid ? "SUCCESS" : "FAILED"));
        
        // Step 7: Clean up everything
        Arrays.fill(pin, '\0');
        Arrays.fill(aad, (byte) 0);
        Arrays.fill(decodedKey, (byte) 0);
        System.out.println("✓ All sensitive data wiped from memory");
        
        System.out.println();
    }
}
