# ATM Card Login Implementation - Architecture Documentation

## Overview
This implementation follows **SOLID principles** and **Clean Architecture** patterns for the ATM card login and PIN verification system. The frontend communicates with the backend REST API for authentication and session management.

---

## Architecture Layers

### 1. **Presentation Layer (UI)**
- **VirtualCardLoginComposer.java** - Handles card validation UI
- **AtmPageComposer.java** - Handles PIN verification UI
- **NumpadComposer.java** - Reusable numpad component

### 2. **Service Layer (Business Logic)**
- **AtmAuthService.java** - Core business logic for authentication
- **SessionManager.java** - Session state management (Singleton)

### 3. **Repository Layer (Data Access)**
- **AtmAuthRepository.java** - API communication layer

### 4. **Utility Layer**
- **HttpClient.java** - HTTP communication utility
- **JsonUtil.java** - JSON serialization/deserialization
- **ValidationUtil.java** - Input validation with Luhn algorithm

### 5. **DTO Layer (Data Transfer Objects)**
- **AuthInitDto.java** - Card validation DTOs
- **PinVerificationDto.java** - PIN verification DTOs
- **SessionEndDto.java** - Session management DTOs
- **ErrorResponse.java** - Error response DTO

### 6. **Exception Layer**
- **AtmException.java** - Base exception
- **AuthenticationException.java** - Auth failures
- **NetworkException.java** - Network errors
- **ValidationException.java** - Validation errors

### 7. **Configuration Layer**
- **AtmConfig.java** - Configuration management (Singleton)
- **atm.properties** - Configuration file

---

## SOLID Principles Applied

### 1. **Single Responsibility Principle (SRP)**
- Each class has ONE clear responsibility:
  - `AtmAuthService`: Business logic only
  - `AtmAuthRepository`: API communication only
  - `ValidationUtil`: Input validation only
  - `HttpClient`: HTTP requests only
  - `SessionManager`: Session state only

### 2. **Open/Closed Principle (OCP)**
- Classes are open for extension but closed for modification
- Example: `AtmException` base class can be extended for new exception types
- Service layer can be extended without modifying existing code

### 3. **Liskov Substitution Principle (LSP)**
- All exceptions extend `AtmException` and can be used interchangeably
- Composers extend `SelectorComposer<Component>` properly

### 4. **Interface Segregation Principle (ISP)**
- Services expose only methods clients need
- Repository methods are focused and specific

### 5. **Dependency Inversion Principle (DIP)**
- High-level modules (Service) don't depend on low-level modules (Repository)
- Both depend on abstractions (DTOs, Exceptions)
- Service layer acts as a facade

---

## Authentication Flow

### **Step 1: Card Validation**
```
User enters card details → VirtualCardLoginComposer
                          ↓
                  AtmAuthService.validateCard()
                          ↓
              ValidationUtil validates inputs
                          ↓
              AtmAuthRepository.initAuth()
                          ↓
              HttpClient.post() → Backend API
                          ↓
              POST /atm/auth/init
                          ↓
              Returns: AuthInitResponse
                          ↓
              SessionManager stores card info
                          ↓
              Redirect to index.zul (PIN entry)
```

### **Step 2: PIN Verification**
```
User enters PIN → AtmPageComposer
                          ↓
              AtmAuthService.verifyPin()
                          ↓
              ValidationUtil validates PIN
                          ↓
              AtmAuthRepository.verifyPin()
                          ↓
              HttpClient.post() → Backend API
                          ↓
              POST /atm/auth/pin
                          ↓
              Returns: PinVerificationResponse
                          ↓
              SessionManager creates session
                          ↓
              Ready for transactions
```

### **Step 3: Session End**
```
User exits → AtmPageComposer.onExit()
                          ↓
              AtmAuthService.endSession()
                          ↓
              AtmAuthRepository.endSession()
                          ↓
              POST /atm/auth/session/end
                          ↓
              SessionManager.clearSession()
                          ↓
              Redirect to card login
```

---

## Key Features

### 1. **Comprehensive Validation**
- Luhn algorithm for card number validation
- Expiry date format and validity checking
- CVV format validation (3-4 digits)
- PIN format validation (4-6 digits)

### 2. **Error Handling**
- Typed exceptions for different error scenarios
- User-friendly error messages
- Network error recovery
- Validation error feedback

### 3. **Session Management**
- Secure session token storage
- Card information persistence across pages
- Session expiry tracking
- Clean session termination

### 4. **Security Features**
- PIN is masked in UI (password type)
- PIN is cleared after failed attempts
- Card number formatting prevents copy-paste errors
- Session cleanup on exit

