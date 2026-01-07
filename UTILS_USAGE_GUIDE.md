# ATM Utils - Usage Guide

Quick reference for using optimized utility frameworks in composers and other classes.

## Table of Contents
1. [InputValidator - Validation Framework](#inputvalidator)
2. [InputFormatter - Formatting Framework](#inputformatter)
3. [PinValidationUtil - PIN Operations](#pinvalidationutil)
4. [AmountFormattingUtil - Amount Operations](#amountformattingutil)
5. [NumpadControllerBase - Enhanced Numpad](#numpadcontrollerbase)
6. [Real-World Examples](#real-world-examples)

---

## InputValidator

### Overview
Generic validation framework for all input types. Validates rules and throws exceptions with meaningful error messages.

### Basic Usage

**Validate and throw on error:**
```java
try {
    InputValidator.pinValidator().validateOrThrow(pinInput);
    // Proceed if valid
} catch (IllegalArgumentException e) {
    AtmMessageBox.showError(e.getMessage(), "Invalid Input");
}
```

**Silent validation:**
```java
if (InputValidator.amountValidator().isValid(amountInput)) {
    // Valid - process
} else {
    // Invalid - show error
    AtmMessageBox.showError("Invalid amount", "Error");
}
```

### Predefined Validators

#### PIN Validator
```java
// Validates: 4 digits exactly
InputValidator.pinValidator()
    .validateOrThrow(pinBox.getValue());
```

#### Amount Validator
```java
// Validates: Numeric, greater than zero
InputValidator.amountValidator()
    .validateOrThrow(amountInput);
```

#### Account Validator
```java
// Validates: Numeric account number
InputValidator.accountValidator()
    .validateOrThrow(accountNumber);
```

#### Card Validator
```java
// Validates: 13-16 digit card number
InputValidator.cardValidator()
    .validateOrThrow(cardNumber);
```

#### IFSC Validator
```java
// Validates: 11 characters, alphanumeric
InputValidator.ifscValidator()
    .validateOrThrow(ifscCode);
```

#### Generic Digit Validator
```java
// Custom digit-only field with max length
InputValidator digitValidator = InputValidator.digitOnlyValidator(10, "Reference");
digitValidator.validateOrThrow(input);
```

#### Non-Empty Validator
```java
// Ensures field is not empty
InputValidator.notEmptyValidator("Mobile").validateOrThrow(mobileInput);
```

### Custom Validators

```java
// Build custom validator
InputValidator customValidator = new InputValidator.Builder()
    .fieldName("GST Number")
    .maxLength(15)
    .rule(s -> s.matches("[A-Z0-9]+"))
    .errorMessage("Invalid GST number format")
    .build();

customValidator.validateOrThrow(gstInput);
```

### With Error Handler

```java
InputValidator validator = InputValidator.pinValidator();
try {
    validator.validateWithHandler(
        input,
        (fieldName, errorMsg) -> {
            log.error("Validation failed: {} - {}", fieldName, errorMsg);
            AtmMessageBox.showError(errorMsg, "Invalid " + fieldName);
        }
    );
} catch (IllegalArgumentException e) {
    // Already handled
}
```

---

## InputFormatter

### Overview
Composable formatting framework for input normalization and transformation.

### Basic Usage

**Single formatter:**
```java
String cleaned = InputFormatter.digitsOnly().format(input);
String formatted = InputFormatter.amountFormat().format(input);
```

**Chained formatters:**
```java
String result = InputFormatter.digitsOnly()
    .chain(InputFormatter.maxLength(4))
    .format(input);
```

### Predefined Formatters

#### Digits Only
```java
// Removes all non-digit characters
String cleaned = InputFormatter.digitsOnly().format("123-456-789");
// Result: "123456789"
```

#### Max Length
```java
// Limits to specified length
String limited = InputFormatter.maxLength(4).format("12345678");
// Result: "1234"
```

#### Amount Format
```java
// Formats: 1000 → 1,000
String formatted = InputFormatter.amountFormat().format("50000");
// Result: "50,000"
```

#### Card Number Format
```java
// Formats: 1234567890123456 → 1234 - 5678 - 9012 - 3456
String formatted = InputFormatter.cardNumberFormat().format(input);
```

#### Account Number Format
```java
// Formats with separators
String formatted = InputFormatter.accountNumberFormat().format(input);
```

#### IFSC Format
```java
// Uppercase, alphanumeric, max 11 chars
String formatted = InputFormatter.ifscFormat().format(input);
// Result: "UTIB0002345"
```

#### Expiry Date Format
```java
// Formats: 122025 → 12/2025
String formatted = InputFormatter.expiryDateFormat().format(input);
```

#### Case Transformations
```java
String upper = InputFormatter.uppercase().format(input);
String lower = InputFormatter.lowercase().format(input);
String trimmed = InputFormatter.trim().format(input);
```

### Custom Formatters

```java
// Build custom formatter
InputFormatter customFormatter = InputFormatter.custom(
    input -> input.toUpperCase().replaceAll("[^A-Z0-9]", ""),
    "CustomFormat"
);

String result = customFormatter.format(input);
```

### Safe Numeric Parsing

```java
// Parse with fallback value
double amount = InputFormatter.parseNumeric("1,500", 0.0);
// Result: 1500.0

long value = InputFormatter.parseLong("2000INR", 0L);
// Result: 2000
```

### Formatter Chaining

```java
// Multiple transformations in pipeline
InputFormatter pipeline = InputFormatter.digitsOnly()
    .chain(InputFormatter.maxLength(16))
    .chain(InputFormatter.custom(
        s -> s.replaceAll("(.{4})(?!$)", "$1 - "),
        "CardFormat"
    ));

String result = pipeline.format("1234567890123456");
// Result: "1234 - 5678 - 9012 - 3456"
```

---

## PinValidationUtil

### Overview
PIN-specific validation and normalization using InputValidator framework.

### Normalize PIN Input
```java
@Listen("onNumpadInput = #pinBox")
public void onPinInput(Event event) {
    // Extracts digits, limits to 4 chars
    pinBox.setValue(PinValidationUtil.normalizePinInput(pinBox.getValue()));
}
```

### Validate PIN
```java
// Silent check
if (PinValidationUtil.isValidPin(pinBox.getValue())) {
    // Valid PIN
}

// Exception-based
try {
    PinValidationUtil.validatePinOrThrow(pinBox.getValue());
    // Process valid PIN
} catch (IllegalArgumentException e) {
    AtmMessageBox.showError(e.getMessage(), "Invalid PIN");
}
```

---

## AmountFormattingUtil

### Overview
Amount-specific formatting and validation using frameworks.

### Normalize Amount Input
```java
@Listen("onNumpadInput = #amountBox")
public void onAmountInput(Event event) {
    // Formats: 50000 → 50,000
    amountBox.setValue(AmountFormattingUtil.normalizeAmountInput(amountBox.getValue()));
}
```

### Validate Amount
```java
// Silent check
if (AmountFormattingUtil.isValidAmount(amountInput)) {
    // Valid amount
}

// Exception-based with parsing
try {
    double amount = AmountFormattingUtil.parseAmountOrThrow(amountInput);
    // Use parsed amount
} catch (IllegalArgumentException e) {
    AtmMessageBox.showError(e.getMessage(), "Invalid Amount");
}
```

---

## NumpadControllerBase

### Overview
Enhanced numpad controller with integrated formatter support.

### Basic Setup
```java
@Wire
private com.finsync.bsync_atm.ui.macros.Numpad mainNumpad;

private NumpadControllerBase numpadController;

@Override
protected void doAfterComposeAuthenticated(Component comp) throws Exception {
    numpadController = new NumpadControllerBase(mainNumpad);
    numpadController.setTarget("pinBox");
}
```

### With Formatters
```java
// PIN formatter (digits only, max 4)
numpadController = new NumpadControllerBase(mainNumpad)
    .withPinFormatter();

// Amount formatter (with comma separation)
numpadController = new NumpadControllerBase(mainNumpad)
    .withAmountFormatter();

// Card formatter
numpadController = new NumpadControllerBase(mainNumpad)
    .withCardFormatter();
```

### Custom Formatter
```java
InputFormatter customFormatter = InputFormatter.digitsOnly()
    .chain(InputFormatter.maxLength(10));

numpadController = new NumpadControllerBase(mainNumpad)
    .withFormatter(customFormatter);
```

### Get Current Target
```java
String activeTarget = numpadController.getCurrentTargetId();
```

### Apply Formatter Manually
```java
String formatted = numpadController.formatInput(rawValue);
```

---

## Real-World Examples

### Example 1: PIN Change Composer (Complete)
```java
@Wire
private Textbox oldPinBox;

@Wire
private Textbox newPinBox;

@Wire
private com.finsync.bsync_atm.ui.macros.Numpad mainNumpad;

private NumpadControllerBase numpadController;

@Override
protected void doAfterComposeAuthenticated(Component comp) throws Exception {
    numpadController = new NumpadControllerBase(mainNumpad)
        .withPinFormatter();
}

@Listen("onClick = #oldPinBox; onFocus = #oldPinBox")
public void onOldPinBoxActivate(Event event) {
    numpadController.setTarget("oldPinBox");
}

@Listen("onNumpadInput = #oldPinBox")
public void onOldPinInput(Event event) {
    // Formatter automatically normalizes
    oldPinBox.setValue(numpadController.formatInput(oldPinBox.getValue()));
}

@Listen("onClick = #changeBtn")
public void onChangePin(Event event) {
    try {
        String oldPin = oldPinBox.getValue();
        String newPin = newPinBox.getValue();
        
        // Validate both
        InputValidator.pinValidator().validateOrThrow(oldPin);
        InputValidator.pinValidator().validateOrThrow(newPin);
        
        if (oldPin.equals(newPin)) {
            throw new IllegalArgumentException("New PIN must be different from old PIN");
        }
        
        // Process change
        processChangePin(oldPin, newPin);
        
    } catch (IllegalArgumentException e) {
        AtmMessageBox.showError(e.getMessage(), "Invalid PIN");
    }
}
```

### Example 2: Withdraw Composer (Complete)
```java
@Wire
private Textbox amountBox;

@Wire
private Textbox pinBox;

@Wire
private com.finsync.bsync_atm.ui.macros.Numpad mainNumpad;

private NumpadControllerBase numpadController;

@Override
protected void doAfterComposeAuthenticated(Component comp) throws Exception {
    numpadController = new NumpadControllerBase(mainNumpad);
}

@Listen("onClick = #amountBox; onFocus = #amountBox")
public void onAmountBoxActivate(Event event) {
    numpadController.withAmountFormatter().setTarget("amountBox");
}

@Listen("onClick = #pinBox; onFocus = #pinBox")
public void onPinBoxActivate(Event event) {
    numpadController.withPinFormatter().setTarget("pinBox");
}

@Listen("onNumpadInput = #amountBox")
public void onAmountInput(Event event) {
    amountBox.setValue(InputFormatter.digitsOnly()
        .chain(InputFormatter.amountFormat())
        .format(amountBox.getValue()));
}

@Listen("onNumpadInput = #pinBox")
public void onPinInput(Event event) {
    pinBox.setValue(PinValidationUtil.normalizePinInput(pinBox.getValue()));
}

@Listen("onClick = #withdrawBtn")
public void onWithdraw(Event event) {
    try {
        String amountStr = amountBox.getValue();
        String pinStr = pinBox.getValue();
        
        // Validate
        double amount = AmountFormattingUtil.parseAmountOrThrow(amountStr);
        PinValidationUtil.validatePinOrThrow(pinStr);
        
        // Check inventory
        if (!cashInventory.canDispense(amount)) {
            throw new IllegalArgumentException("Insufficient cash available");
        }
        
        // Process withdrawal
        processWithdraw(amount, pinStr);
        
    } catch (IllegalArgumentException e) {
        AtmMessageBox.showError(e.getMessage(), "Invalid Input");
    }
}
```

### Example 3: Transfer Composer (Account + Amount)
```java
@Wire
private Textbox accountBox;

@Wire
private Textbox amountBox;

private NumpadControllerBase numpadController;

@Override
protected void doAfterComposeAuthenticated(Component comp) throws Exception {
    numpadController = new NumpadControllerBase(mainNumpad);
}

@Listen("onClick = #accountBox")
public void onAccountBoxActivate(Event event) {
    numpadController.withAccountFormatter().setTarget("accountBox");
}

@Listen("onClick = #amountBox")
public void onAmountBoxActivate(Event event) {
    numpadController.withAmountFormatter().setTarget("amountBox");
}

@Listen("onNumpadInput = #accountBox")
public void onAccountInput(Event event) {
    accountBox.setValue(InputFormatter.digitsOnly().format(accountBox.getValue()));
}

@Listen("onNumpadInput = #amountBox")
public void onAmountInput(Event event) {
    amountBox.setValue(AmountFormattingUtil.normalizeAmountInput(amountBox.getValue()));
}

@Listen("onClick = #proceedBtn")
public void onProceed(Event event) {
    try {
        String account = accountBox.getValue();
        String amount = amountBox.getValue();
        
        // Validate
        InputValidator.accountValidator().validateOrThrow(account);
        double amountValue = AmountFormattingUtil.parseAmountOrThrow(amount);
        
        // Process transfer
        processTransfer(account, amountValue);
        
    } catch (IllegalArgumentException e) {
        AtmMessageBox.showError(e.getMessage(), "Invalid Input");
    }
}
```

---

## Error Handling Pattern

```java
// Unified error handling across all validators
try {
    // Validate multiple fields
    InputValidator.amountValidator().validateOrThrow(amount);
    InputValidator.pinValidator().validateOrThrow(pin);
    
    // If all valid, process
    processTransaction(amount, pin);
    
} catch (IllegalArgumentException e) {
    // Single error handler for all validation failures
    AtmMessageBox.showError(e.getMessage(), "Invalid Input");
}
```

---

## Migration Checklist

When updating existing composers to use new utils:

- [ ] Replace `FormatUtil.cleanDigits()` with `InputFormatter.digitsOnly()`
- [ ] Replace PIN validation with `PinValidationUtil` methods
- [ ] Replace amount formatting with `AmountFormattingUtil` methods
- [ ] Add `InputValidator` for all input validation
- [ ] Update `NumpadControllerBase` initialization with preset formatters
- [ ] Test all input handlers work correctly
- [ ] Verify error messages are user-friendly

---

## Summary

The optimized utilities provide:
1. **Generic frameworks** for validation and formatting
2. **Predefined validators/formatters** for common fields
3. **Composable chains** for complex transformations
4. **Consistent error handling** across all inputs
5. **Extensibility** for new field types without code duplication
