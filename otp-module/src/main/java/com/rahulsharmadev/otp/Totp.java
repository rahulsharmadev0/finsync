package com.rahulsharmadev.otp;

public final class Totp extends Otp {

    private final int period;
    private final long startTime;
    private long lastUsedTime = -1;

    public Totp(String secret, int length, HashAlgorithm algorithm, int period, long startTime) {
        super(secret, length, algorithm);
        this.period = period;
        this.startTime = startTime;
    }

    /**
     * Generate an OTP for the current time-step.
     *
     * If you need to generate for a specific timestamp, use {@link #generateCode(Long)}.
     */
    public String generateCode() {
        return generateCode(null);
    }

    /**
     * Generate an OTP for a specific timestamp. The method accepts timestamps in seconds or milliseconds:
     * - If timestamp > 10_000_000_000L it is treated as milliseconds and converted to seconds.
     * - Otherwise it is treated as seconds.
     *
     * The implementation mirrors the Dart TOTP class: it computes a time-step counter, stores it in
     * {@code lastUsedTime} and then delegates to the HOTP counter-based generation.
     *
     * @param timestamp optional timestamp in seconds (or milliseconds if large)
     * @return OTP string for the given time-step
     */
    public String generateCode(Long timestamp) {
        long currentTime;
        if (timestamp != null && timestamp > 10000000000L) {
            currentTime = timestamp / 1000L;
        } else {
            currentTime = timestamp == null ? System.currentTimeMillis() / 1000L : timestamp;
        }
        lastUsedTime = (currentTime - startTime) / period;
        return generateCodeFromCounter(lastUsedTime);
    }

    /**
     * Verify a TOTP code using the default drift of 1 time-step (previous, current, next).
     */
    public boolean verifyCode(String code) {
        return verifyCode(code, 1, null);
    }

    /**
     * Verify a TOTP code with an explicit drift (number of time-steps checked before and after current).
     *
     * @param code the OTP code to verify
     * @param drift number of time-steps to check before and after the current time-step
     * @param timestamp optional timestamp override in seconds or milliseconds
     * @return true if the code matches within the allowed drift
     */
    public boolean verifyCode(String code, int drift, Long timestamp) {
        long now = timestamp == null ? System.currentTimeMillis() / 1000L : timestamp;
        long timeStep = (now - startTime) / period;
        for (int i = -drift; i <= drift; i++) {
            if (verifyCode(code, timeStep + i)) return true;
        }
        return false;
    }

    /**
     * Returns how many seconds are remaining in the current time-step window.
     */
    public int remainingSeconds() {
        long now = System.currentTimeMillis() / 1000L;
        long secondsElapsed = (now - startTime) % period;
        return (int) (period - secondsElapsed);
    }

    public String generateURI(String accountName, String issuer) {
        StringBuilder buffer = new StringBuilder("otpauth://totp/");
        if (issuer != null && !issuer.isEmpty()) {
            buffer.append(urlEncode(issuer)).append(":");
        }
        buffer.append(urlEncode(accountName)).append("?secret=").append(urlEncode(secret.toUpperCase()));
        if (issuer != null && !issuer.isEmpty()) {
            buffer.append("&issuer=").append(urlEncode(issuer));
        }
        if (algorithm != HashAlgorithm.SHA1) {
            buffer.append("&algorithm=").append(algorithm.name());
        }
        if (length != 6) {
            buffer.append("&digits=").append(length);
        }
        if (period != 30) {
            buffer.append("&period=").append(period);
        }
        return buffer.toString();
    }

    private static String urlEncode(String s) {
        try {
            return java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8.toString()).replace("+", "%20");
        } catch (Exception e) {
            return s;
        }
    }
}

