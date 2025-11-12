package com.rahulsharmadev.otp;

/**
 * HOTP (HMAC-Based One-Time Password) implementation.
 *
 * This class mirrors the behavior of the Dart Hotp class: it stores a counter that is incremented
 * when `generateCode()` or `verifyCode()` are called without an explicit counter argument.
 *
 * Example:
 * <pre>
 * Hotp hotp = new Hotp("JBSWY3DPEHPK3PXP", 6, HashAlgorithm.SHA1, 0);
 * String code = hotp.generateCode(); // uses counter and increments
 * boolean ok = hotp.verifyCode(code); // verifies and increments
 * </pre>
 */
public final class Hotp extends Otp {

    private long counter;

    public Hotp(String secret, int length, HashAlgorithm algorithm, long counter) {
        super(secret, length, algorithm);
        this.counter = counter;
    }

    /**
     * Generate an HOTP code using the internal counter (increments counter after use).
     */
    public String generateCode() {
        return generateCode(null);
    }

    /**
     * Generate an HOTP code for a provided counter value. If providedCounter is null, uses internal counter and increments it.
     */
    public String generateCode(Long providedCounter) {
        long c = providedCounter == null ? counter++ : providedCounter;
        return generateCodeFromCounter(c);
    }

    /**
     * Verify a code using the internal counter (increments counter after use).
     */
    public boolean verifyCode(String code) {
        return verifyCode(code, (Long) null);
    }

    /**
     * Verify a code for a provided counter (or use and increment the internal counter when providedCounter is null).
     */
    public boolean verifyCode(String code, Long providedCounter) {
        long c = providedCounter == null ? counter++ : providedCounter;
        return verifyCode(code, c);
    }
}

