package com.banking.hsm;

import java.util.Arrays;

/**
 * Test suite for HSM Module demonstrating secure PIN handling.
 * 
 * This test demonstrates:
 * - Proper key lifecycle management (generation and wiping)
 * - Secure PIN handling using char[] arrays
 * - AAD (Additional Authenticated Data) usage
 * - Memory cleanup after operations
 */
public class HsmModuleTest {
    
    public static void main(String[] args) {
        System.out.println("=== HSM Module Test Suite ===\n");
        
        try {
            testBasicEncryptDecrypt();
            testWithAAD();
            testPinVerification();
            testAADMismatch();
            testInvalidPin();
            testKeyWiping();
            
            System.out.println("\n✓ All tests passed!");
            
        } catch (Exception e) {
            System.err.println("\n✗ Test failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Test basic encrypt/decrypt without AAD
     */
    private static void testBasicEncryptDecrypt() throws HsmException {
        System.out.println("Test 1: Basic Encrypt/Decrypt");
        
        byte[] masterKey = null;
        char[] pin = null;
        char[] decryptedPin = null;
        
        try {
            // Generate master key
            masterKey = HsmModule.generateMasterKey();
            
            // Create PIN as char array
            pin = "1234".toCharArray();
            
            // Encrypt PIN (ATM side) -> returns combined Base64 (IV||ciphertext)
            String encrypted = HsmModule.encryptPINBlock(masterKey, pin, null);
            System.out.println("  Encrypted: " + (encrypted.length() > 32 ? encrypted.substring(0, 32) + "..." : encrypted));
            String encrypted2 = HsmModule.encryptPINBlock(masterKey, pin, null);
            System.out.println("  Encrypted: " + (encrypted2.length() > 32 ? encrypted2.substring(0, 32) + "..." : encrypted2));
          
            
            
            // Decrypt PIN (Bank side)
            decryptedPin = HsmModule.decryptPINBlock(masterKey, encrypted, null);
            
            // Verify
            if (Arrays.equals(pin, decryptedPin)) {
                System.out.println("  ✓ PIN decrypted successfully\n");
            } else {
                throw new RuntimeException("PIN mismatch!");
            }
            
        } finally {
            // Clean up sensitive data
            if (pin != null) Arrays.fill(pin, '\0');
            if (decryptedPin != null) Arrays.fill(decryptedPin, '\0');
            if (masterKey != null) Arrays.fill(masterKey, (byte) 0);
        }
    }
    
    /**
     * Test encryption/decryption with AAD (Additional Authenticated Data)
     */
    private static void testWithAAD() throws HsmException {
        System.out.println("Test 2: Encrypt/Decrypt with AAD");
        
        byte[] masterKey = null;
        char[] pin = null;
        char[] decryptedPin = null;
        byte[] aad = null;
        
        try {
            masterKey = HsmModule.generateMasterKey();
            pin = "5678".toCharArray();
            
            // AAD could be: card number, ATM ID, transaction ID, timestamp, etc.
            String cardNumber = "4532-1234-5678-9010";
            aad = cardNumber.getBytes();
            
            // Encrypt with AAD -> combined Base64
            String encrypted = HsmModule.encryptPINBlock(masterKey, pin, aad);
            System.out.println("  Encrypted " + (encrypted.length() > 32 ? encrypted.substring(0, 32) + "..." : encrypted) + " with AAD (card: " + cardNumber + ")");

            // Decrypt with same AAD
            decryptedPin = HsmModule.decryptPINBlock(masterKey, encrypted, aad);
            
            if (Arrays.equals(pin, decryptedPin)) {
                System.out.println("  ✓ PIN decrypted with matching AAD\n");
            } else {
                throw new RuntimeException("PIN mismatch with AAD!");
            }
            
        } finally {
            if (pin != null) Arrays.fill(pin, '\0');
            if (decryptedPin != null) Arrays.fill(decryptedPin, '\0');
            if (masterKey != null) Arrays.fill(masterKey, (byte) 0);
            if (aad != null) Arrays.fill(aad, (byte) 0);
        }
    }
    
    /**
     * Test PIN verification (most common use case)
     */
    private static void testPinVerification() throws HsmException {
        System.out.println("Test 3: PIN Verification");
        
        byte[] masterKey = null;
        char[] originalPin = null;
        char[] inputPin = null;
        byte[] aad = null;
        
        try {
            masterKey = HsmModule.generateMasterKey();
            originalPin = "9876".toCharArray();
            aad = "ATM-001".getBytes();
            
            // ATM: Encrypt PIN
            String encrypted = HsmModule.encryptPINBlock(masterKey, originalPin, aad);
            System.out.println("  PIN encrypted at ATM");
            
            // Bank: Verify correct PIN
            inputPin = "9876".toCharArray();
            boolean valid = HsmModule.verifyPIN(masterKey, inputPin, encrypted, aad);
            
            if (valid) {
                System.out.println("  ✓ Correct PIN verified successfully");
            } else {
                throw new RuntimeException("Valid PIN rejected!");
            }
            
            // Clean up and test wrong PIN
            Arrays.fill(inputPin, '\0');
            inputPin = "0000".toCharArray();
            valid = HsmModule.verifyPIN(masterKey, inputPin, encrypted, aad);
            
            if (!valid) {
                System.out.println("  ✓ Incorrect PIN rejected correctly\n");
            } else {
                throw new RuntimeException("Invalid PIN accepted!");
            }
            
        } finally {
            if (originalPin != null) Arrays.fill(originalPin, '\0');
            if (inputPin != null) Arrays.fill(inputPin, '\0');
            if (masterKey != null) Arrays.fill(masterKey, (byte) 0);
            if (aad != null) Arrays.fill(aad, (byte) 0);
        }
    }
    
    /**
     * Test that AAD mismatch prevents decryption
     */
    private static void testAADMismatch() throws HsmException {
        System.out.println("Test 4: AAD Mismatch Detection");
        
        byte[] masterKey = null;
        char[] pin = null;
        byte[] aad1 = null;
        byte[] aad2 = null;
        
        try {
            masterKey = HsmModule.generateMasterKey();
            pin = "1111".toCharArray();
            aad1 = "CARD-A".getBytes();
            aad2 = "CARD-B".getBytes();
            
            // Encrypt with one AAD
            String encrypted = HsmModule.encryptPINBlock(masterKey, pin, aad1);
            System.out.println("  Encrypted with AAD: CARD-A");

            // Try to decrypt with different AAD
            try {
                char[] decrypted = HsmModule.decryptPINBlock(masterKey, encrypted, aad2);
                Arrays.fill(decrypted, '\0');
                throw new RuntimeException("AAD mismatch not detected!");
            } catch (HsmException e) {
                System.out.println("  ✓ AAD mismatch correctly detected and rejected\n");
            }
            
        } finally {
            if (pin != null) Arrays.fill(pin, '\0');
            if (masterKey != null) Arrays.fill(masterKey, (byte) 0);
            if (aad1 != null) Arrays.fill(aad1, (byte) 0);
            if (aad2 != null) Arrays.fill(aad2, (byte) 0);
        }
    }
    
    /**
     * Test PIN validation rules
     */
    private static void testInvalidPin() throws HsmException {
        System.out.println("Test 5: PIN Validation");
        
        byte[] masterKey = null;
        char[] tooShort = null;
        char[] tooLong = null;
        
        try {
            masterKey = HsmModule.generateMasterKey();
            
            // Test too short PIN
            tooShort = "123".toCharArray();
            try {
                HsmModule.encryptPINBlock(masterKey, tooShort, null);
                throw new RuntimeException("Too short PIN accepted!");
            } catch (HsmException e) {
                System.out.println("  ✓ Too short PIN (3 digits) rejected");
            }
            
            // Test too long PIN
            tooLong = "1234567890123".toCharArray();
            try {
                HsmModule.encryptPINBlock(masterKey, tooLong, null);
                throw new RuntimeException("Too long PIN accepted!");
            } catch (HsmException e) {
                System.out.println("  ✓ Too long PIN (13 digits) rejected\n");
            }
            
        } finally {
            if (tooShort != null) Arrays.fill(tooShort, '\0');
            if (tooLong != null) Arrays.fill(tooLong, '\0');
            if (masterKey != null) Arrays.fill(masterKey, (byte) 0);
        }
    }
    
    /**
     * Demonstrate proper key wiping
     */
    private static void testKeyWiping() throws HsmException {
        System.out.println("Test 6: Key Lifecycle Management");
        
        // Generate key
        byte[] masterKey = HsmModule.generateMasterKey();
        System.out.println("  Key generated (32 bytes)");
        
        // Encode for storage
        String encodedKey = HsmModule.encodeKey(masterKey);
        System.out.println("  Key encoded for storage: " + encodedKey.substring(0, 20) + "...");
        
        // Wipe original key from memory
        Arrays.fill(masterKey, (byte) 0);
        System.out.println("  Original key wiped from memory");
        
        // Later: Decode key from storage
        byte[] decodedKey = HsmModule.decodeKey(encodedKey);
        System.out.println("  Key decoded from storage");
        
        // Use the key
        char[] pin = "4321".toCharArray();
        String encrypted = HsmModule.encryptPINBlock(decodedKey, pin, null);
        System.out.println("  Key used for encryption (preview: " + (encrypted.length() > 20 ? encrypted.substring(0, 20) + "..." : encrypted) + ")");
        
        // Clean up
        Arrays.fill(pin, '\0');
        Arrays.fill(decodedKey, (byte) 0);
        System.out.println("  ✓ All sensitive data wiped\n");
    }
}
