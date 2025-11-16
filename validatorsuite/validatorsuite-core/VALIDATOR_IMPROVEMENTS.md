# 🎯 ValidatorSuite Framework - Quick Reference Guide

**Architecture**: The ValidatorSuite framework adopts a Pipeline-based validation paradigm, built atop a Functional core engine. Functional validation ensures atomic rule composability, while the Pipeline layer orchestrates contextual, multi-stage validation across business workflows.

## 📊 Current Framework Statistics
- **Total Lines**: 1,642 LOC
- **Total Files**: 12 files
- **Package Structure**:
  - Core: ValidatorSuite (Pipeline engine), Validator, ValidationResult, ValidationError (4 files)
  - Validators: CardValidators, CommonValidators, BusinessValidators (3 files)
  - DTO: AuthInitValidator, PinVerificationValidator, SessionEndValidator (3 files)
  - Service: AtmBusinessValidators (1 file)
  - Examples: ValidationExamples (1 file)

---

## 🚀 Top 7 Improvements for Better Consumer Experience

### 1️⃣ **Auto-Throwing Validators** (Quick Win - 5 mins)
**Problem**: Repetitive error checking
```java
// ❌ Before (3 lines)
ValidationResult result = validator.validate(request);
if (result.hasErrors()) {
    throw new ValidationException(result.getAllErrorMessages());
}

// ✅ After (1 line)
validator.validate(request).validateOrThrow();
```

**Implementation**:
```java
// Add to ValidatorSuite.java
public void validateOrThrow() throws ValidationException {
    ValidationResult result = result();
    if (result.hasErrors()) {
        throw new ValidationException(result.getAllErrorMessages());
    }
}
```

---

### 2️⃣ **Null-Safe Wrapper** (Quick Win - 3 mins)
**Problem**: Duplicate null checks in every validator
```java
// ❌ Before (7 lines)
public static ValidationResult validate(Request request) {
    if (request == null) {
        return ValidationResult.failure(
            new ValidationError(null, "NULL_REQUEST", "Request cannot be null")
        );
    }
    return ValidatorSuite.checkAll(request)...
}

// ✅ After (1 line)
public static ValidationResult validate(Request request) {
    return ValidatorSuite.checkAllNonNull(request, "Request")...
}
```

**Implementation**:
```java
// Add to ValidatorSuite.java
public static <T> ValidatorSuite<T> checkAllNonNull(T target, String targetName) {
    if (target == null) {
        ValidatorSuite<T> validator = new ValidatorSuite<>(null);
        validator.errors.add(new ValidationError(
            null, "NULL_" + targetName.toUpperCase(), targetName + " cannot be null"
        ));
        return validator;
    }
    return new ValidatorSuite<>(target);
}
```

---

### 3️⃣ **Validator Composition** (Medium - 30 mins)
**Problem**: Cannot reuse validator pipelines
```java
// ❌ Before: Repeat validator logic
ValidatorSuite.checkAll(request1)
    .onField("card", r -> r.card, CardValidators.cardNumber())
    .onField("card", r -> r.card, value -> checkBlacklist(value))
    .result();

ValidatorSuite.checkAll(request2)
    .onField("card", r -> r.card, CardValidators.cardNumber())
    .onField("card", r -> r.card, value -> checkBlacklist(value))  // Duplicate!
    .result();

// ✅ After: Reusable validator chain
Validator<String> strictCardValidator = ValidatorChain.<String>of()
    .add(CardValidators.cardNumber())
    .add(value -> checkBlacklist(value))
    .failFast();

// Use everywhere
ValidatorSuite.checkAll(request1)
    .onField("card", r -> r.card, strictCardValidator)
    .result();
```

**New Class**: `ValidatorChain<T>` - See full implementation in analysis doc

---

### 4️⃣ **Built-in Transformers** (Medium - 45 mins)
**Problem**: Manual cleaning outside validator
```java
// ❌ Before (2 steps)
String cleanCard = cardNumber.replaceAll("[\\s-]", "");  // Step 1: Clean
ValidationResult result = CardValidators.cardNumber().validate(cleanCard);  // Step 2: Validate

// ✅ After (1 step)
ValidatingTransformer<String> cardValidator = 
    CardValidators.cardNumber().withCleaner(c -> c.replaceAll("[\\s-]", ""));

ValidatingTransformer.Result<String> result = 
    cardValidator.validateAndTransform("4532-1111-2222-3333");

if (result.isValid()) {
    String cleanCard = result.getValue();  // Already cleaned!
}
```

**New Classes**: `ValidatingTransformer<T>` - See full implementation in analysis doc

---

