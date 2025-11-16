package com.rahulsharmadev.validatorsuite.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive test suite for ValidatingTransformer.
 * Tests validation + transformation pipeline.
 */
@DisplayName("ValidatingTransformer Tests")
class ValidatingTransformerTest {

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
    
    private static final Validator<String> CARD_NUMBER_16_DIGITS = value ->
        value != null && value.replaceAll("[\\s-]", "").matches("\\d{16}")
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("cardNumber", "INVALID_CARD", "Card must be 16 digits"));
    
    private static final Validator<String> EMAIL_FORMAT = value ->
        value != null && value.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("email", "INVALID_EMAIL", "Invalid email format"));

    // ========================================
    // Basic Creation Tests
    // ========================================
    
    @Nested
    @DisplayName("Creation and Basic Usage")
    class CreationTests {
        
        @Test
        @DisplayName("Should create ValidatingTransformer with validator and cleaner")
        void shouldCreateWithValidatorAndCleaner() {
            ValidatingTransformer<String> transformer = 
                new ValidatingTransformer<>(NOT_EMPTY, String::trim);
            
            assertNotNull(transformer);
        }
        
        @Test
        @DisplayName("Should create ValidatingTransformer using withCleaner()")
        void shouldCreateUsingWithCleaner() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            assertNotNull(transformer);
        }
        
        @Test
        @DisplayName("Should create with identity transformation")
        void shouldCreateWithIdentityTransformation() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(s -> s);
            
            assertNotNull(transformer);
        }
    }

    // ========================================
    // validate() Tests (No Transformation)
    // ========================================
    
    @Nested
    @DisplayName("validate() - Validation Only")
    class ValidateOnlyTests {
        
        @Test
        @DisplayName("Should validate without transformation")
        void shouldValidateWithoutTransformation() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            ValidationResult result = transformer.validate("  hello  ");
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should fail validation without attempting transformation")
        void shouldFailValidationWithoutAttemptingTransformation() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            ValidationResult result = transformer.validate("");
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
        }
        
        @Test
        @DisplayName("Should use validate() to check validity only")
        void shouldUseValidateToCheckValidityOnly() {
            ValidatingTransformer<String> transformer = 
                MIN_LENGTH_8.withCleaner(String::toUpperCase);
            
            assertTrue(transformer.validate("password").isValid());
            assertFalse(transformer.validate("pass").isValid());
        }
    }

    // ========================================
    // validateAndTransform() Tests
    // ========================================
    
    @Nested
    @DisplayName("validateAndTransform() - Full Pipeline")
    class ValidateAndTransformTests {
        
        @Test
        @DisplayName("Should validate and transform on success")
        void shouldValidateAndTransformOnSuccess() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("  hello  ");
            
            assertTrue(result.isValid());
            assertEquals("hello", result.getValue());
        }
        
        @Test
        @DisplayName("Should not transform on validation failure")
        void shouldNotTransformOnValidationFailure() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("");
            
            assertFalse(result.isValid());
            assertNull(result.getValue());
        }
        
        @Test
        @DisplayName("Should apply transformation to valid input")
        void shouldApplyTransformationToValidInput() {
            ValidatingTransformer<String> transformer = 
                MIN_LENGTH_8.withCleaner(String::toUpperCase);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("password");
            
            assertTrue(result.isValid());
            assertEquals("PASSWORD", result.getValue());
        }
        
        @Test
        @DisplayName("Should return validation errors when invalid")
        void shouldReturnValidationErrorsWhenInvalid() {
            ValidatingTransformer<String> transformer = 
                MIN_LENGTH_8.withCleaner(String::toUpperCase);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("pass");
            
            assertFalse(result.isValid());
            assertEquals(1, result.getValidationResult().getErrors().size());
            assertEquals("MIN_LENGTH", result.getValidationResult().getErrors().get(0).getErrorCode());
        }
    }

    // ========================================
    // Result Object Tests
    // ========================================
    
    @Nested
    @DisplayName("Result Object")
    class ResultObjectTests {
        
        @Test
        @DisplayName("Result should indicate validity correctly")
        void resultShouldIndicateValidityCorrectly() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            assertTrue(transformer.validateAndTransform("hello").isValid());
            assertFalse(transformer.validateAndTransform("").isValid());
        }
        
        @Test
        @DisplayName("Result.getValue() should return transformed value on success")
        void resultGetValueShouldReturnTransformedValue() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("  hello  ");
            
            assertEquals("hello", result.getValue());
        }
        
        @Test
        @DisplayName("Result.getValue() should return null on failure")
        void resultGetValueShouldReturnNullOnFailure() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("");
            
            assertNull(result.getValue());
        }
        
        @Test
        @DisplayName("Result.getValidationResult() should return validation result")
        void resultGetValidationResultShouldReturnValidationResult() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("hello");
            
            assertNotNull(result.getValidationResult());
            assertTrue(result.getValidationResult().isValid());
        }
    }

    // ========================================
    // getValueOrThrow() Tests
    // ========================================
    
    @Nested
    @DisplayName("getValueOrThrow() - Auto-Throw")
    class GetValueOrThrowTests {
        
        @Test
        @DisplayName("Should return value when valid")
        void shouldReturnValueWhenValid() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            String result = transformer
                .validateAndTransform("  hello  ")
                .getValueOrThrow();
            
            assertEquals("hello", result);
        }
        
        @Test
        @DisplayName("Should throw ValidationException when invalid")
        void shouldThrowValidationExceptionWhenInvalid() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            assertThrows(ValidationException.class, () -> {
                transformer
                    .validateAndTransform("")
                    .getValueOrThrow();
            });
        }
        
        @Test
        @DisplayName("Thrown exception should contain validation errors")
        void thrownExceptionShouldContainValidationErrors() {
            ValidatingTransformer<String> transformer = 
                MIN_LENGTH_8.withCleaner(String::trim);
            
            try {
                transformer.validateAndTransform("abc").getValueOrThrow();
                fail("Should have thrown ValidationException");
            } catch (ValidationException e) {
                assertFalse(e.getValidationResult().isValid());
                assertEquals(1, e.getValidationResult().getErrors().size());
                assertEquals("MIN_LENGTH", e.getValidationResult().getErrors().get(0).getErrorCode());
            }
        }
    }

    // ========================================
    // Common Use Cases
    // ========================================
    
    @Nested
    @DisplayName("Common Use Cases")
    class CommonUseCasesTests {
        
        @Test
        @DisplayName("Use Case: Card Number Cleaning")
        void useCaseCardNumberCleaning() {
            ValidatingTransformer<String> cardTransformer = 
                CARD_NUMBER_16_DIGITS.withCleaner(card -> card.replaceAll("[\\s-]", ""));
            
            ValidatingTransformer.Result<String> result = 
                cardTransformer.validateAndTransform("4532-1111-2222-3333");
            
            assertTrue(result.isValid());
            assertEquals("4532111122223333", result.getValue());
        }
        
        @Test
        @DisplayName("Use Case: Email Normalization")
        void useCaseEmailNormalization() {
            // Need to validate AFTER trimming, not before
            Validator<String> emailValidatorWithTrim = value ->
                EMAIL_FORMAT.validate(value.trim());
            
            ValidatingTransformer<String> emailTransformer = 
                emailValidatorWithTrim.withCleaner(email -> email.toLowerCase().trim());
            
            ValidatingTransformer.Result<String> result = 
                emailTransformer.validateAndTransform("  JOHN@EXAMPLE.COM  ");
            
            assertTrue(result.isValid());
            assertEquals("john@example.com", result.getValue());
        }
        
        @Test
        @DisplayName("Use Case: Password Trimming")
        void useCasePasswordTrimming() {
            ValidatingTransformer<String> passwordTransformer = 
                MIN_LENGTH_8.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                passwordTransformer.validateAndTransform("  Password123  ");
            
            assertTrue(result.isValid());
            assertEquals("Password123", result.getValue());
        }
        
        @Test
        @DisplayName("Use Case: Username Normalization")
        void useCaseUsernameNormalization() {
            Validator<String> usernameValidator = value ->
                value != null && value.trim().matches("^[a-zA-Z0-9_]+$")
                    ? ValidationResult.success()
                    : ValidationResult.failure(new ValidationError("username", "INVALID", "Invalid username"));
            
            ValidatingTransformer<String> usernameTransformer = 
                usernameValidator.withCleaner(username -> username.toLowerCase().trim());
            
            ValidatingTransformer.Result<String> result = 
                usernameTransformer.validateAndTransform("  JohnDoe123  ");
            
            assertTrue(result.isValid());
            assertEquals("johndoe123", result.getValue());
        }
    }

    // ========================================
    // Complex Transformations
    // ========================================
    
    @Nested
    @DisplayName("Complex Transformations")
    class ComplexTransformationsTests {
        
        @Test
        @DisplayName("Should chain multiple transformations")
        void shouldChainMultipleTransformations() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(s -> s.trim().toLowerCase().replaceAll("\\s+", "_"));
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("  Hello World  ");
            
            assertTrue(result.isValid());
            assertEquals("hello_world", result.getValue());
        }
        
        @Test
        @DisplayName("Should handle complex cleaning logic")
        void shouldHandleComplexCleaningLogic() {
            ValidatingTransformer<String> transformer = 
                CARD_NUMBER_16_DIGITS.withCleaner(card -> {
                    String cleaned = card.replaceAll("[\\s-]", "");
                    // Mask all but last 4 digits
                    if (cleaned.length() == 16) {
                        return "************" + cleaned.substring(12);
                    }
                    return cleaned;
                });
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("4532-1111-2222-3333");
            
            assertTrue(result.isValid());
            assertEquals("************3333", result.getValue());
        }
        
        @Test
        @DisplayName("Should apply conditional transformation")
        void shouldApplyConditionalTransformation() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(s -> {
                    String trimmed = s.trim();
                    return trimmed.length() > 10 
                        ? trimmed.substring(0, 10) + "..." 
                        : trimmed;
                });
            
            ValidatingTransformer.Result<String> longResult = 
                transformer.validateAndTransform("This is a very long string");
            ValidatingTransformer.Result<String> shortResult = 
                transformer.validateAndTransform("Short");
            
            assertTrue(longResult.isValid());
            assertEquals("This is a ...", longResult.getValue());
            
            assertTrue(shortResult.isValid());
            assertEquals("Short", shortResult.getValue());
        }
    }

    // ========================================
    // Integration with ValidatorChain
    // ========================================
    
    @Nested
    @DisplayName("Integration with ValidatorChain")
    class ValidatorChainIntegrationTests {
        
        @Test
        @DisplayName("Should work with ValidatorChain")
        void shouldWorkWithValidatorChain() {
            Validator<String> passwordPolicy = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .failFast();
            
            ValidatingTransformer<String> transformer = 
                passwordPolicy.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("  Password123  ");
            
            assertTrue(result.isValid());
            assertEquals("Password123", result.getValue());
        }
        
        @Test
        @DisplayName("Should handle ValidatorChain failures")
        void shouldHandleValidatorChainFailures() {
            Validator<String> passwordPolicy = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .failFast();
            
            ValidatingTransformer<String> transformer = 
                passwordPolicy.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("pass");
            
            assertFalse(result.isValid());
            assertNull(result.getValue());
        }
    }

    // ========================================
    // Edge Cases
    // ========================================
    
    @Nested
    @DisplayName("Edge Cases")
    class EdgeCaseTests {
        
        @Test
        @DisplayName("Should handle null input")
        void shouldHandleNullInput() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform(null);
            
            assertFalse(result.isValid());
            assertNull(result.getValue());
        }
        
        @Test
        @DisplayName("Should handle empty string")
        void shouldHandleEmptyString() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(String::trim);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("");
            
            assertFalse(result.isValid());
            assertNull(result.getValue());
        }
        
        @Test
        @DisplayName("Should handle identity transformation")
        void shouldHandleIdentityTransformation() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(s -> s);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("hello");
            
            assertTrue(result.isValid());
            assertEquals("hello", result.getValue());
        }
        
        @Test
        @DisplayName("Should handle transformation that returns null")
        void shouldHandleTransformationThatReturnsNull() {
            ValidatingTransformer<String> transformer = 
                NOT_EMPTY.withCleaner(s -> null);
            
            ValidatingTransformer.Result<String> result = 
                transformer.validateAndTransform("hello");
            
            assertTrue(result.isValid());
            assertNull(result.getValue()); // Transformation returned null
        }
    }

    // ========================================
    // Performance and Efficiency
    // ========================================
    
    @Nested
    @DisplayName("Performance and Efficiency")
    class PerformanceTests {
        
        @Test
        @DisplayName("Should not execute cleaner if validation fails")
        void shouldNotExecuteCleanerIfValidationFails() {
            final boolean[] cleanerExecuted = {false};
            
            ValidatingTransformer<String> transformer = 
                MIN_LENGTH_8.withCleaner(s -> {
                    cleanerExecuted[0] = true;
                    return s.trim();
                });
            
            transformer.validateAndTransform("abc"); // Fails validation
            
            assertFalse(cleanerExecuted[0], "Cleaner should not run if validation fails");
        }
        
        @Test
        @DisplayName("Should execute cleaner only if validation succeeds")
        void shouldExecuteCleanerOnlyIfValidationSucceeds() {
            final boolean[] cleanerExecuted = {false};
            
            ValidatingTransformer<String> transformer = 
                MIN_LENGTH_8.withCleaner(s -> {
                    cleanerExecuted[0] = true;
                    return s.trim();
                });
            
            transformer.validateAndTransform("password"); // Passes validation
            
            assertTrue(cleanerExecuted[0], "Cleaner should run if validation succeeds");
        }
    }

    // ========================================
    // Real-World Scenarios
    // ========================================
    
    @Nested
    @DisplayName("Real-World Scenarios")
    class RealWorldScenariosTests {
        
        @Test
        @DisplayName("Scenario: Credit Card Processing")
        void scenarioCreditCardProcessing() {
            ValidatingTransformer<String> cardProcessor = 
                CARD_NUMBER_16_DIGITS.withCleaner(card -> {
                    String cleaned = card.replaceAll("[\\s-]", "");
                    // Remove spaces and dashes for storage
                    return cleaned;
                });
            
            // User input with various formats
            String userInput1 = "4532-1111-2222-3333";
            String userInput2 = "4532 1111 2222 3333";
            String userInput3 = "4532111122223333";
            
            assertEquals("4532111122223333", cardProcessor.validateAndTransform(userInput1).getValue());
            assertEquals("4532111122223333", cardProcessor.validateAndTransform(userInput2).getValue());
            assertEquals("4532111122223333", cardProcessor.validateAndTransform(userInput3).getValue());
        }
        
        @Test
        @DisplayName("Scenario: User Registration Form")
        void scenarioUserRegistrationForm() {
            // Validate after trimming
            Validator<String> emailValidatorWithTrim = value ->
                EMAIL_FORMAT.validate(value.trim());
            
            ValidatingTransformer<String> emailProcessor = 
                emailValidatorWithTrim.withCleaner(email -> email.toLowerCase().trim());
            
            ValidatingTransformer<String> usernameProcessor = 
                NOT_EMPTY.withCleaner(username -> username.toLowerCase().trim());
            
            // Process user inputs
            String cleanEmail = emailProcessor
                .validateAndTransform("  JOHN@EXAMPLE.COM  ")
                .getValueOrThrow();
            
            String cleanUsername = usernameProcessor
                .validateAndTransform("  JohnDoe  ")
                .getValueOrThrow();
            
            assertEquals("john@example.com", cleanEmail);
            assertEquals("johndoe", cleanUsername);
        }
        
        @Test
        @DisplayName("Scenario: API Input Sanitization")
        void scenarioApiInputSanitization() {
            ValidatingTransformer<String> inputSanitizer = 
                NOT_EMPTY.withCleaner(input -> 
                    input.trim()
                         .replaceAll("<", "&lt;")
                         .replaceAll(">", "&gt;")
                );
            
            String sanitized = inputSanitizer
                .validateAndTransform("  <script>alert('xss')</script>  ")
                .getValueOrThrow();
            
            assertEquals("&lt;script&gt;alert('xss')&lt;/script&gt;", sanitized);
        }
    }
}
