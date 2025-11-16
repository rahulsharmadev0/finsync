package com.rahulsharmadev.validatorsuite.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive test suite for ValidatorChain.
 * Tests pipeline building, fail-fast/fail-over modes, and reusability.
 */
@DisplayName("ValidatorChain Tests")
class ValidatorChainTest {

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
    
    private static final Validator<String> HAS_LOWERCASE = value ->
        value != null && value.matches(".*[a-z].*")
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("value", "NO_LOWERCASE", "Must contain lowercase letter"));
    
    private static final Validator<String> HAS_DIGIT = value ->
        value != null && value.matches(".*\\d.*")
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("value", "NO_DIGIT", "Must contain a digit"));
    
    private static final Validator<String> HAS_SPECIAL_CHAR = value ->
        value != null && value.matches(".*[!@#$%^&*].*")
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("value", "NO_SPECIAL", "Must contain special character"));

    // ========================================
    // Basic Chain Building
    // ========================================
    
    @Nested
    @DisplayName("Chain Building")
    class ChainBuildingTests {
        
        @Test
        @DisplayName("Should create empty chain")
        void shouldCreateEmptyChain() {
            ValidatorChain<String> chain = ValidatorChain.of();
            
            assertNotNull(chain);
            assertTrue(chain.isEmpty());
            assertEquals(0, chain.size());
        }
        
        @Test
        @DisplayName("Should add validators to chain")
        void shouldAddValidatorsToChain() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE);
            
            assertEquals(3, chain.size());
            assertFalse(chain.isEmpty());
        }
        
        @Test
        @DisplayName("Should handle null validator gracefully")
        void shouldHandleNullValidator() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(null) // Should be ignored
                .add(MIN_LENGTH_8);
            
            assertEquals(2, chain.size());
        }
        
        @Test
        @DisplayName("Should chain fluently")
        void shouldChainFluently() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .failFast();
            
            assertNotNull(chain);
            assertEquals(3, chain.size());
        }
    }

    // ========================================
    // Fail-Fast Mode Tests
    // ========================================
    
    @Nested
    @DisplayName("Fail-Fast Mode (Stop on First Error)")
    class FailFastTests {
        
        @Test
        @DisplayName("Should succeed when all validators pass")
        void shouldSucceedWhenAllPass() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .failFast();
            
            ValidationResult result = chain.validate("Password");
            
            assertTrue(result.isValid());
            assertEquals(0, result.getErrors().size());
        }
        
        @Test
        @DisplayName("Should stop on first error in fail-fast mode")
        void shouldStopOnFirstErrorInFailFast() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .failFast();
            
            ValidationResult result = chain.validate("abc"); // Fails at MIN_LENGTH
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
            assertEquals("MIN_LENGTH", result.getErrors().get(0).getErrorCode());
            // HAS_UPPERCASE and HAS_DIGIT should NOT run
        }
        
        @Test
        @DisplayName("Should stop immediately on first validator failure")
        void shouldStopImmediatelyOnFirstFailure() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .failFast();
            
            ValidationResult result = chain.validate(""); // Fails at NOT_EMPTY
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
            assertEquals("EMPTY", result.getErrors().get(0).getErrorCode());
        }
        
        @Test
        @DisplayName("Should return only first error even with multiple potential failures")
        void shouldReturnOnlyFirstError() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .add(HAS_SPECIAL_CHAR)
                .failFast();
            
            ValidationResult result = chain.validate("abc"); // Would fail 4 validators
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
            // Only MIN_LENGTH error (first to fail after NOT_EMPTY passes)
            assertEquals("MIN_LENGTH", result.getErrors().get(0).getErrorCode());
        }
        
        @Test
        @DisplayName("Should use fail-fast by default when failFast() is called")
        void shouldUseFailFastByDefault() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .failFast();
            
            ValidationResult result = chain.validate("abc");
            
            assertEquals(1, result.getErrors().size());
        }
    }

    // ========================================
    // Fail-Over Mode Tests
    // ========================================
    
    @Nested
    @DisplayName("Fail-Over Mode (Collect All Errors)")
    class FailOverTests {
        
        @Test
        @DisplayName("Should collect all errors in fail-over mode")
        void shouldCollectAllErrorsInFailOver() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .failOver();
            
            ValidationResult result = chain.validate("abc"); // Fails 3 validators
            
            assertFalse(result.isValid());
            assertEquals(3, result.getErrors().size());
            
            // Verify all errors are present
            assertTrue(result.getErrors().stream()
                .anyMatch(e -> e.getErrorCode().equals("MIN_LENGTH")));
            assertTrue(result.getErrors().stream()
                .anyMatch(e -> e.getErrorCode().equals("NO_UPPERCASE")));
            assertTrue(result.getErrors().stream()
                .anyMatch(e -> e.getErrorCode().equals("NO_DIGIT")));
        }
        
        @Test
        @DisplayName("Should execute all validators even if early ones fail")
        void shouldExecuteAllValidatorsEvenIfEarlyFail() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_LOWERCASE)
                .add(HAS_DIGIT)
                .add(HAS_SPECIAL_CHAR)
                .failOver();
            
            ValidationResult result = chain.validate("ABC"); // Fails 4 validators
            
            assertFalse(result.isValid());
            assertEquals(4, result.getErrors().size());
            
            // All errors should be present
            assertTrue(result.getErrors().stream()
                .anyMatch(e -> e.getErrorCode().equals("MIN_LENGTH")));
            assertTrue(result.getErrors().stream()
                .anyMatch(e -> e.getErrorCode().equals("NO_LOWERCASE")));
            assertTrue(result.getErrors().stream()
                .anyMatch(e -> e.getErrorCode().equals("NO_DIGIT")));
            assertTrue(result.getErrors().stream()
                .anyMatch(e -> e.getErrorCode().equals("NO_SPECIAL")));
        }
        
        @Test
        @DisplayName("Should succeed when all validators pass in fail-over mode")
        void shouldSucceedWhenAllPassInFailOver() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .failOver();
            
            ValidationResult result = chain.validate("Password123");
            
            assertTrue(result.isValid());
            assertEquals(0, result.getErrors().size());
        }
        
        @Test
        @DisplayName("Should provide complete error feedback in fail-over mode")
        void shouldProvideCompleteErrorFeedback() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .add(HAS_SPECIAL_CHAR)
                .failOver();
            
            ValidationResult result = chain.validate("password");
            
            assertFalse(result.isValid());
            assertEquals(3, result.getErrors().size()); // Missing: uppercase, digit, special
            
            // User gets complete feedback about all issues
            result.getErrors().forEach(error -> 
                assertNotNull(error.getMessage())
            );
        }
    }

    // ========================================
    // Default Behavior (No explicit mode)
    // ========================================
    
    @Nested
    @DisplayName("Default Behavior (No Explicit Mode)")
    class DefaultBehaviorTests {
        
        @Test
        @DisplayName("Should default to fail-over when no mode specified")
        void shouldDefaultToFailOver() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT);
            // No .failFast() or .failOver() called
            
            ValidationResult result = chain.validate("abc");
            
            assertFalse(result.isValid());
            // Default should collect all errors (fail-over)
            assertEquals(3, result.getErrors().size());
        }
    }

    // ========================================
    // Mode Switching Tests
    // ========================================
    
    @Nested
    @DisplayName("Mode Switching")
    class ModeSwitchingTests {
        
        @Test
        @DisplayName("Should switch from fail-fast to fail-over")
        void shouldSwitchFromFailFastToFailOver() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .failFast()
                .failOver(); // Override
            
            ValidationResult result = chain.validate("abc");
            
            assertEquals(3, result.getErrors().size()); // Fail-over behavior
        }
        
        @Test
        @DisplayName("Should switch from fail-over to fail-fast")
        void shouldSwitchFromFailOverToFailFast() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .failOver()
                .failFast(); // Override
            
            ValidationResult result = chain.validate("abc");
            
            assertEquals(1, result.getErrors().size()); // Fail-fast behavior
        }
    }

    // ========================================
    // Validator Interface Compatibility
    // ========================================
    
    @Nested
    @DisplayName("Validator Interface Compatibility")
    class ValidatorInterfaceTests {
        
        @Test
        @DisplayName("ValidatorChain should implement Validator interface")
        void shouldImplementValidatorInterface() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8);
            
            // Should be assignable to Validator<T>
            Validator<String> validator = chain;
            assertNotNull(validator);
        }
        
        @Test
        @DisplayName("Should be usable anywhere Validator is expected")
        void shouldBeUsableAnywhereValidatorExpected() {
            Validator<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .failFast();
            
            ValidationResult result = chain.validate("password");
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should be composable with other validators")
        void shouldBeComposableWithOtherValidators() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .failFast();
            
            // Compose with another validator using and()
            Validator<String> composed = chain.and(HAS_UPPERCASE);
            
            assertTrue(composed.validate("Password").isValid());
            assertFalse(composed.validate("password").isValid());
        }
    }

    // ========================================
    // Reusability Tests
    // ========================================
    
    @Nested
    @DisplayName("Reusability")
    class ReusabilityTests {
        
        @Test
        @DisplayName("Should be reusable across multiple validations")
        void shouldBeReusableAcrossMultipleValidations() {
            Validator<String> strongPassword = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .failFast();
            
            // Use multiple times
            assertTrue(strongPassword.validate("Password123").isValid());
            assertFalse(strongPassword.validate("password").isValid());
            assertFalse(strongPassword.validate("PASSWORD").isValid());
            assertTrue(strongPassword.validate("MyPass456").isValid());
            
            // Chain is immutable and reusable
            assertEquals(4, ((ValidatorChain<String>) strongPassword).size());
        }
        
        @Test
        @DisplayName("Should create domain-specific validators")
        void shouldCreateDomainSpecificValidators() {
            // Create a reusable password validator
            Validator<String> passwordPolicy = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_LOWERCASE)
                .add(HAS_DIGIT)
                .add(HAS_SPECIAL_CHAR)
                .failOver(); // Collect all issues
            
            // Use in different contexts
            ValidationResult result1 = passwordPolicy.validate("Pass123!");
            assertTrue(result1.isValid());
            
            ValidationResult result2 = passwordPolicy.validate("password");
            assertFalse(result2.isValid());
            assertEquals(3, result2.getErrors().size()); // Missing: uppercase, digit, special
        }
    }

    // ========================================
    // Edge Cases
    // ========================================
    
    @Nested
    @DisplayName("Edge Cases")
    class EdgeCaseTests {
        
        @Test
        @DisplayName("Should handle empty chain gracefully")
        void shouldHandleEmptyChain() {
            ValidatorChain<String> chain = ValidatorChain.of();
            ValidationResult result = chain.validate("anything");
            
            assertTrue(result.isValid());
            assertEquals(0, result.getErrors().size());
        }
        
        @Test
        @DisplayName("Should handle null input")
        void shouldHandleNullInput() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .failFast();
            
            ValidationResult result = chain.validate(null);
            
            assertFalse(result.isValid());
        }
        
        @Test
        @DisplayName("Should handle single validator in chain")
        void shouldHandleSingleValidator() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .failFast();
            
            assertTrue(chain.validate("hello").isValid());
            assertFalse(chain.validate("").isValid());
        }
        
        @Test
        @DisplayName("Should preserve error order in fail-over mode")
        void shouldPreserveErrorOrderInFailOver() {
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .failOver();
            
            ValidationResult result = chain.validate("abc");
            
            // Errors should be in the order validators were added
            assertEquals("MIN_LENGTH", result.getErrors().get(0).getErrorCode());
            assertEquals("NO_UPPERCASE", result.getErrors().get(1).getErrorCode());
            assertEquals("NO_DIGIT", result.getErrors().get(2).getErrorCode());
        }
    }

    // ========================================
    // Complex Scenarios
    // ========================================
    
    @Nested
    @DisplayName("Complex Scenarios")
    class ComplexScenarioTests {
        
        @Test
        @DisplayName("Should build complex validation pipeline")
        void shouldBuildComplexValidationPipeline() {
            Validator<String> enterprisePassword = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_LOWERCASE)
                .add(HAS_DIGIT)
                .add(HAS_SPECIAL_CHAR)
                .add(value -> value.length() <= 128 
                    ? ValidationResult.success()
                    : ValidationResult.failure(new ValidationError("value", "TOO_LONG", "Max 128 characters")))
                .failOver();
            
            ValidationResult result = enterprisePassword.validate("Pass123!@#");
            assertTrue(result.isValid());
            
            ValidationResult failed = enterprisePassword.validate("abc");
            assertFalse(failed.isValid());
            assertEquals(4, failed.getErrors().size());
        }
        
        @Test
        @DisplayName("Should combine multiple chains")
        void shouldCombineMultipleChains() {
            ValidatorChain<String> basicChecks = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .failFast();
            
            ValidatorChain<String> complexityChecks = ValidatorChain.<String>of()
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .add(HAS_SPECIAL_CHAR)
                .failOver();
            
            // Combine using and()
            Validator<String> fullValidation = basicChecks.and(complexityChecks);
            
            assertTrue(fullValidation.validate("Password123!").isValid());
            assertFalse(fullValidation.validate("pass").isValid());
        }
    }

    // ========================================
    // Performance Tests
    // ========================================
    
    @Nested
    @DisplayName("Performance Characteristics")
    class PerformanceTests {
        
        @Test
        @DisplayName("Fail-fast should be faster than fail-over for early failures")
        void failFastShouldBeFaster() {
            ValidatorChain<String> failFast = ValidatorChain.<String>of()
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .add(HAS_SPECIAL_CHAR)
                .failFast();
            
            ValidatorChain<String> failOver = ValidatorChain.<String>of()
                .add(MIN_LENGTH_8)
                .add(HAS_UPPERCASE)
                .add(HAS_DIGIT)
                .add(HAS_SPECIAL_CHAR)
                .failOver();
            
            String input = "abc"; // Fails first validator
            
            // Fail-fast should execute 1 validator
            ValidationResult fastResult = failFast.validate(input);
            assertEquals(1, fastResult.getErrors().size());
            
            // Fail-over should execute all 4 validators
            ValidationResult overResult = failOver.validate(input);
            assertEquals(4, overResult.getErrors().size());
        }
    }
}
