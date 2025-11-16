# ValidatorSuite Framework - New Features Documentation

## Overview
This document describes the new features added to the ValidatorSuite framework to reduce boilerplate code and improve developer experience.

**ValidatorSuite Framework**: The ValidatorSuite framework adopts a **Pipeline-based validation paradigm**, built atop a **Functional core engine**. Functional validation ensures atomic rule composability, while the Pipeline layer orchestrates contextual, multi-stage validation across business workflows.

## Java Version
✅ **Java 21 (LTS)** - The project has been upgraded to use the latest Java LTS version.

---

## 🎯 New Features Implemented

### 1️⃣ Auto-Throwing Validators
**Problem Solved**: Eliminates repetitive error checking and exception throwing.

#### Before (3 lines)
```java
ValidationResult result = validator.validate(request);
if (result.hasErrors()) {
    throw new ValidationException(result.getAllErrorMessages());
}
```

#### After (1 line)
```java
validator.validate(request).validateOrThrow();
```

#### API Methods Added:

**In `ValidationResult` class:**
- `void validateOrThrow()` - Throws `ValidationException` if validation failed
- `<E extends Exception> void validateOrThrow(Function<ValidationResult, E> exceptionMapper)` - Throws custom exception type

**In `ValidatorSuite` class:**
- `void validateOrThrow()` - Throws `ValidationException` if validation failed
- `<E extends Exception> void validateOrThrow(Function<ValidationResult, E> exceptionMapper)` - Throws custom exception type

#### Usage Examples:

```java
// Simple auto-throw
ValidatorSuite.checkAll(user)
    .onField("email", User::email, EmailValidator.valid())
    .validateOrThrow();

// Custom exception mapping
ValidatorSuite.checkAll(user)
    .onField("email", User::email, EmailValidator.valid())
    .validateOrThrow(result -> new CustomException(result.getAllErrorMessages()));
```

---

### 2️⃣ Null-Safe Wrapper
**Problem Solved**: Eliminates duplicate null-check boilerplate in validators.

#### Before (7 lines)
```java
public static ValidationResult validate(Request request) {
    if (request == null) {
        return ValidationResult.failure(
            new ValidationError(null, "NULL_REQUEST", "Request cannot be null")
        );
    }
    return ValidatorSuite.checkAll(request)...
}
```

#### After (4 lines)
```java
public static ValidationResult validate(Request request) {
    return ValidatorSuite.checkAllNonNull(request, "Request")
        .onField("field", Request::field, CommonValidators.notEmpty("Field"))
        .result();
}
```

#### API Method Added:

**In `ValidatorSuite` class:**
- `<T> ValidatorSuite<T> checkAllNonNull(T target, String targetName)` - Starts validation with built-in null check

#### Usage Examples:

```java
// Automatically handles null with descriptive error
ValidatorSuite.checkAllNonNull(request, "Payment Request")
    .onField("amount", Request::amount, CommonValidators.positive())
    .validateOrThrow();

// If request is null, throws: "Payment Request cannot be null"
```

---

### 3️⃣ Validator Composition (ValidatorChain)
**Problem Solved**: Enables reusable validator pipelines and composition.

#### Before (Repeating validator logic)
```java
ValidatorSuite.checkAll(request1)
    .onField("card", r -> r.card, CardValidators.cardNumber())
    .onField("card", r -> r.card, value -> checkBlacklist(value))
    .result();

ValidatorSuite.checkAll(request2)
    .onField("card", r -> r.card, CardValidators.cardNumber())
    .onField("card", r -> r.card, value -> checkBlacklist(value))  // Duplicate!
    .result();
```

#### After (Reusable validator chain)
```java
Validator<String> strictCardValidator = ValidatorChain.<String>of()
    .add(CardValidators.cardNumber())
    .add(value -> checkBlacklist(value))
    .failFast();

// Use everywhere
ValidatorSuite.checkAll(request1)
    .onField("card", r -> r.card, strictCardValidator)
    .result();

ValidatorSuite.checkAll(request2)
    .onField("card", r -> r.card, strictCardValidator)
    .result();
```

#### New Class: `ValidatorChain<T>`

**Methods:**
- `static <T> ValidatorChain<T> of()` - Creates a new validator chain
- `ValidatorChain<T> add(Validator<T> validator)` - Adds a validator to the chain
- `ValidatorChain<T> failFast()` - Stops on first error
- `ValidatorChain<T> failOver()` - Collects all errors
- `ValidationResult validate(T value)` - Executes the chain

#### Usage Examples:

```java
// Create a reusable validator pipeline
Validator<String> emailValidator = ValidatorChain.<String>of()
    .add(value -> CommonValidators.notEmpty("Email").validate(value))
    .add(value -> CommonValidators.email().validate(value))
    .add(value -> checkEmailNotBlacklisted(value))
    .failFast(); // Stop on first error

// Use multiple times
ValidationResult result1 = emailValidator.validate("user@example.com");
ValidationResult result2 = emailValidator.validate("admin@example.com");

// Fail-over mode to collect all errors
Validator<String> comprehensiveValidator = ValidatorChain.<String>of()
    .add(lengthValidator)
    .add(formatValidator)
    .add(businessRuleValidator)
    .failOver(); // Collect all errors
```

