package com.rahulsharmadev.otp;

import java.util.Arrays;

public final class Base32 {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private Base32() {}

    public static byte[] decode(String base32) {
        /**
         * Decode a Base32-encoded string to bytes.
         *
         * Behavior notes:
         * - Input is case-insensitive and padding '=' characters are ignored.
         * - Whitespace is ignored.
         * - Invalid characters are skipped.
         *
         * Example:
         * Base32.decode("MY======") -> new byte[]{0x66}
         */
        if (base32 == null) return new byte[0];
        String s = base32.replace("=", "").replace(" ", "").toUpperCase();
        if (s.length() == 0) return new byte[0];

        int outputLength = s.length() * 5 / 8;
        byte[] result = new byte[outputLength];

        int buffer = 0;
        int bitsLeft = 0;
        int index = 0;
        for (char c : s.toCharArray()) {
            int val = ALPHABET.indexOf(c);
            if (val < 0) continue; // skip padding/invalid

            buffer <<= 5;
            buffer |= val & 31;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                bitsLeft -= 8;
                result[index++] = (byte) ((buffer >> bitsLeft) & 0xFF);
            }
        }

        if (index != result.length) {
            return Arrays.copyOf(result, index);
        }
        return result;
    }
}
