package com.rahulsharmadev.otp;

/**
 * Supported HMAC hash algorithms used for OTP generation.
 *
 * Each enum value maps to a JCA HMAC algorithm name and the digest length in bytes.
 */
public enum HashAlgorithm {
    SHA1("HmacSHA1", 20),
    SHA256("HmacSHA256", 32),
    SHA512("HmacSHA512", 64);

    private final String jcaName;
    private final int bytes;

    HashAlgorithm(String jcaName, int bytes) {
        this.jcaName = jcaName;
        this.bytes = bytes;
    }

    public String getJcaName() {
        return jcaName;
    }

    public int getBytes() {
        return bytes;
    }
}