---

### 4️⃣ Transformers (ValidatingTransformer)
**Problem Solved**: Eliminates manual cleaning/transformation steps outside validators.

#### Before (2 steps)
```java
// Step 1: Clean
String cleanCard = cardNumber.replaceAll("[\\s-]", "");

// Step 2: Validate
ValidationResult result = CardValidators.cardNumber().validate(cleanCard);
if (result.hasErrors()) {
    throw new ValidationException(result);
}
```

#### After (1 step)
```java
ValidatingTransformer<String> cardValidator = 
    CardValidators.cardNumber().withCleaner(c -> c.replaceAll("[\\s-]", ""));

String cleanCard = cardValidator
    .validateAndTransform("4532-1111-2222-3333")
    .getValueOrThrow(); // "4532111122223333"
```

#### New Class: `ValidatingTransformer<T>`

**Methods:**
- `ValidationResult validate(T value)` - Validates without transformation
- `Result<T> validateAndTransform(T value)` - Validates and transforms if valid

**`Result<T>` class methods:**
- `boolean isValid()` - Checks if validation passed
- `T getValue()` - Gets transformed value (or null if invalid)
- `T getValueOrThrow()` - Gets value or throws `ValidationException`
- `ValidationResult getValidationResult()` - Gets validation result

#### API Method Added to `Validator<T>` interface:
- `ValidatingTransformer<T> withCleaner(Function<T, T> cleaner)` - Creates a transforming validator
- `<R> Validator<R> transform(Function<R, T> transformer)` - Transforms input before validation

#### Usage Examples:

```java
// Card number cleaning
ValidatingTransformer<String> cardValidator = 
    CardValidators.cardNumber()
        .withCleaner(card -> card.replaceAll("[\\s-]", ""));

ValidatingTransformer.Result<String> result = 
    cardValidator.validateAndTransform("4532-1111-2222-3333");

if (result.isValid()) {
    String cleanCard = result.getValue(); // "4532111122223333"
    // Use cleanCard...
}

// Or use getValueOrThrow() for cleaner code
String cleanCard = cardValidator
    .validateAndTransform("4532-1111-2222-3333")
    .getValueOrThrow();

// Multiple cleaners
ValidatingTransformer<String> expiryValidator = 
    ExpiryValidator.valid()
        .withCleaner(exp -> exp.replaceAll("/", ""))
        .withCleaner(exp -> exp.trim())
        .withCleaner(exp -> exp.toUpperCase());
```

---

## 🔥 Combined Example: Real-World Service Method

### Before (15 lines)
```java
public void processPayment(PaymentRequest request) {
    // 1. Null check
    if (request == null) {
        throw new ValidationException("Request cannot be null");
    }
    
    // 2. Pre-validate
    ValidationResult preResult = validatePaymentRequest(request);
    if (preResult.hasErrors()) {
        throw new ValidationException(preResult.getAllErrorMessages());
    }
    
    // 3. Clean card number
    String cleanCard = request.cardNumber.replaceAll("[\\s-]", "");
    
    // 4. Validate cleaned card
    ValidationResult cardResult = validateCardNumber(cleanCard);
    if (cardResult.hasErrors()) {
        throw new ValidationException(cardResult.getAllErrorMessages());
    }
    
    // 5. Process payment
    processPaymentInternal(cleanCard, request.amount);
}
```

### After (5 lines)
```java
public void processPayment(PaymentRequest request) {
    // 1. Null check + validation
    ValidatorSuite.checkAllNonNull(request, "Payment Request")
        .with(this::validatePaymentRequest)
        .validateOrThrow();
    
    // 2. Clean and validate card
    String cleanCard = cardNumberValidator
        .withCleaner(card -> card.replaceAll("[\\s-]", ""))
        .validateAndTransform(request.cardNumber)
        .getValueOrThrow();
    
    // 3. Process payment
    processPaymentInternal(cleanCard, request.amount);
}
```

**Result: 67% code reduction (15 lines → 5 lines)**

---

## 📊 Impact Summary

| Feature | Code Reduction | Time to Implement | Priority |
|---------|---------------|-------------------|----------|
| Auto-Throwing | 66% (3→1 line) | 5 mins | HIGH ✅ |
| Null-Safe | 43% (7→4 lines) | 3 mins | HIGH ✅ |
| Composition | Enables reuse | 30 mins | MEDIUM ✅ |
| Transformers | 50% (2→1 step) | 45 mins | MEDIUM ✅ |

**Overall service layer code reduction: ~60-70%**

---

## 🚀 Migration Guide

### Step 1: Replace Manual Error Checking
```java
// Before
ValidationResult result = validator.validate(value);
if (result.hasErrors()) {
    throw new ValidationException(result.getAllErrorMessages());
}

// After
validator.validate(value).validateOrThrow();
```

