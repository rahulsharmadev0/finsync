package com.banking.hsm;

import java.util.Arrays;

/**
 * Utility class for handling PIN encoding conversions.
 * This class is package-private as it is only intended for use within the HSM module.
 */
final class PinEncodingUtil {

    /**
     * Private constructor to prevent instantiation.
     */
    private PinEncodingUtil() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /**
     * Validates a PIN according to predefined rules.
     *
     * @param pin The PIN to validate.
     * @throws HsmException if the PIN is invalid.
     */
    static void validatePin(char[] pin) throws HsmException {
        if (pin == null || pin.length == 0) {
            throw new HsmException("PIN cannot be null or empty");
        }
        if (pin.length < 4 || pin.length > 12) {
            throw new HsmException("PIN length must be between 4 and 12 characters");
        }
    }

    /**
     * Convert char[] to byte[] using UTF-8 encoding.
     * Caller must wipe the returned byte[] after use.
     */
    static byte[] charsToBytes(char[] chars) {
        byte[] bytes = new byte[chars.length * 3]; // Max UTF-8 expansion
        int byteIndex = 0;
        
        for (char c : chars) {
            if (c < 0x80) {
                bytes[byteIndex++] = (byte) c;
            } else if (c < 0x800) {
                bytes[byteIndex++] = (byte) (0xC0 | (c >> 6));
                bytes[byteIndex++] = (byte) (0x80 | (c & 0x3F));
            } else {
                bytes[byteIndex++] = (byte) (0xE0 | (c >> 12));
                bytes[byteIndex++] = (byte) (0x80 | ((c >> 6) & 0x3F));
                bytes[byteIndex++] = (byte) (0x80 | (c & 0x3F));
            }
        }
        
        // Trim to actual size
        byte[] result = new byte[byteIndex];
        System.arraycopy(bytes, 0, result, 0, byteIndex);
        Arrays.fill(bytes, (byte) 0); // Wipe temporary buffer
        
        return result;
    }

    /**
     * Convert byte[] to char[] using UTF-8 decoding.
     * Caller must wipe the returned char[] after use.
     */
    static char[] bytesToChars(byte[] bytes) {
        char[] chars = new char[bytes.length]; // Max possible length
        int charIndex = 0;
        int i = 0;
        
        while (i < bytes.length) {
            int b = bytes[i] & 0xFF;
            
            if ((b & 0x80) == 0) {
                // Single-byte character (0xxxxxxx)
                chars[charIndex++] = (char) b;
                i++;
            } else if ((b & 0xE0) == 0xC0) {
                // Two-byte character (110xxxxx 10xxxxxx)
                if (i + 1 < bytes.length) {
                    int b2 = bytes[i + 1] & 0xFF;
                    chars[charIndex++] = (char) (((b & 0x1F) << 6) | (b2 & 0x3F));
                    i += 2;
                } else {
                    i++;
                }
            } else if ((b & 0xF0) == 0xE0) {
                // Three-byte character (1110xxxx 10xxxxxx 10xxxxxx)
                if (i + 2 < bytes.length) {
                    int b2 = bytes[i + 1] & 0xFF;
                    int b3 = bytes[i + 2] & 0xFF;
                    chars[charIndex++] = (char) (((b & 0x0F) << 12) | ((b2 & 0x3F) << 6) | (b3 & 0x3F));
                    i += 3;
                } else {
                    i++;
                }
            } else {
                i++; // Skip invalid byte
            }
        }
        
        // Trim to actual size
        char[] result = new char[charIndex];
        System.arraycopy(chars, 0, result, 0, charIndex);
        Arrays.fill(chars, '\0'); // Wipe temporary buffer
        
        return result;
    }
}
