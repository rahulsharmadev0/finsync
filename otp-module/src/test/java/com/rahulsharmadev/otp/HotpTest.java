package com.rahulsharmadev.otp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class HotpTest {

    @Test
    public void generateAndVerify_withCounter() {
        // Secret from RFC 4226 test vectors (base32 for "12345678901234567890")
        // Using a short secret to keep example simple; tests focus on generate/verify symmetry
        Hotp hotp = new Hotp("JBSWY3DPEHPK3PXP", 6, HashAlgorithm.SHA1, 0);
        String code = hotp.generateCode(0L);
        assertNotNull(code);
        assertEquals(6, code.length());
        assertTrue(hotp.verifyCode(code, 0L));
    }

    @Test
    public void generate_incrementsCounter_whenNullProvided() {
        Hotp hotp = new Hotp("JBSWY3DPEHPK3PXP", 6, HashAlgorithm.SHA1, 5);
        String a = hotp.generateCode();
        String b = hotp.generateCode();
        assertNotEquals(a, b);
    }
}