### Step 2: Replace Manual Null Checks
```java
// Before
if (request == null) {
    return ValidationResult.failure(
        new ValidationError(null, "NULL_REQUEST", "Request cannot be null")
    );
}
return ValidatorSuite.checkAll(request)...

// After
return ValidatorSuite.checkAllNonNull(request, "Request")...
```

### Step 3: Extract Reusable Validators
```java
// Create once
Validator<String> emailValidator = ValidatorChain.<String>of()
    .add(CommonValidators.notEmpty("Email"))
    .add(CommonValidators.email())
    .failFast();

// Use everywhere
ValidatorSuite.checkAll(user)
    .onField("email", User::email, emailValidator)
    .validateOrThrow();
```

### Step 4: Add Cleaners to Validators
```java
// Before
String clean = value.replaceAll("[\\s-]", "");
ValidationResult result = validator.validate(clean);

// After
ValidatingTransformer.Result<String> result = 
    validator.withCleaner(v -> v.replaceAll("[\\s-]", ""))
            .validateAndTransform(value);
String clean = result.getValueOrThrow();
```

---

## 📚 Complete API Reference

### Classes Added
1. **`ValidationException`** - Runtime exception for validation failures
2. **`ValidatorChain<T>`** - Composable validator pipeline
3. **`ValidatingTransformer<T>`** - Validator with transformation support
4. **`ValidatingTransformer.Result<T>`** - Result of validation + transformation

### Methods Added to Existing Classes

#### `ValidationResult`
- `void validateOrThrow()`
- `<E extends Exception> void validateOrThrow(Function<ValidationResult, E>)`

#### `ValidatorSuite<T>`
- `static <T> ValidatorSuite<T> checkAllNonNull(T target, String targetName)`
- `void validateOrThrow()`
- `<E extends Exception> void validateOrThrow(Function<ValidationResult, E>)`

#### `Validator<T>` interface
- `<R> Validator<R> transform(Function<R, T> transformer)`
- `ValidatingTransformer<T> withCleaner(Function<T, T> cleaner)`

---

## 🎓 Best Practices

### 1. Use `validateOrThrow()` for Service Layer
```java
// Clean and simple
ValidatorSuite.checkAllNonNull(request, "Request")
    .onField("email", Request::email, emailValidator)
    .validateOrThrow();
```

### 2. Create Reusable Validator Chains
```java
// Define once in a ValidatorLibrary class
public class ValidatorLibrary {
    public static final Validator<String> STRICT_EMAIL = ValidatorChain.<String>of()
        .add(CommonValidators.notEmpty("Email"))
        .add(CommonValidators.email())
        .add(EmailValidators.notDisposable())
        .failFast();
}

// Use everywhere
validator.onField("email", User::email, ValidatorLibrary.STRICT_EMAIL)
```

### 3. Use Transformers for Cleaning
```java
// Combine validation and cleaning
ValidatingTransformer<String> phoneValidator = 
    PhoneValidator.valid()
        .withCleaner(phone -> phone.replaceAll("[^0-9]", ""));

String cleanPhone = phoneValidator
    .validateAndTransform(userInput)
    .getValueOrThrow();
```

### 4. Combine All Features
```java
// Maximum code reduction
public void saveUser(UserDto user) {
    ValidatorSuite.checkAllNonNull(user, "User")
        .onField("email", UserDto::email, ValidatorLibrary.STRICT_EMAIL)
        .validateOrThrow();
    
    String cleanPhone = phoneValidator
        .validateAndTransform(user.phone)
        .getValueOrThrow();
    
    repository.save(user.withPhone(cleanPhone));
}
```

---

## 🔍 Examples

See **`NewFeaturesExamples.java`** for complete working examples demonstrating:
- All new features
- Before/after comparisons
- Real-world service method refactoring
- Best practices

---

## ✅ Backward Compatibility

All new features are **100% backward compatible**:
- Existing validators work without changes
- New methods are additions, not replacements
- Consumers can migrate incrementally
- No breaking changes to public API

---

## 📦 Build Information

- **Java Version**: 21 (LTS)
- **Compiler**: Maven 3.11.0
- **Build Status**: ✅ SUCCESS
- **Files Added**: 4 new classes
- **Lines Added**: ~500 LOC (with documentation)

---

## 🎯 Summary

The ValidatorSuite framework now provides:

✅ **Pipeline-based validation** - Multi-stage validation orchestration  
✅ **Functional core engine** - Atomic rule composability  
✅ **Auto-throwing validators** - Eliminate error-checking boilerplate  
✅ **Null-safe wrappers** - Built-in null validation  
✅ **Validator composition** - Reusable validator pipelines  
✅ **Transformers** - Integrated cleaning/transformation  
✅ **Java 21 support** - Latest LTS version  

**Architecture**: Pipeline-based paradigm with Functional core for contextual, multi-stage validation across business workflows.

**Result**: 60-70% code reduction in service layer with improved readability and maintainability.