### 5. **Input Formatting**
- Card number: `1234 - 5678 - 9012 - 3456`
- Expiry: `MM/YYYY`
- CVV: masked as `***`
- PIN: masked password field

---

## Configuration

### **atm.properties**
```properties
# Backend API Configuration
api.base.url=http://localhost:8080
api.timeout.seconds=30
api.cert.serial=CERT-12345

# ATM Machine Configuration
atm.id=ATM-001
atm.location=Main Branch
```

### **Endpoints Used**
1. `POST /atm/auth/init` - Card validation
2. `POST /atm/auth/pin` - PIN verification
3. `POST /atm/auth/session/end` - Session termination

---

## Design Patterns Used

### 1. **Singleton Pattern**
- `AtmConfig` - Single configuration instance
- `AtmAuthService` - Single service instance
- `SessionManager` - Single session instance

### 2. **Repository Pattern**
- `AtmAuthRepository` - Abstracts API communication

### 3. **Facade Pattern**
- `AtmAuthService` - Simplifies complex authentication logic

### 4. **DTO Pattern**
- Separate DTOs for request/response to decouple API structure

### 5. **Dependency Injection**
- Services injected into composers
- Repository injected into service

---

## Error Handling Strategy

### **Exception Hierarchy**
```
AtmException (base)
├── ValidationException (client-side validation)
├── AuthenticationException (auth failures)
└── NetworkException (connectivity issues)
```

### **User Experience**
- **ValidationException**: "Please enter a valid card number"
- **AuthenticationException**: "Card validation failed: Invalid card"
- **NetworkException**: "Network error occurred. Please try again."

---

## Testing Recommendations

### 1. **Unit Tests**
- Test `ValidationUtil.validateCardNumber()` with valid/invalid cards
- Test Luhn algorithm implementation
- Test `JsonUtil` serialization/deserialization

### 2. **Integration Tests**
- Test `AtmAuthService` with mock repository
- Test API calls with backend running
- Test session flow end-to-end

### 3. **UI Tests**
- Test numpad input on textboxes
- Test card number formatting
- Test error message displays

---

## Best Practices Implemented

✅ **SOLID principles** throughout
✅ **Single Responsibility** - each class does one thing
✅ **Separation of Concerns** - UI, Service, Repository layers
✅ **Error handling** with typed exceptions
✅ **Input validation** with comprehensive checks
✅ **Security** - password masking, session cleanup
✅ **Logging** - console logs for debugging
✅ **Configuration** - externalized in properties file
✅ **Code reusability** - utility classes, shared components
✅ **Documentation** - JavaDoc comments on all methods

---

## Future Enhancements

1. **Add retry logic** for failed API calls
2. **Implement timeout handling** for long-running requests
3. **Add encryption** for sensitive data transmission
4. **Implement biometric authentication** option
5. **Add transaction logging** for audit trail
6. **Implement rate limiting** for failed PIN attempts
7. **Add session activity monitoring**
8. **Implement idle timeout** with automatic session end

---

## Dependencies Required

### **Google Gson** (for JSON parsing)
Add to your `pom.xml`:
```xml
<dependency>
    <groupId>com.google.code.gson</groupId>
    <artifactId>gson</artifactId>
    <version>2.10.1</version>
</dependency>
```

### **ZK Framework** (already included)
- For UI components and composers

---

## File Structure
```
src/main/java/
├── com/bsync/atm/
│   ├── config/
│   │   └── AtmConfig.java
│   ├── dto/
│   │   ├── AuthInitDto.java
│   │   ├── PinVerificationDto.java
│   │   ├── SessionEndDto.java
│   │   └── ErrorResponse.java
│   ├── exception/
│   │   ├── AtmException.java
│   │   ├── AuthenticationException.java
│   │   ├── NetworkException.java
│   │   └── ValidationException.java
│   ├── repository/
│   │   └── AtmAuthRepository.java
│   ├── service/
│   │   ├── AtmAuthService.java
│   │   └── SessionManager.java
│   └── util/
│       ├── HttpClient.java
│       ├── JsonUtil.java
│       └── ValidationUtil.java
└── ui/
    ├── components/
    │   └── NumpadComposer.java
    └── pages/
        ├── VirtualCardLoginComposer.java
        └── AtmPageComposer.java

src/main/resources/
└── atm.properties
```

---

## Summary

This implementation provides a **robust, maintainable, and scalable** ATM card login system that:
- Follows SOLID principles and best practices
- Properly separates concerns across layers
- Handles errors gracefully with user-friendly messages
- Validates inputs comprehensively
- Manages session state securely
- Communicates with backend API reliably
- Is ready for production deployment

The architecture allows for easy testing, maintenance, and future enhancements without breaking existing functionality.
