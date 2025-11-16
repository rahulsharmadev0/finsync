package com.rahulsharmadev.validatorsuite.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test suite for ValidationResult.of() concise API.
 * Verifies the new streamlined validator creation syntax.
 */
@DisplayName("ValidationResult Concise API Tests")
class ValidationResultConciseApiTest {

    @Nested
    @DisplayName("of(condition, error) - Two Parameter API")
    class TwoParameterApiTests {
        
        @Test
        @DisplayName("Should return success when condition is true")
        void shouldReturnSuccessWhenConditionTrue() {
            ValidationError error = new ValidationError("field", "CODE", "Message");
            ValidationResult result = ValidationResult.of(true, error);
            
            assertTrue(result.isValid());
            assertFalse(result.hasErrors());
            assertEquals(0, result.getErrors().size());
        }
        
        @Test
        @DisplayName("Should return failure when condition is false")
        void shouldReturnFailureWhenConditionFalse() {
            ValidationError error = new ValidationError("field", "CODE", "Message");
            ValidationResult result = ValidationResult.of(false, error);
            
            assertFalse(result.isValid());
            assertTrue(result.hasErrors());
            assertEquals(1, result.getErrors().size());
            assertEquals(error, result.getErrors().get(0));
        }
        
        @Test
        @DisplayName("Should use singleton for success case")
        void shouldUseSingletonForSuccess() {
            ValidationError error = new ValidationError("field", "CODE", "Message");
            ValidationResult result1 = ValidationResult.of(true, error);
            ValidationResult result2 = ValidationResult.of(true, error);
            
            assertSame(result1, result2);
            assertSame(ValidationResult.success(), result1);
        }
    }
    
    @Nested
    @DisplayName("of(condition, field, errorCode, message) - Four Parameter API")
    class FourParameterApiTests {
        
        @Test
        @DisplayName("Should return success when condition is true")
        void shouldReturnSuccessWhenConditionTrue() {
            ValidationResult result = ValidationResult.of(true, "field", "CODE", "Message");
            
            assertTrue(result.isValid());
            assertFalse(result.hasErrors());
        }
        
        @Test
        @DisplayName("Should return failure with correct error when condition is false")
        void shouldReturnFailureWhenConditionFalse() {
            ValidationResult result = ValidationResult.of(false, "email", "INVALID", "Email is invalid");
            
            assertFalse(result.isValid());
            assertTrue(result.hasErrors());
            assertEquals(1, result.getErrors().size());
            
            ValidationError error = result.getErrors().get(0);
            assertEquals("email", error.getField());
            assertEquals("INVALID", error.getErrorCode());
            assertEquals("Email is invalid", error.getMessage());
        }
        
        @Test
        @DisplayName("Should handle null field")
        void shouldHandleNullField() {
            ValidationResult result = ValidationResult.of(false, null, "CODE", "Object-level error");
            
            assertFalse(result.isValid());
            ValidationError error = result.getErrors().get(0);
            assertNull(error.getField());
        }
        
        @Test
        @DisplayName("Should use singleton for success case")
        void shouldUseSingletonForSuccess() {
            ValidationResult result1 = ValidationResult.of(true, "field1", "CODE1", "Message1");
            ValidationResult result2 = ValidationResult.of(true, "field2", "CODE2", "Message2");
            
            assertSame(result1, result2);
            assertSame(ValidationResult.success(), result1);
        }
    }
    
    @Nested
    @DisplayName("Real-World Validator Examples")
    class RealWorldValidatorTests {
        
        @Test
        @DisplayName("Email validator using concise API")
        void emailValidatorConciseApi() {
            Validator<String> emailValidator = email -> ValidationResult.of(
                email != null && email.contains("@"),
                "email", "INVALID_FORMAT", "Email must contain @"
            );
            
            // Valid email
            ValidationResult valid = emailValidator.validate("test@example.com");
            assertTrue(valid.isValid());
            
            // Invalid email
            ValidationResult invalid = emailValidator.validate("invalid-email");
            assertFalse(invalid.isValid());
            assertEquals("Email must contain @", invalid.getFirstErrorMessage());
        }
        
        @Test
        @DisplayName("Age validator using concise API")
        void ageValidatorConciseApi() {
            Validator<Integer> ageValidator = age -> ValidationResult.of(
                age != null && age >= 18,
                "age", "UNDERAGE", "Must be 18 or older"
            );
            
            // Valid age
            assertTrue(ageValidator.validate(25).isValid());
            
            // Invalid age
            ValidationResult invalid = ageValidator.validate(15);
            assertFalse(invalid.isValid());
            assertEquals("Must be 18 or older", invalid.getFirstErrorMessage());
        }
        
        @Test
        @DisplayName("String length validator using concise API")
        void lengthValidatorConciseApi() {
            Validator<String> minLength = value -> ValidationResult.of(
                value != null && value.length() >= 8,
                "password", "MIN_LENGTH", "Must be at least 8 characters"
            );
            
            assertTrue(minLength.validate("12345678").isValid());
            assertFalse(minLength.validate("123").isValid());
        }
        
