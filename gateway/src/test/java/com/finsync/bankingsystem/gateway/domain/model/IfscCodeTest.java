package com.finsync.bankingsystem.gateway.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("IfscCode Value Object Tests")
class IfscCodeTest {

    @Test
    @DisplayName("Should create valid IFSC code - State Bank of India")
    void shouldCreateValidIfscCode_SBI() {
        // Given
        String ifscString = "SBIN0123456";
        
        // When
        IfscCode ifsc = IfscCode.of(ifscString);
        
        // Then
        assertNotNull(ifsc);
        assertEquals("SBIN0123456", ifsc.getCode());
        assertEquals("SBIN", ifsc.getBankCode());
        assertEquals("123456", ifsc.getBranchCode());
    }

    @Test
    @DisplayName("Should create valid IFSC code - HDFC Bank")
    void shouldCreateValidIfscCode_HDFC() {
        // Given
        String ifscString = "HDFC0001234";
        
        // When
        IfscCode ifsc = IfscCode.of(ifscString);
        
        // Then
        assertEquals("HDFC0001234", ifsc.getCode());
        assertEquals("HDFC", ifsc.getBankCode());
        assertEquals("001234", ifsc.getBranchCode());
    }

    @Test
    @DisplayName("Should normalize to uppercase")
    void shouldNormalizeToUppercase() {
        // Given
        String lowerCaseIfsc = "icic0001234";
        
        // When
        IfscCode ifsc = IfscCode.of(lowerCaseIfsc);
        
        // Then
        assertEquals("ICIC0001234", ifsc.getCode());
        assertEquals("ICIC", ifsc.getBankCode());
    }

    @Test
    @DisplayName("Should trim whitespace")
    void shouldTrimWhitespace() {
        // Given
        String ifscWithSpaces = "  SBIN0123456  ";
        
        // When
        IfscCode ifsc = IfscCode.of(ifscWithSpaces);
        
        // Then
        assertEquals("SBIN0123456", ifsc.getCode());
    }

    @Test
    @DisplayName("Should accept alphanumeric branch codes")
    void shouldAcceptAlphanumericBranchCodes() {
        // Given
        String ifscString = "PUNB0ABC123";
        
        // When
        IfscCode ifsc = IfscCode.of(ifscString);
        
        // Then
        assertEquals("PUNB0ABC123", ifsc.getCode());
        assertEquals("ABC123", ifsc.getBranchCode());
    }

    @Test
    @DisplayName("Should reject null IFSC code")
    void shouldRejectNullIfsc() {
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> IfscCode.of(null)
        );
        
