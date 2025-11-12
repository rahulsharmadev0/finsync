package com.rahulsharmadev.otp;

public class TestRunner {
    public static void main(String[] args) {
        int failures = 0;

        // Base32 tests
        try {
            byte[] a = Base32.decode(null);
            if (a.length != 0) throw new AssertionError("Base32 null test failed");
            byte[] b = Base32.decode("MY======");
            if (b.length != 1 || b[0] != 0x66) throw new AssertionError("Base32 known value failed");
            System.out.println("Base32 tests passed");
        } catch (Throwable t) {
            failures++;
            t.printStackTrace(System.out);
        }

        // HOTP tests
        try {
            Hotp hotp = new Hotp("JBSWY3DPEHPK3PXP", 6, HashAlgorithm.SHA1, 0);
            String code = hotp.generateCode(0L);
            if (code == null || code.length() != 6) throw new AssertionError("HOTP generate code length");
            if (!hotp.verifyCode(code, 0L)) throw new AssertionError("HOTP verify code failed");
            System.out.println("HOTP tests passed");
        } catch (Throwable t) {
            failures++;
            t.printStackTrace(System.out);
        }

        // TOTP tests
        try {
            Totp totp = new Totp("JBSWY3DPEHPK3PXP", 6, HashAlgorithm.SHA1, 30, 0);
            long ts = 59L;
            String code = totp.generateCode(ts);
            if (code == null || code.length() != 6) throw new AssertionError("TOTP generate");
            if (!totp.verifyCode(code, 1, ts)) throw new AssertionError("TOTP verify");
            String uri = totp.generateURI("alice@example.com", "ExampleIssuer");
            if (!uri.startsWith("otpauth://totp/")) throw new AssertionError("TOTP URI prefix");
            if (!uri.contains("secret=JBSWY3DPEHPK3PXP")) throw new AssertionError("TOTP URI secret");
            System.out.println("TOTP tests passed");
        } catch (Throwable t) {
            failures++;
            t.printStackTrace(System.out);
        }

        if (failures == 0) {
            System.out.println("ALL TESTS PASSED");
            System.exit(0);
        } else {
            System.out.println(failures + " test groups failed");
            System.exit(2);
        }
    }
}
