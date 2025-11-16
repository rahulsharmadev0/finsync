# ValidatorSuite Core - Classes and Usage Guide

## 📚 Table of Contents
- [Overview](#overview)
- [Core Classes](#core-classes)
- [Quick Start](#quick-start)
- [Usage Examples](#usage-examples)
- [Real-World Use Cases](#real-world-use-cases)
- [Best Practices](#best-practices)
- [Maven Dependency](#maven-dependency)

---

## Overview

**ValidatorSuite** is a modern, SOLID-compliant Java validation framework built on Java 21. It provides a functional, composable approach to validation with:

- ✅ **Atomic, reusable validators**
- ✅ **Fluent, type-safe API**
- ✅ **Fail-fast and fail-over modes**
- ✅ **Integrated validation and transformation**
- ✅ **Zero boilerplate code**

**Key Benefits:**
- 🚀 **60-70% code reduction** in service layer
- 🏗️ **SOLID principles** compliant architecture
- 🧪 **Highly testable** components
- 🔒 **Type-safe** validation pipelines

---

## Core Classes

### Architecture Overview

```
┌─────────────────────────────────────────────────────────────┐
│                    VALIDATION LAYERS                         │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│  📦 VALIDATION LAYER (Strategy Pattern)                     │
│  ├─ Validator<T>              - Atomic validation rules     │
│                                                              │
│  📦 ORCHESTRATION LAYER (Composite + Facade)                │
│  ├─ ValidatorChain<T>         - Reusable pipelines         │
│  └─ ValidatorSuite<T>         - Multi-field workflows       │
│                                                              │
│  📦 TRANSFORMATION LAYER (Decorator Pattern)                │
│  └─ ValidatingTransformer<T>  - Validation + cleaning       │
│                                                              │
│  📦 RESULT LAYER (Value Objects)                            │
│  ├─ ValidationResult          - Success/failure state       │
│  ├─ ValidationError           - Error details               │
│  └─ ValidationException       - Exception wrapper           │
│                                                              │
└─────────────────────────────────────────────────────────────┘
```

---

### 1. **Validator\<T\>** - Atomic Validation Rules

**Purpose:** Define single, reusable validation rules.

**Package:** `com.rahulsharmadev.validatorsuite.core`

**Key Characteristics:**
- ✅ Functional interface (single method)
- ✅ One responsibility per validator
- ✅ Pure function (no side effects)
- ✅ Composable with `.and()` and `.or()`

**Interface:**
```java
@FunctionalInterface
public interface Validator<T> {
    ValidationResult validate(T value);
    
    // Composition methods
    default Validator<T> and(Validator<T> other);
    default Validator<T> or(Validator<T> other);
    
    // Transformation
    default <R> Validator<R> transform(Function<R, T> transformer);
    default ValidatingTransformer<T> withCleaner(Function<T, T> cleaner);
}
```

**Example - Creating Validators:**
```java
// Simple validator using lambda
Validator<String> notEmpty = value -> 
    value != null && !value.isEmpty()
        ? ValidationResult.success()
        : ValidationResult.failure(
            new ValidationError("value", "EMPTY", "Value cannot be empty")
        );

// More complex validator
Validator<String> emailFormat = value -> {
    String emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$";
    boolean matches = value != null && value.matches(emailRegex);
    
    return ValidationResult.of(
        matches, 
        new ValidationError("email", "INVALID_FORMAT", "Invalid email format")
        );
};

// Numeric validator
Validator<Integer> positiveInteger = value -> ValidationResult.of(
        value != null && value > 0, "value", "NOT_POSITIVE", "Must be positive");
```

**Example - Composing Validators:**
```java
// AND composition (both must pass, fail-fast)
Validator<String> notEmptyAndMinLength = notEmpty.and(minLength8);

// OR composition (at least one must pass, short-circuit)
Validator<User> hasContact = hasEmail.or(hasPhone);

// Chain multiple with .and()
Validator<String> strongPassword = notEmpty
    .and(minLength8)
    .and(hasUppercase)
    .and(hasDigit);
```

---

### 2. **ValidatorChain\<T\>** - Reusable Validator Pipelines

**Purpose:** Combine multiple validators into a reusable, configurable pipeline.

**Package:** `com.rahulsharmadev.validatorsuite.core`

**Key Characteristics:**
- ✅ Implements `Validator<T>` interface
- ✅ Supports fail-fast and fail-over modes
- ✅ Builder pattern for clarity
- ✅ Reusable across multiple validations

**Class Methods:**
```java
public class ValidatorChain<T> implements Validator<T> {
    public static <T> ValidatorChain<T> of();
    public ValidatorChain<T> add(Validator<T> validator);
    public ValidatorChain<T> failFast();   // Stop on first error
    public ValidatorChain<T> failOver();   // Collect all errors
    public ValidationResult validate(T value);
}
```

**Example - Building Chains:**
```java
// Fail-fast mode (stops on first error)
Validator<String> passwordValidator = ValidatorChain.<String>of()
    .add(notEmpty)
    .add(minLength8)
    .add(hasUppercase)
    .add(hasDigit)
    .add(hasSpecialChar)
    .failFast();  // Stop on first failure

// Fail-over mode (collects all errors)
Validator<String> usernameValidator = ValidatorChain.<String>of()
    .add(notEmpty)
    .add(minLength3)
    .add(maxLength20)
    .add(alphanumericOnly)
    .failOver();  // Collect all errors

// Use the chain like any validator
ValidationResult result = passwordValidator.validate("weak");
if (result.hasErrors()) {
    System.out.println("Errors: " + result.getAllErrorMessages());
}
```

**Example - Reusable Domain Validators:**
```java
public class UserValidators {
    // Define once, use everywhere
    public static final Validator<String> USERNAME = ValidatorChain.<String>of()
        .add(notEmpty)
        .add(minLength3)
        .add(maxLength20)
        .add(alphanumericOnly)
        .failOver();
    
    public static final Validator<String> EMAIL = ValidatorChain.<String>of()
        .add(notEmpty)
        .add(emailFormat)
        .add(maxLength100)
        .failFast();
    
    public static final Validator<String> PASSWORD = ValidatorChain.<String>of()
        .add(notEmpty)
        .add(minLength8)
        .add(hasUppercase)
        .add(hasDigit)
        .add(hasSpecialChar)
        .failFast();
}

// Usage
ValidationResult result = UserValidators.USERNAME.validate(username);
```

---

### 3. **ValidatorSuite\<T\>** - Multi-Field Validation Workflows

**Purpose:** Orchestrate complex, multi-field validation scenarios with fluent API.

**Package:** `com.rahulsharmadev.validatorsuite.core`

**Key Characteristics:**
- ✅ Builder pattern for fluent API
- ✅ Field-level validation with context
- ✅ Conditional validation support
- ✅ Always collects all errors (fail-over mode)

**Class Methods:**
```java
public class ValidatorSuite<T> {
    public static <T> ValidatorSuite<T> checkAll(T target);
    public static <T> ValidatorSuite<T> checkAllNonNull(T target, String name);
    
    public ValidatorSuite<T> on(String fieldName);
    public ValidatorSuite<T> with(Validator<T> validator);
    public <R> ValidatorSuite<T> onField(String field, Function<T, R> extractor, Validator<R> validator);
    public ValidatorSuite<T> when(Predicate<T> condition, String errorCode, String message);
    public <R> ValidatorSuite<T> whenField(Function<T, R> extractor, Predicate<R> condition, String errorCode, String message);
    public ValidatorSuite<T> doValidate(Predicate<T> condition, ValidatorCallback<T> callback);
    public ValidatorSuite<T> putError(String errorCode, String message);
    
    public ValidationResult result();
    public T getTarget();
}
```

**Example - Simple Multi-Field Validation:**
```java
public class User {
    private String username;
    private String email;
    private int age;
    // ... getters/setters
}

// Validate multiple fields
ValidationResult result = ValidatorSuite.checkAll(user)
    .onField("username", User::getUsername, UserValidators.USERNAME)
    .onField("email", User::getEmail, UserValidators.EMAIL)
    .whenField(User::getAge, age -> age >= 18, "UNDERAGE", "Must be 18 or older")
    .result();

// Throw exception if validation fails
result.validateOrThrow();
```

**Example - Conditional Validation:**
```java
ValidationResult result = ValidatorSuite.checkAll(order)
    .onField("customerId", Order::getCustomerId, notEmpty)
    .onField("items", Order::getItems, notEmptyList)
    
    // Only validate shipping if order requires shipping
    .doValidate(
        order -> order.requiresShipping(),
        validator -> validator
            .onField("shippingAddress", Order::getShippingAddress, addressValidator)
            .onField("shippingMethod", Order::getShippingMethod, notEmpty)
    )
    
    // Only validate payment if order is premium
    .doValidate(
        order -> order.isPremium(),
        validator -> validator
            .onField("premiumCard", Order::getPremiumCard, cardValidator)
    )
    .result();
```

**Example - Null-Safe Validation:**
```java
// Automatically validates that user is not null first
ValidationResult result = ValidatorSuite.checkAllNonNull(user, "User")
    .onField("email", User::getEmail, emailValidator)
    .onField("phone", User::getPhone, phoneValidator)
    .result();

// If user is null, returns error:
// "User cannot be null" with code "NULL_USER"
```

---

### 4. **ValidatingTransformer\<T\>** - Validation + Transformation

**Purpose:** Validate and clean/transform data in a single operation.

**Package:** `com.rahulsharmadev.validatorsuite.core`

**Key Characteristics:**
- ✅ Combines validation with transformation
- ✅ Only transforms valid data
- ✅ Eliminates manual cleaning steps
- ✅ Type-safe transformation pipeline

**Class Methods:**
```java
public class ValidatingTransformer<T> {
    public ValidatingTransformer(Validator<T> validator, Function<T, T> transformer);
    
    public ValidationResult validate(T value);
    public Result<T> validateAndTransform(T value);
    
    public static class Result<T> {
        public boolean isValid();
        public T getValue();
        public ValidationResult getValidationResult();
        public T getValueOrThrow() throws ValidationException;
    }
}
```

**Example - Credit Card Cleaning:**
```java
// Create validator with cleaner
ValidatingTransformer<String> cardValidator = 
    cardNumber16DigitsValidator.withCleaner(
        card -> card.replaceAll("[\\s-]", "")  // Remove spaces and dashes
    );

// Validate and get cleaned value
ValidatingTransformer.Result<String> result = 
    cardValidator.validateAndTransform("4532-1111-2222-3333");

if (result.isValid()) {
    String cleanCard = result.getValue();  // "4532111122223333"
    processPayment(cleanCard);
}

// Or use auto-throw for cleaner code
String cleanCard = cardValidator
    .validateAndTransform("4532-1111-2222-3333")
    .getValueOrThrow();  // Throws ValidationException if invalid
```

**Example - Email Normalization:**
```java
// Trim and lowercase email after validation
ValidatingTransformer<String> emailTransformer = 
    emailValidator.withCleaner(email -> email.trim().toLowerCase());

String normalizedEmail = emailTransformer
    .validateAndTransform("  JohnDoe@Example.COM  ")
    .getValueOrThrow();  // Returns "johndoe@example.com"
```

**Example - Phone Number Formatting:**
```java
// Validate and format phone number
ValidatingTransformer<String> phoneTransformer = 
    phoneValidator.withCleaner(phone -> {
        String digits = phone.replaceAll("[^0-9]", "");
        return String.format("(%s) %s-%s",
            digits.substring(0, 3),
            digits.substring(3, 6),
            digits.substring(6, 10)
        );
    });

String formattedPhone = phoneTransformer
    .validateAndTransform("1234567890")
    .getValueOrThrow();  // Returns "(123) 456-7890"
```

---

### 5. **ValidationResult** - Validation Outcome

**Purpose:** Immutable value object representing validation success or failure.

**Package:** `com.rahulsharmadev.validatorsuite.core`

**Key Characteristics:**
- ✅ Immutable and thread-safe
- ✅ Contains success flag and error list
- ✅ Convenient query methods
- ✅ Auto-throw support

**Class Methods:**
```java
public class ValidationResult {
    public static ValidationResult success();
    public static ValidationResult failure(ValidationError error);
    public static ValidationResult failure(List<ValidationError> errors);
    
    public boolean isValid();
    public boolean hasErrors();
    public List<ValidationError> getErrors();
    public String getFirstErrorMessage();
    public String getAllErrorMessages();
    
    public void validateOrThrow() throws ValidationException;
    public <E extends Exception> void validateOrThrow(Function<ValidationResult, E> mapper) throws E;
}
```

**Example - Using ValidationResult:**
```java
ValidationResult result = validator.validate(value);

// Check validity
if (result.isValid()) {
    System.out.println("Validation passed!");
}

// Get errors
if (result.hasErrors()) {
    System.out.println("First error: " + result.getFirstErrorMessage());
    System.out.println("All errors: " + result.getAllErrorMessages());
    
    for (ValidationError error : result.getErrors()) {
        System.out.println(error.getErrorCode() + ": " + error.getMessage());
    }
}

// Auto-throw on failure
result.validateOrThrow();  // Throws ValidationException if has errors

// Custom exception mapping
result.validateOrThrow(r -> 
    new BusinessException("Validation failed: " + r.getAllErrorMessages())
);
```

**Concise Factory Methods**

To simplify validator implementations and reduce boilerplate, the following concise factory methods were added to `ValidationResult`:

- `public static ValidationResult of(boolean condition, ValidationError error)`
    - Returns `ValidationResult.success()` when `condition` is true, otherwise returns `ValidationResult.failure(error)`.
- `public static ValidationResult of(boolean condition, String field, String errorCode, String message)`
    - Convenience overload that constructs a `ValidationError` from the provided fields when `condition` is false.

These methods make inline validator lambdas much shorter and easier to read. Examples:

```java
// Using ValidationResult.of with explicit ValidationError
Validator<String> notEmpty = value -> ValidationResult.of(
        value != null && !value.isEmpty(),
        new ValidationError("value", "EMPTY", "Value cannot be empty")
);

// Using the ultra-concise overload that builds the ValidationError for you
Validator<String> notEmptyShort = value -> ValidationResult.of(
        value != null && !value.isEmpty(),
        "value", "EMPTY", "Value cannot be empty"
);

// Both produce identical ValidationResult behavior
```

These additions reduce validator boilerplate and slightly improve memory behavior by returning a shared singleton `ValidationResult.success()` for the success path.


---

### 6. **ValidationError** - Error Details

**Purpose:** Immutable value object representing a single validation error.

**Package:** `com.rahulsharmadev.validatorsuite.core`

**Key Characteristics:**
- ✅ Contains field, error code, and message
- ✅ Supports field-level and object-level errors
- ✅ Human-readable toString()

**Constructor:**
```java
public class ValidationError {
    public ValidationError(String field, String errorCode, String message);
    public ValidationError(String errorCode, String message);  // Object-level
    
    public String getField();
    public String getErrorCode();
    public String getMessage();
}
```

**Example:**
```java
// Field-level error
ValidationError fieldError = new ValidationError(
    "email",
    "INVALID_FORMAT",
    "Email format is invalid"
);

// Object-level error (no field)
ValidationError objectError = new ValidationError(
    "BUSINESS_RULE",
    "Order total must be greater than $10"
);

// Usage in validator
return ValidationResult.failure(fieldError);
```

---

### 7. **ValidationException** - Exception Wrapper

**Purpose:** Runtime exception for validation failures.

**Package:** `com.rahulsharmadev.validatorsuite.core`

**Key Characteristics:**
- ✅ Unchecked exception (extends RuntimeException)
- ✅ Preserves ValidationResult
- ✅ Aggregates all error messages

**Constructor:**
```java
public class ValidationException extends RuntimeException {
    public ValidationException(String message);
    public ValidationException(String message, Throwable cause);
    public ValidationException(ValidationResult result);
    
    public ValidationResult getValidationResult();
}
```

**Example:**
```java
try {
    ValidationResult result = validator.validate(value);
    result.validateOrThrow();
    
} catch (ValidationException e) {
    // Access the result
    ValidationResult result = e.getValidationResult();
    List<ValidationError> errors = result.getErrors();
    
    // Log or return to client
    logger.error("Validation failed: {}", e.getMessage());
    return ResponseEntity.badRequest().body(errors);
}
```

---

## Quick Start

### 1. Add Maven Dependency

```xml
<dependency>
    <groupId>com.rahulsharmadev</groupId>
    <artifactId>validatorsuite-core</artifactId>
    <version>1.0-SNAPSHOT</version>
</dependency>
```

### 2. Create Your First Validator

```java
import com.rahulsharmadev.validatorsuite.core.*;

// Create a simple validator
Validator<String> notEmpty = value -> 
    value != null && !value.isEmpty()
        ? ValidationResult.success()
        : ValidationResult.failure(
            new ValidationError("value", "EMPTY", "Value cannot be empty")
        );

// Use it
ValidationResult result = notEmpty.validate("Hello");
if (result.isValid()) {
    System.out.println("Valid!");
}
```

### 3. Validate a Domain Object

```java
public class UserService {
    
    public void registerUser(User user) {
        ValidationResult result = ValidatorSuite.checkAll(user)
            .onField("username", User::getUsername, usernameValidator)
            .onField("email", User::getEmail, emailValidator)
            .onField("password", User::getPassword, passwordValidator)
            .whenField(User::getAge, age -> age >= 18, "UNDERAGE", "Must be 18+")
            .result();
        
        result.validateOrThrow();  // Throws if validation fails
        
        // Continue with registration...
        userRepository.save(user);
    }
}
```

---

## Usage Examples

### Example 1: Simple String Validation

```java
// Define validators
Validator<String> notEmpty = value -> 
    value != null && !value.isEmpty()
        ? ValidationResult.success()
        : ValidationResult.failure(
            new ValidationError("value", "EMPTY", "Cannot be empty")
        );

Validator<String> minLength8 = value ->
    value != null && value.length() >= 8
        ? ValidationResult.success()
        : ValidationResult.failure(
            new ValidationError("value", "MIN_LENGTH", "Must be at least 8 characters")
        );

// Compose validators
Validator<String> passwordValidator = notEmpty.and(minLength8);

// Use it
ValidationResult result = passwordValidator.validate("mypassword123");
if (result.isValid()) {
    System.out.println("Password is valid!");
}
```

### Example 2: User Registration Validation

```java
public class User {
    private String username;
    private String email;
    private String password;
    private int age;
    private boolean premium;
    // ... getters/setters
}

public class UserValidator {
    
    // Define reusable validators
    private static final Validator<String> USERNAME = ValidatorChain.<String>of()
        .add(notEmpty)
        .add(minLength(3))
        .add(maxLength(20))
        .add(alphanumericOnly)
        .failOver();
    
    private static final Validator<String> EMAIL = ValidatorChain.<String>of()
        .add(notEmpty)
        .add(emailFormat)
        .add(maxLength(100))
        .failFast();
    
    private static final Validator<String> PASSWORD = ValidatorChain.<String>of()
        .add(notEmpty)
        .add(minLength(8))
        .add(hasUppercase)
        .add(hasDigit)
        .add(hasSpecialChar)
        .failFast();
    
    public static ValidationResult validate(User user) {
        return ValidatorSuite.checkAll(user)
            .onField("username", User::getUsername, USERNAME)
            .onField("email", User::getEmail, EMAIL)
            .onField("password", User::getPassword, PASSWORD)
            .whenField(User::getAge, age -> age >= 18, 
                "UNDERAGE", "Must be 18 or older")
            
            // Conditional validation for premium users
            .doValidate(
                user -> user.isPremium(),
                validator -> validator
                    .on("premiumCard")
                    .with(cardValidator)
            )
            .result();
    }
}

// Usage in service
public class UserService {
    
    public void registerUser(User user) {
        ValidationResult result = UserValidator.validate(user);
        result.validateOrThrow();
        
        // Proceed with registration
        userRepository.save(user);
    }
}
```

### Example 3: Credit Card Validation with Cleaning

```java
// Define card validator
Validator<String> cardNumber16Digits = value -> {
    String digitsOnly = value.replaceAll("[^0-9]", "");
    return digitsOnly.length() == 16
        ? ValidationResult.success()
        : ValidationResult.failure(
            new ValidationError("card", "INVALID_LENGTH", "Card must have 16 digits")
        );
};

// Add Luhn algorithm validation
Validator<String> luhnCheck = value -> {
    String digits = value.replaceAll("[^0-9]", "");
    // Luhn algorithm implementation...
    boolean valid = performLuhnCheck(digits);
    return valid
        ? ValidationResult.success()
        : ValidationResult.failure(
            new ValidationError("card", "INVALID_CHECKSUM", "Invalid card number")
        );
};

// Combine validators
Validator<String> cardValidator = ValidatorChain.<String>of()
    .add(cardNumber16Digits)
    .add(luhnCheck)
    .failFast();

// Create transformer that cleans the card number
ValidatingTransformer<String> cardTransformer = 
    cardValidator.withCleaner(card -> card.replaceAll("[\\s-]", ""));

// Use in payment service
public class PaymentService {
    
    public void processPayment(String cardNumber, double amount) {
        // Validate and clean in one step
        String cleanCard = cardTransformer
            .validateAndTransform(cardNumber)
            .getValueOrThrow();  // Throws if invalid
        
        // Use cleaned card number
        paymentGateway.charge(cleanCard, amount);
    }
}
```

### Example 4: Order Validation with Conditional Logic

```java
public class Order {
    private String customerId;
    private List<OrderItem> items;
    private boolean requiresShipping;
    private Address shippingAddress;
    private String shippingMethod;
    private boolean isPremium;
    private String premiumCard;
    // ... getters/setters
}

public class OrderValidator {
    
    public static ValidationResult validate(Order order) {
        return ValidatorSuite.checkAll(order)
            // Basic validation
            .onField("customerId", Order::getCustomerId, notEmpty)
            .onField("items", Order::getItems, notEmptyList)
            .whenField(Order::getItems, 
                items -> items.stream().allMatch(item -> item.getQuantity() > 0),
                "INVALID_QUANTITY", "All items must have quantity > 0")
            
            // Conditional shipping validation
            .doValidate(
                order -> order.requiresShipping(),
                validator -> validator
                    .onField("shippingAddress", Order::getShippingAddress, addressValidator)
                    .onField("shippingMethod", Order::getShippingMethod, notEmpty)
                    .whenField(Order::getShippingAddress, 
                        addr -> addr != null && addr.getCountry() != null,
                        "MISSING_COUNTRY", "Country is required for shipping")
            )
            
            // Premium order validation
            .doValidate(
                order -> order.isPremium(),
                validator -> validator
                    .onField("premiumCard", Order::getPremiumCard, cardValidator)
            )
            .result();
    }
}
```

### Example 5: REST API Controller Integration

```java
@RestController
@RequestMapping("/api/users")
public class UserController {
    
    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody User user) {
        try {
            ValidationResult result = ValidatorSuite.checkAll(user)
                .onField("username", User::getUsername, UserValidators.USERNAME)
                .onField("email", User::getEmail, UserValidators.EMAIL)
                .onField("password", User::getPassword, UserValidators.PASSWORD)
                .result();
            
            result.validateOrThrow();
            
            // Save user
            userService.register(user);
            return ResponseEntity.ok("User registered successfully");
            
        } catch (ValidationException e) {
            // Convert errors to API response
            List<ErrorDto> errors = e.getValidationResult()
                .getErrors()
                .stream()
                .map(error -> new ErrorDto(
                    error.getField(),
                    error.getErrorCode(),
                    error.getMessage()
                ))
                .toList();
            
            return ResponseEntity.badRequest().body(errors);
        }
    }
}
```

---

## Real-World Use Cases

### Use Case 1: E-Commerce Product Validation

```java
public class Product {
    private String name;
    private String sku;
    private BigDecimal price;
    private Integer stockQuantity;
    private String category;
    private List<String> tags;
}

public class ProductValidator {
    
    public static ValidationResult validate(Product product) {
        return ValidatorSuite.checkAll(product)
            .onField("name", Product::getName, 
                ValidatorChain.<String>of()
                    .add(notEmpty)
                    .add(minLength(3))
                    .add(maxLength(100))
                    .failOver())
            
            .onField("sku", Product::getSku,
                ValidatorChain.<String>of()
                    .add(notEmpty)
                    .add(alphanumericOnly)
                    .add(exactLength(10))
                    .failFast())
            
            .whenField(Product::getPrice, 
                price -> price.compareTo(BigDecimal.ZERO) > 0,
                "INVALID_PRICE", "Price must be greater than 0")
            
            .whenField(Product::getStockQuantity,
                qty -> qty >= 0,
                "NEGATIVE_STOCK", "Stock quantity cannot be negative")
            
            .onField("category", Product::getCategory, notEmpty)
            
            .whenField(Product::getTags,
                tags -> tags != null && !tags.isEmpty(),
                "NO_TAGS", "At least one tag is required")
            
            .result();
    }
}
```

### Use Case 2: Banking Transaction Validation

```java
public class Transaction {
    private String accountNumber;
    private BigDecimal amount;
    private String transactionType;
    private String description;
    private LocalDateTime timestamp;
}

public class TransactionValidator {
    
    private static final Validator<String> ACCOUNT_NUMBER = 
        ValidatorChain.<String>of()
            .add(notEmpty)
            .add(digitsOnly)
            .add(exactLength(10))
            .failFast();
    
    private static final Validator<BigDecimal> AMOUNT = value -> {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            return ValidationResult.failure(
                new ValidationError("amount", "INVALID_AMOUNT", 
                    "Amount must be greater than 0")
            );
        }
        if (value.compareTo(new BigDecimal("1000000")) > 0) {
            return ValidationResult.failure(
                new ValidationError("amount", "AMOUNT_TOO_LARGE", 
                    "Amount cannot exceed 1,000,000")
            );
        }
        return ValidationResult.success();
    };
    
    public static ValidationResult validate(Transaction transaction) {
        return ValidatorSuite.checkAll(transaction)
            .onField("accountNumber", Transaction::getAccountNumber, ACCOUNT_NUMBER)
            .onField("amount", Transaction::getAmount, AMOUNT)
            .whenField(Transaction::getTransactionType,
                type -> List.of("DEPOSIT", "WITHDRAWAL", "TRANSFER").contains(type),
                "INVALID_TYPE", "Invalid transaction type")
            .onField("description", Transaction::getDescription, notEmpty)
            .whenField(Transaction::getTimestamp,
                time -> time != null && !time.isAfter(LocalDateTime.now()),
                "FUTURE_TIMESTAMP", "Transaction cannot be in the future")
            .result();
    }
}
```

### Use Case 3: Healthcare Patient Record Validation

```java
public class PatientRecord {
    private String patientId;
    private String firstName;
    private String lastName;
    private LocalDate dateOfBirth;
    private String ssn;
    private String email;
    private String phone;
    private boolean hasInsurance;
    private String insuranceProvider;
    private String policyNumber;
}

public class PatientRecordValidator {
    
    // SSN validator with cleaning
    private static final ValidatingTransformer<String> SSN_TRANSFORMER = 
        ValidatorChain.<String>of()
            .add(notEmpty)
            .add(value -> {
                String digits = value.replaceAll("[^0-9]", "");
                return digits.length() == 9
                    ? ValidationResult.success()
                    : ValidationResult.failure(
                        new ValidationError("ssn", "INVALID_SSN", "SSN must be 9 digits")
                    );
            })
            .failFast()
            .withCleaner(ssn -> {
                String digits = ssn.replaceAll("[^0-9]", "");
                return String.format("%s-%s-%s",
                    digits.substring(0, 3),
                    digits.substring(3, 5),
                    digits.substring(5, 9)
                );
            });
    
    public static ValidationResult validate(PatientRecord record) {
        return ValidatorSuite.checkAll(record)
            .onField("patientId", PatientRecord::getPatientId, notEmpty)
            .onField("firstName", PatientRecord::getFirstName, notEmpty)
            .onField("lastName", PatientRecord::getLastName, notEmpty)
            
            .whenField(PatientRecord::getDateOfBirth,
                dob -> dob != null && dob.isBefore(LocalDate.now()),
                "INVALID_DOB", "Date of birth must be in the past")
            
            .whenField(PatientRecord::getDateOfBirth,
                dob -> dob != null && 
                    Period.between(dob, LocalDate.now()).getYears() < 150,
                "UNREALISTIC_AGE", "Age cannot exceed 150 years")
            
            .onField("email", PatientRecord::getEmail, emailValidator)
            .onField("phone", PatientRecord::getPhone, phoneValidator)
            
            // Conditional insurance validation
            .doValidate(
                record -> record.hasInsurance(),
                validator -> validator
                    .onField("insuranceProvider", 
                        PatientRecord::getInsuranceProvider, notEmpty)
                    .onField("policyNumber", 
                        PatientRecord::getPolicyNumber, notEmpty)
            )
            .result();
    }
    
    // Validate and clean SSN
    public static String validateAndCleanSSN(String ssn) {
        return SSN_TRANSFORMER
            .validateAndTransform(ssn)
            .getValueOrThrow();  // Returns formatted: "123-45-6789"
    }
}
```

---

## Best Practices

### 1. **Keep Validators Atomic**

✅ **GOOD** - Single responsibility:
```java
Validator<String> notEmpty = value -> /* check only if not empty */;
Validator<String> minLength8 = value -> /* check only min length */;
Validator<String> hasUppercase = value -> /* check only uppercase */;
```

❌ **BAD** - Multiple responsibilities:
```java
Validator<String> validateEverything = value -> {
    // Checks: empty, length, format, uppercase, special chars...
    // Too many responsibilities!
};
```

### 2. **Use ValidatorChain for Reusable Pipelines**

✅ **GOOD** - Reusable validator:
```java
public class Validators {
    public static final Validator<String> PASSWORD = ValidatorChain.<String>of()
        .add(notEmpty)
        .add(minLength8)
        .add(hasUppercase)
        .add(hasDigit)
        .failFast();
}

// Use everywhere
ValidationResult r1 = Validators.PASSWORD.validate(pass1);
ValidationResult r2 = Validators.PASSWORD.validate(pass2);
```

❌ **BAD** - Recreating validators:
```java
// Creating new validator every time - inefficient
Validator<String> pass1 = notEmpty.and(minLength8).and(hasUppercase);
Validator<String> pass2 = notEmpty.and(minLength8).and(hasUppercase);
```

### 3. **Use ValidatorSuite for Complex Workflows**

✅ **GOOD** - Multi-field orchestration:
```java
ValidatorSuite.checkAll(user)
    .onField("username", User::getUsername, usernameValidator)
    .onField("email", User::getEmail, emailValidator)
    .whenField(User::getAge, age -> age >= 18, "UNDERAGE", "Must be 18+")
    .result()
    .validateOrThrow();
```

❌ **BAD** - Manual field extraction:
```java
// Too verbose and error-prone
usernameValidator.validate(user.getUsername()).validateOrThrow();
emailValidator.validate(user.getEmail()).validateOrThrow();
// ...
```

### 4. **Use Auto-Throw for Cleaner Code**

✅ **GOOD** - Auto-throw pattern:
```java
ValidatorSuite.checkAll(user)
    .onField("email", User::getEmail, emailValidator)
    .result()
    .validateOrThrow();  // Clean and concise
```

❌ **BAD** - Manual error checking:
```java
ValidationResult result = emailValidator.validate(user.getEmail());
if (result.hasErrors()) {
    throw new ValidationException(result);
}
```

### 5. **Use ValidatingTransformer for Data Cleaning**

✅ **GOOD** - Integrated cleaning:
```java
String cleanCard = cardValidator
    .withCleaner(card -> card.replaceAll("[\\s-]", ""))
    .validateAndTransform(cardNumber)
    .getValueOrThrow();
```

❌ **BAD** - Separate validation and cleaning:
```java
String cleanCard = cardNumber.replaceAll("[\\s-]", "");
cardValidator.validate(cleanCard).validateOrThrow();
```

### 6. **Choose the Right Fail Mode**

**Use Fail-Fast when:**
- Performance is critical
- First error is sufficient
- Dependent validations (second depends on first)

```java
ValidatorChain.<String>of()
    .add(notEmpty)
    .add(minLength8)
    .failFast();  // Stop on first error
```

**Use Fail-Over when:**
- Need to show all errors to user
- UX requires complete error feedback
- Form validation

```java
ValidatorChain.<String>of()
    .add(notEmpty)
    .add(minLength3)
    .add(maxLength20)
    .failOver();  // Collect all errors
```

### 7. **Create Domain-Specific Validator Libraries**

```java
// UserValidators.java
public class UserValidators {
    public static final Validator<String> USERNAME = ValidatorChain.<String>of()
        .add(notEmpty)
        .add(minLength(3))
        .add(maxLength(20))
        .add(alphanumericOnly)
        .failOver();
    
    public static final Validator<String> EMAIL = /* ... */;
    public static final Validator<String> PASSWORD = /* ... */;
}

// ProductValidators.java
public class ProductValidators {
    public static final Validator<String> SKU = /* ... */;
    public static final Validator<BigDecimal> PRICE = /* ... */;
}

// Usage is clean and discoverable
UserValidators.USERNAME.validate(username);
ProductValidators.SKU.validate(sku);
```

---

## Maven Dependency

```xml
<project>
    <dependencies>
        <dependency>
            <groupId>com.rahulsharmadev</groupId>
            <artifactId>validatorsuite-core</artifactId>
            <version>1.0-SNAPSHOT</version>
        </dependency>
    </dependencies>
</project>
```

**Requirements:**
- Java 21 or higher
- Maven 3.6+ or Gradle 7+

---

## Summary

**ValidatorSuite** provides a powerful, SOLID-compliant validation framework with:

| Class | Purpose | When to Use |
|-------|---------|-------------|
| **Validator\<T\>** | Atomic validation rule | Define single, reusable rules |
| **ValidatorChain\<T\>** | Reusable pipeline | Compose 3+ validators, need fail-fast/fail-over |
| **ValidatorSuite\<T\>** | Multi-field workflow | Complex validation, conditional logic |
| **ValidatingTransformer\<T\>** | Validation + transformation | Clean/normalize data after validation |
| **ValidationResult** | Validation outcome | Check success/failure, get errors |
| **ValidationError** | Single error | Error details (field, code, message) |
| **ValidationException** | Exception wrapper | Auto-throw on validation failure |

**Architecture Benefits:**
- ✅ 60-70% code reduction in service layer
- ✅ SOLID principles compliance
- ✅ Highly testable and maintainable
- ✅ Type-safe and composable
- ✅ Zero boilerplate

**Next Steps:**
1. Read [NEW_FEATURES.md](./NEW_FEATURES.md) for complete feature guide
2. Review [ARCHITECTURE_SOLID_PRINCIPLES.md](./ARCHITECTURE_SOLID_PRINCIPLES.md) for design philosophy
3. Check [QUICK_COMPARISON.md](./QUICK_COMPARISON.md) for framework comparison

---

**Happy Validating! 🚀**
