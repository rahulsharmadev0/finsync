package com.rahulsharmadev.otp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class Base32Test {

    @Test
    public void decode_nullOrEmpty() {
        assertArrayEquals(new byte[0], Base32.decode(null));
        assertArrayEquals(new byte[0], Base32.decode(""));
    }

    @Test
    public void decode_knownValue() {
        // "f" -> 0x66 -> Base32: "MY======"
        byte[] expected = new byte[]{0x66};
        assertArrayEquals(expected, Base32.decode("MY======"));
        // lowercase and spaces
        assertArrayEquals(expected, Base32.decode("my="));
    }
}