### 5️⃣ **Validation Context** (Medium - 30 mins)
**Problem**: Cannot pass runtime context
```java
// ❌ Before: Hard-coded values
ValidationResult result = ValidatorSuite.checkAll(request)
    .when(r -> failedAttempts < 3, "MAX_ATTEMPTS", "Too many attempts")  // failedAttempts from where?
    .result();

// ✅ After: Context-aware
ValidationContext context = ValidationContext.empty()
    .put("failedAttempts", failedAttempts)
    .put("sessionId", sessionToken);

ValidationResult result = ValidatorSuite.checkAll(request)
    .withContext(context)
    .when(r -> context.get("failedAttempts", Integer.class).orElse(0) < 3,
          "MAX_ATTEMPTS", "Too many attempts")
    .result();
```

**New Class**: `ValidationContext` - See full implementation in analysis doc

---

### 6️⃣ **Validation Pipeline Builder** (Advanced - 2 hours)
**Problem**: Service layer boilerplate (30+ lines per method)
```java
// ❌ Before: AtmAuthService.validateCard() - 30 lines
public AuthInitResponse validateCard(String card, String exp, String cvv) {
    // 1. Pre-validate (5 lines)
    ValidationResult pre = AuthInitValidator.validateCardCredentials(card, exp, cvv);
    if (pre.hasErrors()) throw new ValidationException(...);
    
    // 2. Clean (3 lines)
    String cleanCard = card.replaceAll("[\\s-]", "");
    String cleanExp = exp.replaceAll("/", "");
    
    // 3. Build DTO (4 lines)
    AuthInitRequest request = new AuthInitRequest(
        config.getAtmId(), cleanCard, cleanExp, cvv
    );
    
    // 4. Validate DTO (3 lines)
    ValidationResult dto = AuthInitValidator.validate(request);
    if (dto.hasErrors()) throw new ValidationException(...);
    
    // 5. Call API (1 line)
    return repository.initAuth(request);
}

// ✅ After: Declarative pipeline - 8 lines
public AuthInitResponse validateCard(String card, String exp, String cvv) {
    return ValidatedAction.<CardInput, AuthInitResponse>of(new CardInput(card, exp, cvv))
        .preValidate(i -> AuthInitValidator.validateCardCredentials(i.card, i.exp, i.cvv))
        .clean(i -> new CardInput(i.card.replaceAll("[\\s-]", ""), i.exp.replaceAll("/", ""), i.cvv))
        .buildDTO(i -> new AuthInitRequest(config.getAtmId(), i.card, i.exp, i.cvv))
        .validateDTO(dto -> AuthInitValidator.validate((AuthInitRequest) dto))
        .execute(dto -> repository.initAuth((AuthInitRequest) dto))
        .run();
}
```

**New Class**: `ValidatedAction<I, O>` - See full implementation in analysis doc

---

### 7️⃣ **Shorthand Methods** (Quick Win - 10 mins)
**Problem**: Verbose method names for common operations
```java
// ❌ Before
ValidatorSuite.checkAll(request)
    .onField("amount", Request::amount, CommonValidators.notEmpty("Amount"))
    .onField("amount", Request::amount, CommonValidators.positive())
    .result();

// ✅ After
ValidatorSuite.checkAll(request)
    .require("amount", Request::amount, "Amount")  // Shorthand for notEmpty
    .mustBePositive("amount", Request::amount)     // Shorthand for positive
    .result();
```

**Implementation**:
```java
// Add to ValidatorSuite.java
public ValidatorSuite<T> require(String field, Function<T, ?> extractor, String fieldName) {
    return onField(field, extractor, CommonValidators.notEmpty(fieldName));
}

public ValidatorSuite<T> mustBePositive(String field, Function<T, Number> extractor) {
    return whenField(extractor, n -> n.doubleValue() > 0, 
        "NEGATIVE_VALUE", field + " must be positive");
}
```

---

## 📈 Impact Summary

| Improvement | Time to Implement | Code Reduction | Priority |
|-------------|-------------------|----------------|----------|
| 1. Auto-Throwing | 5 mins | 66% (3→1 line) | 🔴 HIGH |
| 2. Null-Safe | 3 mins | 43% (7→4 lines) | 🔴 HIGH |
| 3. Composition | 30 mins | Enables reuse | 🟡 MEDIUM |
| 4. Transformers | 45 mins | 50% (2→1 step) | 🟡 MEDIUM |
| 5. Context | 30 mins | Enables dynamic | 🟡 MEDIUM |
| 6. Pipeline | 2 hours | 73% (30→8 lines) | 🟢 LOW |
| 7. Shorthand | 10 mins | 20% (5→4 lines) | 🟢 LOW |