        @Test
        @DisplayName("Not empty validator using concise API")
        void notEmptyValidatorConciseApi() {
            Validator<String> notEmpty = value -> ValidationResult.of(
                value != null && !value.isEmpty(),
                "value", "EMPTY", "Value cannot be empty"
            );
            
            assertTrue(notEmpty.validate("test").isValid());
            assertFalse(notEmpty.validate("").isValid());
            assertFalse(notEmpty.validate(null).isValid());
        }
    }
    
    @Nested
    @DisplayName("Validator Composition with Concise API")
    class CompositionTests {
        
        @Test
        @DisplayName("Should compose validators created with concise API")
        void shouldComposeValidators() {
            Validator<String> notEmpty = value -> ValidationResult.of(
                value != null && !value.isEmpty(),
                "value", "EMPTY", "Value cannot be empty"
            );
            
            Validator<String> minLength = value -> ValidationResult.of(
                value != null && value.length() >= 8,
                "value", "MIN_LENGTH", "Must be at least 8 characters"
            );
            
            Validator<String> combined = notEmpty.and(minLength);
            
            // Both pass
            assertTrue(combined.validate("12345678").isValid());
            
            // First fails
            assertFalse(combined.validate("").isValid());
            
            // Second fails
            assertFalse(combined.validate("123").isValid());
        }
        
        @Test
        @DisplayName("Should use in ValidatorChain")
        void shouldUseInValidatorChain() {
            Validator<String> notEmpty = value -> ValidationResult.of(
                value != null && !value.isEmpty(),
                "password", "EMPTY", "Password cannot be empty"
            );
            
            Validator<String> minLength = value -> ValidationResult.of(
                value != null && value.length() >= 8,
                "password", "MIN_LENGTH", "Password must be at least 8 characters"
            );
            
            Validator<String> hasUpper = value -> ValidationResult.of(
                value != null && value.matches(".*[A-Z].*"),
                "password", "NO_UPPERCASE", "Password must contain uppercase"
            );
            
            ValidatorChain<String> chain = ValidatorChain.<String>of()
                .add(notEmpty)
                .add(minLength)
                .add(hasUpper)
                .failFast();
            
            // All pass
            assertTrue(chain.validate("Password123").isValid());
            
            // Fails
            ValidationResult result = chain.validate("pass");
            assertFalse(result.isValid());
            assertTrue(result.getErrors().size() > 0);
        }
    }
    
    @Nested
    @DisplayName("Performance and Memory Tests")
    class PerformanceTests {
        
        @Test
        @DisplayName("Should reuse singleton for multiple success validations")
        void shouldReuseSingleton() {
            Validator<String> validator = value -> ValidationResult.of(
                true, // Always valid
                "field", "CODE", "Message"
            );
            
            ValidationResult r1 = validator.validate("test1");
            ValidationResult r2 = validator.validate("test2");
            ValidationResult r3 = validator.validate("test3");
            
            // All should be the same singleton instance
            assertSame(r1, r2);
            assertSame(r2, r3);
            assertSame(ValidationResult.success(), r1);
        }
        
        @Test
        @DisplayName("Should create new instances for failures")
        void shouldCreateNewInstancesForFailures() {
            Validator<String> validator = value -> ValidationResult.of(
                false, // Always invalid
                "field", "CODE", "Message"
            );
            
            ValidationResult r1 = validator.validate("test1");
            ValidationResult r2 = validator.validate("test2");
            
            // Failures should be different instances (contain state)
            assertNotSame(r1, r2);
            assertFalse(r1.isValid());
            assertFalse(r2.isValid());
        }
    }
    
    @Nested
    @DisplayName("Comparison: Old vs New API")
    class ApiComparisonTests {
        
        @Test
        @DisplayName("Old verbose API should work identically to new concise API")
        void oldVsNewApiComparison() {
            // Old verbose style
            Validator<String> oldStyle = value -> 
                value != null && !value.isEmpty()
                    ? ValidationResult.success()
                    : ValidationResult.failure(
                        new ValidationError("value", "EMPTY", "Value cannot be empty")
                    );
            
            // New concise style
            Validator<String> newStyle = value -> ValidationResult.of(
                value != null && !value.isEmpty(),
                "value", "EMPTY", "Value cannot be empty"
            );
            
            // Both should produce identical results
            String[] testValues = {"valid", "", null, "test123"};
            
            for (String testValue : testValues) {
                ValidationResult oldResult = oldStyle.validate(testValue);
                ValidationResult newResult = newStyle.validate(testValue);
                
                assertEquals(oldResult.isValid(), newResult.isValid());
                assertEquals(oldResult.hasErrors(), newResult.hasErrors());
                
                if (oldResult.hasErrors()) {
                    assertEquals(
                        oldResult.getFirstErrorMessage(), 
                        newResult.getFirstErrorMessage()
                    );
                }
            }
        }
    }
}
