package com.rahulsharmadev.validatorsuite.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive test suite for ValidatorSuite.
 * Tests multi-field validation, workflow building, and contextual validation.
 */
@DisplayName("ValidatorSuite Tests")
class ValidatorSuiteTest {

    // ========================================
    // Test Data Models
    // ========================================
    
    static class User {
        private String username;
        private String email;
        private String password;
        private Integer age;
        private boolean premium;
        
        public User(String username, String email, String password, Integer age, boolean premium) {
            this.username = username;
            this.email = email;
            this.password = password;
            this.age = age;
            this.premium = premium;
        }
        
        public String getUsername() { return username; }
        public String getEmail() { return email; }
        public String getPassword() { return password; }
        public Integer getAge() { return age; }
        public boolean isPremium() { return premium; }
    }

    // ========================================
    // Test Validators (Reusable)
    // ========================================
    
    private static final Validator<String> NOT_EMPTY = value -> 
        value != null && !value.isEmpty()
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("field", "EMPTY", "Cannot be empty"));
    
    private static final Validator<String> EMAIL_FORMAT = value ->
        value != null && value.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("field", "INVALID_EMAIL", "Invalid email format"));
    
    private static final Validator<String> MIN_LENGTH_8 = value ->
        value != null && value.length() >= 8
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("field", "MIN_LENGTH", "Must be at least 8 characters"));
    
    private static final Validator<String> USERNAME_FORMAT = value ->
        value != null && value.matches("^[a-zA-Z0-9_]+$")
            ? ValidationResult.success()
            : ValidationResult.failure(new ValidationError("field", "INVALID_USERNAME", "Only alphanumeric and underscore allowed"));

    // ========================================
    // Basic Usage Tests
    // ========================================
    
    @Nested
    @DisplayName("Basic Usage")
    class BasicUsageTests {
        
        @Test
        @DisplayName("Should create ValidatorSuite with checkAll()")
        void shouldCreateWithCheckAll() {
            User user = new User("john_doe", "john@example.com", "Password123", 25, false);
            ValidatorSuite<User> suite = ValidatorSuite.checkAll(user);
            
            assertNotNull(suite);
            assertSame(user, suite.getTarget());
        }
        
        @Test
        @DisplayName("Should validate single field successfully")
        void shouldValidateSingleFieldSuccessfully() {
            User user = new User("john_doe", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .on("username").with(username -> NOT_EMPTY.validate(user.getUsername()))
                .result();
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should validate multiple fields")
        void shouldValidateMultipleFields() {
            User user = new User("john_doe", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .on("username").with(u -> NOT_EMPTY.validate(u.getUsername()))
                .on("email").with(u -> EMAIL_FORMAT.validate(u.getEmail()))
                .on("password").with(u -> MIN_LENGTH_8.validate(u.getPassword()))
                .result();
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should fail when field validation fails")
        void shouldFailWhenFieldValidationFails() {
            User user = new User("", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .on("username").with(u -> NOT_EMPTY.validate(u.getUsername()))
                .result();
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
        }
    }

    // ========================================
    // onField() Tests
    // ========================================
    
    @Nested
    @DisplayName("onField() - Field Extraction")
    class OnFieldTests {
        
        @Test
        @DisplayName("Should extract and validate field")
        void shouldExtractAndValidateField() {
            User user = new User("john_doe", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, NOT_EMPTY)
                .result();
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should validate multiple fields using onField()")
        void shouldValidateMultipleFieldsUsingOnField() {
            User user = new User("john_doe", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, NOT_EMPTY)
                .onField("email", User::getEmail, EMAIL_FORMAT)
                .onField("password", User::getPassword, MIN_LENGTH_8)
                .result();
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should fail when extracted field is invalid")
        void shouldFailWhenExtractedFieldInvalid() {
            User user = new User("", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, NOT_EMPTY)
                .result();
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
        }
    }

    // ========================================
    // when() and whenField() Tests
    // ========================================
    
    @Nested
    @DisplayName("when() and whenField() - Predicate Validation")
    class PredicateValidationTests {
        
        @Test
        @DisplayName("Should validate using when() predicate")
        void shouldValidateUsingWhenPredicate() {
            User user = new User("john_doe", "john@example.com", "Password123", 17, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .when(u -> u.getAge() >= 18, "UNDERAGE", "Must be 18 or older")
                .result();
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
            assertEquals("UNDERAGE", result.getErrors().get(0).getErrorCode());
        }
        
        @Test
        @DisplayName("Should pass when predicate succeeds")
        void shouldPassWhenPredicateSucceeds() {
            User user = new User("john_doe", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .when(u -> u.getAge() >= 18, "UNDERAGE", "Must be 18 or older")
                .result();
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should validate using whenField() predicate")
        void shouldValidateUsingWhenFieldPredicate() {
            User user = new User("john_doe", "john@example.com", "Password123", 17, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .on("age")
                .whenField(User::getAge, age -> age >= 18, "UNDERAGE", "Must be 18 or older")
                .result();
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
            assertEquals("age", result.getErrors().get(0).getField());
        }
        
        @Test
        @DisplayName("Should combine whenField() with other validations")
        void shouldCombineWhenFieldWithOtherValidations() {
            User user = new User("john_doe", "invalid-email", "Pass123", 17, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("email", User::getEmail, EMAIL_FORMAT)
                .on("age").whenField(User::getAge, age -> age >= 18, "UNDERAGE", "Must be 18+")
                .result();
            
            assertFalse(result.isValid());
            assertEquals(2, result.getErrors().size());
        }
    }

    // ========================================
    // doValidate() - Conditional Validation
    // ========================================
    
    @Nested
    @DisplayName("doValidate() - Conditional Validation")
    class ConditionalValidationTests {
        
        @Test
        @DisplayName("Should execute validation when condition is true")
        void shouldExecuteValidationWhenConditionTrue() {
            User premiumUser = new User("john_doe", "john@example.com", "Password123", 25, true);
            
            ValidationResult result = ValidatorSuite.checkAll(premiumUser)
                .doValidate(
                    User::isPremium,
                    suite -> suite.on("premium").when(
                        u -> u.getAge() >= 21,
                        "PREMIUM_AGE",
                        "Premium users must be 21+"
                    )
                )
                .result();
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should skip validation when condition is false")
        void shouldSkipValidationWhenConditionFalse() {
            User regularUser = new User("john_doe", "john@example.com", "Password123", 17, false);
            
            ValidationResult result = ValidatorSuite.checkAll(regularUser)
                .doValidate(
                    User::isPremium,
                    suite -> suite.on("premium").when(
                        u -> u.getAge() >= 21,
                        "PREMIUM_AGE",
                        "Premium users must be 21+"
                    )
                )
                .result();
            
            assertTrue(result.isValid()); // Skipped because not premium
        }
        
        @Test
        @DisplayName("Should fail conditional validation when inner validation fails")
        void shouldFailConditionalValidationWhenInnerFails() {
            User premiumUser = new User("john_doe", "john@example.com", "Password123", 17, true);
            
            ValidationResult result = ValidatorSuite.checkAll(premiumUser)
                .doValidate(
                    User::isPremium,
                    suite -> suite.on("premium").when(
                        u -> u.getAge() >= 21,
                        "PREMIUM_AGE",
                        "Premium users must be 21+"
                    )
                )
                .result();
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
        }
    }

    // ========================================
    // Fail-Over Behavior (Always Collects All Errors)
    // ========================================
    
    @Nested
    @DisplayName("Fail-Over Behavior (Always Collects All Errors)")
    class FailOverBehaviorTests {
        
        @Test
        @DisplayName("Should collect all errors from multiple fields")
        void shouldCollectAllErrorsFromMultipleFields() {
            User user = new User("", "invalid-email", "pass", 17, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, NOT_EMPTY)
                .onField("email", User::getEmail, EMAIL_FORMAT)
                .onField("password", User::getPassword, MIN_LENGTH_8)
                .on("age").whenField(User::getAge, age -> age >= 18, "UNDERAGE", "Must be 18+")
                .result();
            
            assertFalse(result.isValid());
            assertEquals(4, result.getErrors().size());
            
            // All errors should be present
            assertTrue(result.getErrors().stream()
                .anyMatch(e -> e.getErrorCode().equals("EMPTY")));
            assertTrue(result.getErrors().stream()
                .anyMatch(e -> e.getErrorCode().equals("INVALID_EMAIL")));
            assertTrue(result.getErrors().stream()
                .anyMatch(e -> e.getErrorCode().equals("MIN_LENGTH")));
            assertTrue(result.getErrors().stream()
                .anyMatch(e -> e.getErrorCode().equals("UNDERAGE")));
        }
        
        @Test
        @DisplayName("Should continue validation after first error")
        void shouldContinueValidationAfterFirstError() {
            User user = new User("", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, NOT_EMPTY)
                .onField("email", User::getEmail, EMAIL_FORMAT)
                .onField("password", User::getPassword, MIN_LENGTH_8)
                .result();
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
            // Email and password validations still ran (no fail-fast)
        }
        
        @Test
        @DisplayName("ValidatorSuite should NEVER fail-fast")
        void shouldNeverFailFast() {
            User user = new User("", "invalid", "p", 10, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, NOT_EMPTY)
                .onField("email", User::getEmail, EMAIL_FORMAT)
                .onField("password", User::getPassword, MIN_LENGTH_8)
                .on("age").whenField(User::getAge, age -> age >= 18, "UNDERAGE", "Must be 18+")
                .result();
            
            // Should collect ALL 4 errors (fail-over behavior)
            assertEquals(4, result.getErrors().size());
        }
    }

    // ========================================
    // putError() - Manual Error Addition
    // ========================================
    
    @Nested
    @DisplayName("putError() - Manual Error Addition")
    class ManualErrorTests {
        
        @Test
        @DisplayName("Should add manual error")
        void shouldAddManualError() {
            User user = new User("john_doe", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .on("custom").putError("CUSTOM_ERROR", "Custom error message")
                .result();
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
            assertEquals("CUSTOM_ERROR", result.getErrors().get(0).getErrorCode());
        }
        
        @Test
        @DisplayName("Should combine manual errors with validation errors")
        void shouldCombineManualErrorsWithValidationErrors() {
            User user = new User("", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, NOT_EMPTY)
                .on("business").putError("BUSINESS_RULE", "Business rule violated")
                .result();
            
            assertFalse(result.isValid());
            assertEquals(2, result.getErrors().size());
        }
    }

    // ========================================
    // checkAllNonNull() Tests
    // ========================================
    
    @Nested
    @DisplayName("checkAllNonNull() - Null Check")
    class NonNullCheckTests {
        
        @Test
        @DisplayName("Should accept non-null target")
        void shouldAcceptNonNullTarget() {
            User user = new User("john_doe", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAllNonNull(user, "User")
                .onField("username", User::getUsername, NOT_EMPTY)
                .result();
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should fail when target is null")
        void shouldFailWhenTargetNull() {
            ValidationResult result = ValidatorSuite.checkAllNonNull(null, "User")
                .result();
            
            assertFalse(result.isValid());
            assertEquals(1, result.getErrors().size());
            assertTrue(result.getErrors().get(0).getErrorCode().contains("NULL_USER"));
        }
        
        @Test
        @DisplayName("Should not execute further validations if target is null")
        void shouldNotExecuteFurtherValidationsIfTargetNull() {
            ValidationResult result = ValidatorSuite.checkAllNonNull(null, "User")
                .on("username").with(u -> NOT_EMPTY.validate("something"))
                .result();
            
            assertFalse(result.isValid());
            // Only NULL error, no other validations ran
            assertEquals(1, result.getErrors().size());
        }
    }

    // ========================================
    // Field Tracking Tests
    // ========================================
    
    @Nested
    @DisplayName("Field Tracking")
    class FieldTrackingTests {
        
        @Test
        @DisplayName("Should track field name in errors")
        void shouldTrackFieldNameInErrors() {
            User user = new User("", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .on("username").with(u -> NOT_EMPTY.validate(u.getUsername()))
                .result();
            
            assertFalse(result.isValid());
            // Field name should be tracked (though validator might override it)
            assertNotNull(result.getErrors().get(0).getField());
        }
        
        @Test
        @DisplayName("Should track multiple field names")
        void shouldTrackMultipleFieldNames() {
            User user = new User("", "invalid", "pass", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, NOT_EMPTY)
                .onField("email", User::getEmail, EMAIL_FORMAT)
                .onField("password", User::getPassword, MIN_LENGTH_8)
                .result();
            
            assertFalse(result.isValid());
            assertEquals(3, result.getErrors().size());
        }
    }

    // ========================================
    // Complex Workflow Tests
    // ========================================
    
    @Nested
    @DisplayName("Complex Workflow Scenarios")
    class ComplexWorkflowTests {
        
        @Test
        @DisplayName("Should validate complex multi-field workflow")
        void shouldValidateComplexMultiFieldWorkflow() {
            User user = new User("john_doe", "john@example.com", "Password123", 25, true);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, NOT_EMPTY.and(USERNAME_FORMAT))
                .onField("email", User::getEmail, EMAIL_FORMAT)
                .onField("password", User::getPassword, MIN_LENGTH_8)
                .on("age").whenField(User::getAge, age -> age >= 18, "UNDERAGE", "Must be 18+")
                .doValidate(
                    User::isPremium,
                    suite -> suite.when(
                        u -> u.getAge() >= 21,
                        "PREMIUM_AGE",
                        "Premium users must be 21+"
                    )
                )
                .result();
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should collect all errors in complex workflow")
        void shouldCollectAllErrorsInComplexWorkflow() {
            User user = new User("john-doe", "invalid-email", "pass", 17, true);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, USERNAME_FORMAT)
                .onField("email", User::getEmail, EMAIL_FORMAT)
                .onField("password", User::getPassword, MIN_LENGTH_8)
                .on("age").whenField(User::getAge, age -> age >= 18, "UNDERAGE", "Must be 18+")
                .doValidate(
                    User::isPremium,
                    suite -> suite.when(
                        u -> u.getAge() >= 21,
                        "PREMIUM_AGE",
                        "Premium users must be 21+"
                    )
                )
                .result();
            
            assertFalse(result.isValid());
            // Should have 5 errors: username format, email, password, age, premium age
            assertEquals(5, result.getErrors().size());
        }
    }

    // ========================================
    // Integration with ValidatorChain
    // ========================================
    
    @Nested
    @DisplayName("Integration with ValidatorChain")
    class ValidatorChainIntegrationTests {
        
        @Test
        @DisplayName("Should use ValidatorChain within ValidatorSuite")
        void shouldUseValidatorChainWithinSuite() {
            Validator<String> passwordPolicy = ValidatorChain.<String>of()
                .add(NOT_EMPTY)
                .add(MIN_LENGTH_8)
                .failOver();
            
            User user = new User("john_doe", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("password", User::getPassword, passwordPolicy)
                .result();
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should collect errors from ValidatorChain in fail-over mode")
        void shouldCollectErrorsFromValidatorChainFailOver() {
            Validator<String> passwordPolicy = ValidatorChain.<String>of()
                .add(MIN_LENGTH_8)
                .add(value -> value.matches(".*[A-Z].*")
                    ? ValidationResult.success()
                    : ValidationResult.failure(new ValidationError("password", "NO_UPPERCASE", "Need uppercase")))
                .failOver();
            
            User user = new User("john_doe", "john@example.com", "pass", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("password", User::getPassword, passwordPolicy)
                .result();
            
            assertFalse(result.isValid());
            assertEquals(2, result.getErrors().size()); // MIN_LENGTH + NO_UPPERCASE
        }
    }

    // ========================================
    // Edge Cases
    // ========================================
    
    @Nested
    @DisplayName("Edge Cases")
    class EdgeCaseTests {
        
        @Test
        @DisplayName("Should handle empty validation suite")
        void shouldHandleEmptyValidationSuite() {
            User user = new User("john_doe", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user).result();
            
            assertTrue(result.isValid());
        }
        
        @Test
        @DisplayName("Should handle all validations passing")
        void shouldHandleAllValidationsPassing() {
            User user = new User("john_doe", "john@example.com", "Password123", 25, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, NOT_EMPTY)
                .onField("email", User::getEmail, EMAIL_FORMAT)
                .onField("password", User::getPassword, MIN_LENGTH_8)
                .result();
            
            assertTrue(result.isValid());
            assertEquals(0, result.getErrors().size());
        }
        
        @Test
        @DisplayName("Should handle all validations failing")
        void shouldHandleAllValidationsFailing() {
            User user = new User("", "invalid", "pass", 17, false);
            
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, NOT_EMPTY)
                .onField("email", User::getEmail, EMAIL_FORMAT)
                .onField("password", User::getPassword, MIN_LENGTH_8)
                .on("age").whenField(User::getAge, age -> age >= 18, "UNDERAGE", "Must be 18+")
                .result();
            
            assertFalse(result.isValid());
            assertEquals(4, result.getErrors().size());
        }
    }
}
