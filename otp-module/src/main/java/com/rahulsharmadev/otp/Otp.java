package com.rahulsharmadev.otp;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;

/**
 * Common OTP base class implementing the HMAC-based OTP algorithm used by HOTP and TOTP.
 *
 * This class expects the secret to be provided as a Base32-encoded string (the same format used by
 * Google Authenticator and similar apps). Subclasses call {@link #generateCodeFromCounter(long)} to
 * compute the numeric OTP for a given counter value.
 *
 * Key behaviors:
 * - Uses JCA Mac with the {@link HashAlgorithm#getJcaName()} mapping (HmacSHA1, HmacSHA256, HmacSHA512).
 * - Converts a long counter to an 8-byte big-endian array before HMACing (RFC 4226).
 * - Applies dynamic truncation and returns a zero-padded decimal string of requested length.
 * - {@link #verifyCode(String,long)} performs a character-by-character boolean AND comparison (same
 *   logic as the original Dart implementation) and returns true only if all characters match.
 *
 * Example usage (HOTP):
 * <pre>
 * Hotp hotp = new Hotp("JBSWY3DPEHPK3PXP", 6, HashAlgorithm.SHA1, 0);
 * String code = hotp.generateCode(); // uses counter and increments
 * boolean ok = hotp.verifyCode(code); // verifies and increments counter
 * </pre>
 *
 * Example usage (TOTP):
 * <pre>
 * Totp totp = new Totp("JBSWY3DPEHPK3PXP", 6, HashAlgorithm.SHA1, 30, 0);
 * String code = totp.generateCode(); // generate for now
 * boolean ok = totp.verifyCode(code); // verify within default drift of 1 time-step
 * </pre>
 */
public abstract class Otp {
    protected final String secret; // Base32 encoded
    protected final int length;
    protected final HashAlgorithm algorithm;

    protected Otp(String secret, int length, HashAlgorithm algorithm) {
        if (length <= 0 || length > 10) throw new IllegalArgumentException("OTP length must be between 1 and 10 digits");
        this.secret = secret == null ? "" : secret;
        this.length = length;
        this.algorithm = algorithm;
    }

    /**
     * Verify a generated OTP against a specific counter value.
     *
     * @param otp the OTP string to verify
     * @param testCounter the counter value to test
     * @return true when otp equals the generated value for the given counter
     */
    protected boolean verifyCode(String otp, long testCounter) {
        String expected = generateCodeFromCounter(testCounter);
        if (otp == null || otp.length() != expected.length()) return false;
        boolean result = true;
        for (int i = 0; i < otp.length(); i++) {
            result = (otp.charAt(i) == expected.charAt(i)) && result;
        }
        return result;
    }

    /**
     * Generate a zero-padded decimal OTP string for the provided 8-byte counter value.
     * This follows RFC 4226 (HOTP) dynamic truncation.
     *
     * @param counter the counter (or time-step) to generate the code for
     * @return decimal OTP string of {@link #length} digits
     */
    protected String generateCodeFromCounter(long counter) {
        try {
            byte[] key = Base32.decode(secret == null ? "" : secret.toUpperCase());
            byte[] text = intToBytes(counter);

            Mac mac = Mac.getInstance(algorithm.getJcaName());
            SecretKeySpec keySpec = new SecretKeySpec(key, algorithm.getJcaName());
            mac.init(keySpec);
            byte[] digest = mac.doFinal(text);

            int offset = digest[digest.length - 1] & 0x0f;

            int binary = ((digest[offset] & 0x7f) << 24)
                    | ((digest[offset + 1] & 0xff) << 16)
                    | ((digest[offset + 2] & 0xff) << 8)
                    | (digest[offset + 3] & 0xff);

            int otp = binary % (int) Math.pow(10, length);
            String result = Integer.toString(otp);
            while (result.length() < length) result = "0" + result;
            return result;
        } catch (GeneralSecurityException e) {
            throw new RuntimeException(e);
        }
    }

    private static byte[] intToBytes(long value) {
        byte[] bytes = new byte[8];
        for (int i = 7; i >= 0; i--) {
            bytes[i] = (byte) (value & 0xff);
            value = value >>> 8;
        }
        return bytes;
    }
}
