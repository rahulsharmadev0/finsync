package com.rahulsharmadev.otp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class TotpTest {

    @Test
    public void generateAndVerify_fixedTimestamp() {
        // Known secret and fixed timestamp to produce deterministic output
        Totp totp = new Totp("JBSWY3DPEHPK3PXP", 6, HashAlgorithm.SHA1, 30, 0);
        // timestamp in seconds (e.g., 59 seconds should be in the first time-step when period=30)
        long ts = 59L;
        String code = totp.generateCode(ts);
        assertNotNull(code);
        assertEquals(6, code.length());
        assertTrue(totp.verifyCode(code, 1, ts));
    }

    @Test
    public void generateURI_containsExpectedParts() {
        Totp totp = new Totp("JBSWY3DPEHPK3PXP", 6, HashAlgorithm.SHA1, 30, 0);
        String uri = totp.generateURI("alice@example.com", "ExampleIssuer");
        assertTrue(uri.startsWith("otpauth://totp/"));
        assertTrue(uri.contains("secret=JBSWY3DPEHPK3PXP"));
        assertTrue(uri.contains("issuer=ExampleIssuer"));
    }
}