        assertTrue(exception.getMessage().contains("cannot be null or empty"));
    }

    @Test
    @DisplayName("Should reject empty IFSC code")
    void shouldRejectEmptyIfsc() {
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> IfscCode.of("")
        );
        
        assertTrue(exception.getMessage().contains("cannot be null or empty"));
    }

    @Test
    @DisplayName("Should reject blank IFSC code")
    void shouldRejectBlankIfsc() {
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> IfscCode.of("   ")
        );
        
        assertTrue(exception.getMessage().contains("cannot be null or empty"));
    }

    @Test
    @DisplayName("Should reject IFSC code with incorrect length - too short")
    void shouldRejectIncorrectLength_TooShort() {
        // Given
        String shortIfsc = "SBIN01234";
        
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> IfscCode.of(shortIfsc)
        );
        
        assertTrue(exception.getMessage().contains("must be exactly 11 characters"));
    }

    @Test
    @DisplayName("Should reject IFSC code with incorrect length - too long")
    void shouldRejectIncorrectLength_TooLong() {
        // Given
        String longIfsc = "SBIN01234567";
        
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> IfscCode.of(longIfsc)
        );
        
        assertTrue(exception.getMessage().contains("must be exactly 11 characters"));
    }

    @Test
    @DisplayName("Should reject IFSC code without reserved '0' at 5th position")
    void shouldRejectMissingReservedZero() {
        // Given
        String invalidIfsc = "SBIN1123456"; // '1' instead of '0' at 5th position
        
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> IfscCode.of(invalidIfsc)
        );
        
        assertTrue(exception.getMessage().contains("5th character must be '0'"));
    }

    @Test
    @DisplayName("Should reject IFSC code with numbers in bank code")
    void shouldRejectNumbersInBankCode() {
        // Given
        String invalidIfsc = "SB1N0123456"; // Number in bank code
        
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> IfscCode.of(invalidIfsc)
        );
        
        assertTrue(exception.getMessage().contains("Invalid IFSC code format"));
    }

    @Test
    @DisplayName("Should reject IFSC code with special characters")
    void shouldRejectSpecialCharacters() {
        // Given
        String invalidIfsc = "SBIN@123456";
        
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> IfscCode.of(invalidIfsc)
        );
        
        assertTrue(exception.getMessage().contains("Invalid IFSC code format"));
    }

    @Test
    @DisplayName("isValid() should return true for valid IFSC")
    void isValid_shouldReturnTrueForValidIfsc() {
        // Given
        String validIfsc = "SBIN0123456";
        
        // When & Then
        assertTrue(IfscCode.isValid(validIfsc));
    }

    @Test
    @DisplayName("isValid() should return false for invalid IFSC - wrong length")
    void isValid_shouldReturnFalseForInvalidLength() {
        // Given
        String invalidIfsc = "SBIN012345";
        
        // When & Then
        assertFalse(IfscCode.isValid(invalidIfsc));
    }

    @Test
    @DisplayName("isValid() should return false for invalid IFSC - missing reserved zero")
    void isValid_shouldReturnFalseForMissingReservedZero() {
        // Given
        String invalidIfsc = "SBIN1123456";
        
        // When & Then
        assertFalse(IfscCode.isValid(invalidIfsc));
    }

    @Test
    @DisplayName("isValid() should return false for null")
    void isValid_shouldReturnFalseForNull() {
        assertFalse(IfscCode.isValid(null));
    }

    @Test
    @DisplayName("isValid() should handle case insensitivity")
    void isValid_shouldHandleCaseInsensitivity() {
        assertTrue(IfscCode.isValid("sbin0123456"));
    }

    @Test
    @DisplayName("toString() should return IFSC code")
    void toString_shouldReturnIfscCode() {
        // Given
        IfscCode ifsc = IfscCode.of("SBIN0123456");
        
        // When & Then
        assertEquals("SBIN0123456", ifsc.toString());
    }

    @Test
    @DisplayName("toFormattedString() should return formatted representation")
    void toFormattedString_shouldReturnFormattedRepresentation() {
        // Given
        IfscCode ifsc = IfscCode.of("SBIN0123456");
        
        // When
        String formatted = ifsc.toFormattedString();
        
        // Then
        assertTrue(formatted.contains("SBIN"));
        assertTrue(formatted.contains("123456"));
        assertTrue(formatted.contains("Bank:"));
        assertTrue(formatted.contains("Branch:"));
    }

    @Test
    @DisplayName("Equality should work correctly")
    void equality_shouldWorkCorrectly() {
        // Given
        IfscCode ifsc1 = IfscCode.of("SBIN0123456");
        IfscCode ifsc2 = IfscCode.of("SBIN0123456");
        IfscCode ifsc3 = IfscCode.of("HDFC0001234");
        
        // Then
        assertEquals(ifsc1, ifsc2);
        assertNotEquals(ifsc1, ifsc3);
        assertEquals(ifsc1.hashCode(), ifsc2.hashCode());
    }

    @Test
    @DisplayName("Equality should handle case normalization")
    void equality_shouldHandleCaseNormalization() {
        // Given
        IfscCode ifsc1 = IfscCode.of("sbin0123456");
        IfscCode ifsc2 = IfscCode.of("SBIN0123456");
        
        // Then
        assertEquals(ifsc1, ifsc2);
    }

    @Test
    @DisplayName("ofUnchecked() should create IFSC without validation")
    void ofUnchecked_shouldCreateWithoutValidation() {
        // Given - this would normally fail validation
        String potentiallyInvalidIfsc = "SBIN0123456";
        
        // When
        IfscCode ifsc = IfscCode.ofUnchecked(potentiallyInvalidIfsc);
        
        // Then
        assertNotNull(ifsc);
        assertEquals("SBIN0123456", ifsc.getCode());
    }

    @Test
    @DisplayName("Should handle all major Indian banks")
    void shouldHandleMajorIndianBanks() {
        // Given - Major Indian bank IFSC codes
        String[] ifscCodes = {
            "SBIN0123456", // State Bank of India
            "HDFC0001234", // HDFC Bank
            "ICIC0001234", // ICICI Bank
            "PUNB0123456", // Punjab National Bank
            "BARB0123456", // Bank of Baroda
            "CNRB0001234", // Canara Bank
            "UBIN0123456", // Union Bank
            "AXIS0001234", // Axis Bank
            "KKBK0001234", // Kotak Mahindra Bank
            "YESB0001234"  // Yes Bank
        };
        
        // When & Then
        for (String ifscString : ifscCodes) {
            IfscCode ifsc = IfscCode.of(ifscString);
            assertNotNull(ifsc);
            assertEquals(11, ifsc.getCode().length());
            assertEquals('0', ifsc.getCode().charAt(4));
        }
    }
}
