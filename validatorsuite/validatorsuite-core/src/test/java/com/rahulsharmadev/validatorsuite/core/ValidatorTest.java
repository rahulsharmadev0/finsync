package com.rahulsharmadev.validatorsuite.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive test suite for Validator interface.
 * Tests atomic validators, composition, and execution behavior.
 */
@DisplayName("Validator Interface Tests")
class ValidatorTest {

    // ========================================
    // Test Validators (Reusable)
    // ========================================
    
    private static final Validator<String> NOT_EMPTY = value -> 
        value != null && !value.isEmpty()
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("value", "EMPTY", "Value cannot be empty"));
    
    private static final Validator<String> MIN_LENGTH_8 = value ->
        value != null && value.length() >= 8
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("value", "MIN_LENGTH", "Must be at least 8 characters"));
    
    private static final Validator<String> HAS_UPPERCASE = value ->
        value != null && value.matches(".*[A-Z].*")
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("value", "NO_UPPERCASE", "Must contain uppercase letter"));
    
    private static final Validator<String> HAS_DIGIT = value ->
        value != null && value.matches(".*\\d.*")
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("value", "NO_DIGIT", "Must contain a digit"));
    
    private static final Validator<Integer> POSITIVE = value ->
        value != null && value > 0
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("value", "NOT_POSITIVE", "Must be positive"));
    
    private static final Validator<Integer> LESS_THAN_100 = value ->
        value != null && value < 100
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("value", "TOO_LARGE", "Must be less than 100"));

    // ========================================
    // Single Validator Tests
    // ========================================
    
    @Nested
    @DisplayName("Single Validator Behavior")
    class SingleValidatorTests {
        
        @Test
        @DisplayName("Should succeed when value is valid")
        void shouldSucceedWhenValid() {
            ValidationResult result = NOT_EMPTY.validate("hello");
            
            assertTrue(result.isValid());
            assertFalse(result.hasErrors());
            assertTrue(result.getErrors().isEmpty());
        }
        
        @Test
        @DisplayName("Should fail when value is invalid")
        void shouldFailWhenInvalid() {
            ValidationResult result = NOT_EMPTY.validate("");
            
            assertFalse(result.isValid());
            assertTrue(result.hasErrors());
            assertEquals(1, result.getErrors().size());
            assertEquals("EMPTY", result.getErrors().get(0).getErrorCode());
        }
        
        @Test
        @DisplayName("Should handle null values")
        void shouldHandleNull() {
            ValidationResult result = NOT_EMPTY.validate(null);
            
            assertFalse(result.isValid());
            assertTrue(result.hasErrors());
        }
    }

    // ========================================
    // Validator.and() Tests (Fail-Fast)
    // ========================================
    
    @Nested
    @DisplayName("Validator.and() - Fail-Fast Composition")
    class AndCompositionTests {
        
        @Test
        @DisplayName("Should succeed when both validators pass")
        void shouldSucceedWhenBothPass() {
            Validator<String> combined = NOT_EMPTY.and(MIN_LENGTH_8);
            ValidationResult result = combined.validate("password");
            
            assertTrue(result.isValid());
            assertEquals(0, result.getErrors().size());
        }
        
        @Test
        @DisplayName("Should fail-fast on first validator failure")
        void shouldFailFastOnFirstValidatorFailure() {
            Validator<String> combined = NOT_EMPTY.and(MIN_LENGTH_8);
            ValidationResult result = combined.validate("");
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
            assertEquals("EMPTY", result.getErrors().get(0).getErrorCode());
            // MIN_LENGTH error should NOT be present (fail-fast)
        }
        
        @Test
        @DisplayName("Should fail on second validator if first passes")
        void shouldFailOnSecondValidatorIfFirstPasses() {
            Validator<String> combined = NOT_EMPTY.and(MIN_LENGTH_8);
            ValidationResult result = combined.validate("abc");
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
            assertEquals("MIN_LENGTH", result.getErrors().get(0).getErrorCode());
        }
        
        @Test
        @DisplayName("Should chain multiple validators with and()")
        void shouldChainMultipleValidators() {
            Validator<String> combined = NOT_EMPTY
                .and(MIN_LENGTH_8)
                .and(HAS_UPPERCASE)
                .and(HAS_DIGIT);
            
            // All pass
            ValidationResult result1 = combined.validate("Password123");
            assertTrue(result1.isValid());
            
            // First fails (empty)
            ValidationResult result2 = combined.validate("");
            assertFalse(result2.isValid());
            assertEquals(1, result2.getErrors().size());
            assertEquals("EMPTY", result2.getErrors().get(0).getErrorCode());
            
            // Second fails (too short)
            ValidationResult result3 = combined.validate("abc");
            assertFalse(result3.isValid());
            assertEquals(1, result3.getErrors().size());
            assertEquals("MIN_LENGTH", result3.getErrors().get(0).getErrorCode());
            
            // Third fails (no uppercase)
            ValidationResult result4 = combined.validate("password123");
            assertFalse(result4.isValid());
            assertEquals(1, result4.getErrors().size());
            assertEquals("NO_UPPERCASE", result4.getErrors().get(0).getErrorCode());
            
            // Fourth fails (no digit)
            ValidationResult result5 = combined.validate("Password");
            assertFalse(result5.isValid());
            assertEquals(1, result5.getErrors().size());
            assertEquals("NO_DIGIT", result5.getErrors().get(0).getErrorCode());
        }
        
        @Test
        @DisplayName("Should work with different types")
        void shouldWorkWithDifferentTypes() {
            Validator<Integer> combined = POSITIVE.and(LESS_THAN_100);
            
            assertTrue(combined.validate(50).isValid());
            assertFalse(combined.validate(-5).isValid());
            assertFalse(combined.validate(150).isValid());
        }
    }

    // ========================================
    // Validator.or() Tests (Short-Circuit)
    // ========================================
    
    @Nested
    @DisplayName("Validator.or() - Short-Circuit Alternative")
    class OrCompositionTests {
        
        @Test
        @DisplayName("Should succeed if first validator passes (short-circuit)")
        void shouldSucceedIfFirstPassesShortCircuit() {
            Validator<String> either = MIN_LENGTH_8.or(HAS_UPPERCASE);
            ValidationResult result = either.validate("password");
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should succeed if second validator passes")
        void shouldSucceedIfSecondPasses() {
            Validator<String> either = MIN_LENGTH_8.or(HAS_UPPERCASE);
            ValidationResult result = either.validate("ABC");
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should fail if both validators fail")
        void shouldFailIfBothFail() {
            Validator<String> either = MIN_LENGTH_8.or(HAS_UPPERCASE);
            ValidationResult result = either.validate("abc");
            
            assertFalse(result.isValid());
            // Should return the second validator's error
            assertEquals(1, result.getErrors().size());
            assertEquals("NO_UPPERCASE", result.getErrors().get(0).getErrorCode());
        }
        
        @Test
        @DisplayName("Should succeed if either validator passes")
        void shouldSucceedIfEitherPasses() {
            Validator<String> either = MIN_LENGTH_8.or(HAS_UPPERCASE);
            
            assertTrue(either.validate("password").isValid()); // MIN_LENGTH_8 passes
            assertTrue(either.validate("ABC").isValid()); // HAS_UPPERCASE passes
            assertTrue(either.validate("Password").isValid()); // Both pass
        }
    }

    // ========================================
    // Validator.transform() Tests
    // ========================================
    
    @Nested
    @DisplayName("Validator.transform() - Pre-Processing")
    class TransformTests {
        
        @Test
        @DisplayName("Should transform input before validation")
        void shouldTransformInputBeforeValidation() {
            // Create a validator that checks length >= 8
            // Transform by trimming first
            Validator<String> validator = MIN_LENGTH_8.transform(String::trim);
            
            ValidationResult result = validator.validate("  password  ");
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should work with type conversion")
        void shouldWorkWithTypeConversion() {
            // Validate integer, but accept string input
            Validator<String> stringPositive = POSITIVE.transform(Integer::parseInt);
            
            assertTrue(stringPositive.validate("42").isValid());
            assertFalse(stringPositive.validate("-5").isValid());
        }
        
        @Test
        @DisplayName("Should chain transformations")
        void shouldChainTransformations() {
            Validator<String> validator = MIN_LENGTH_8
                .transform((String s) -> s.trim())
                .transform(String::toLowerCase);
            
            ValidationResult result = validator.validate("  PASSWORD  ");
            assertTrue(result.isValid());
        }
    }

    // ========================================
    // Validator.withCleaner() Tests
    // ========================================
    
    @Nested
    @DisplayName("Validator.withCleaner() - Post-Processing")
    class WithCleanerTests {
        
        @Test
        @DisplayName("Should create ValidatingTransformer")
        void shouldCreateValidatingTransformer() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            assertNotNull(transformer);
        }
        
        @Test
        @DisplayName("Should validate then clean")
        void shouldValidateThenClean() {
            ValidatingTransformer<String> transformer = 
                MIN_LENGTH_8.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("  password  ");
            
            assertTrue(result.isValid());
            assertEquals("password", result.getValue());
        }
        
        @Test
        @DisplayName("Should not clean if validation fails")
        void shouldNotCleanIfValidationFails() {
            ValidatingTransformer<String> transformer = 
                MIN_LENGTH_8.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("abc");
            
            assertFalse(result.isValid());
            assertNull(result.getValue());
        }
    }

    // ========================================
    // Complex Composition Tests
    // ========================================
    
    @Nested
    @DisplayName("Complex Composition Scenarios")
    class ComplexCompositionTests {
        
        @Test
        @DisplayName("Should combine and() with or()")
        void shouldCombineAndWithOr() {
            // (NOT_EMPTY AND MIN_LENGTH_8) OR HAS_UPPERCASE
            Validator<String> complex = NOT_EMPTY.and(MIN_LENGTH_8).or(HAS_UPPERCASE);
            
            assertTrue(complex.validate("password").isValid()); // Passes first branch
            assertTrue(complex.validate("ABC").isValid()); // Passes second branch
            assertFalse(complex.validate("abc").isValid()); // Fails both
        }
        
        @Test
        @DisplayName("Should combine or() with and()")
        void shouldCombineOrWithAnd() {
            // (MIN_LENGTH_8 OR HAS_UPPERCASE) AND HAS_DIGIT
            Validator<String> complex = MIN_LENGTH_8.or(HAS_UPPERCASE).and(HAS_DIGIT);
            
            assertTrue(complex.validate("password123").isValid()); // Long + digit
            assertTrue(complex.validate("ABC123").isValid()); // Uppercase + digit
            assertFalse(complex.validate("password").isValid()); // No digit
        }
        
        @Test
        @DisplayName("Should create reusable validators")
        void shouldCreateReusableValidators() {
            Validator<String> strongPassword = NOT_EMPTY
                .and(MIN_LENGTH_8)
                .and(HAS_UPPERCASE)
                .and(HAS_DIGIT);
            
            // Use multiple times
            assertTrue(strongPassword.validate("Password123").isValid());
            assertFalse(strongPassword.validate("password").isValid());
            assertTrue(strongPassword.validate("PASSWORD123").isValid()); // Has uppercase and digit
            
            // Validator is immutable and reusable
            assertTrue(strongPassword.validate("MyPass456").isValid());
        }
    }

    // ========================================
    // Edge Cases
    // ========================================
    
    @Nested
    @DisplayName("Edge Cases")
    class EdgeCaseTests {
        
        @Test
        @DisplayName("Should handle null validators gracefully")
        void shouldHandleNullValidators() {
            Validator<String> validator = value -> ValidationResult.success();
            
            // This should not throw NPE
            assertDoesNotThrow(() -> {
                ValidationResult result = validator.validate(null);
                assertNotNull(result);
            });
        }
        
        @Test
        @DisplayName("Should handle empty string vs null")
        void shouldHandleEmptyStringVsNull() {
            ValidationResult emptyResult = NOT_EMPTY.validate("");
            ValidationResult nullResult = NOT_EMPTY.validate(null);
            
            assertFalse(emptyResult.isValid());
            assertFalse(nullResult.isValid());
        }
        
        @Test
        @DisplayName("Should preserve error messages through composition")
        void shouldPreserveErrorMessages() {
            Validator<String> combined = NOT_EMPTY.and(MIN_LENGTH_8);
            ValidationResult result = combined.validate("");
            
            assertEquals("Value cannot be empty", result.getErrors().get(0).getMessage());
        }
    }

    // ========================================
    // Performance Tests
    // ========================================
    
    @Nested
    @DisplayName("Performance Characteristics")
    class PerformanceTests {
        
        @Test
        @DisplayName("Should demonstrate fail-fast efficiency")
        void shouldDemonstrateFailFastEfficiency() {
            // Create an expensive validator
            Validator<String> expensive = value -> {
                // Simulate expensive operation
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return ValidationResult.success();
            };
            
            // With fail-fast, expensive validator should NOT run
            Validator<String> failFast = NOT_EMPTY.and(expensive);
            
            long start = System.currentTimeMillis();
            failFast.validate(""); // NOT_EMPTY fails first
            long duration = System.currentTimeMillis() - start;
            
            // Should be fast (< 5ms) because expensive validator didn't run
            assertTrue(duration < 5, 
                "Fail-fast should skip expensive validator. Duration: " + duration + "ms");
        }
    }
}
