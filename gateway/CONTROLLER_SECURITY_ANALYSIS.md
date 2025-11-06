# Controller Security Analysis & Recommendations

## Date: November 7, 2025

## Executive Summary

This document provides a comprehensive security analysis of all controllers in the Banking System API Gateway, with special focus on ATM-related endpoints. Multiple **critical security vulnerabilities** and architectural issues have been identified that require immediate attention.

---

## 🚨 Critical Security Issues

### 1. **ATM Endpoints Completely Bypassing Spring Security** ⚠️ CRITICAL

**Issue**: All ATM endpoints (`/atm/**`) are configured with `.permitAll()` in SecurityConfig, effectively bypassing Spring Security entirely.

**Location**: `SecurityConfig.java` line 48-51
```java
// ATM transaction endpoints - Require valid session (validated in service)
.requestMatchers("/atm/**").permitAll() // Session validation done in service layer
```

**Risk Level**: 🔴 **CRITICAL**

**Impact**:
- Anyone can call ATM endpoints without authentication
- No protection against unauthorized access
- Session validation is only at service layer (defense in depth violated)
- Vulnerable to direct attacks bypassing controllers

**Recommended Fix**:
```java
// Option 1: Use custom filter for ATM session validation
.requestMatchers("/atm/auth/init", "/atm/auth/pin", "/atm/session/end").permitAll()
.requestMatchers("/atm/**").hasRole("ATM_SESSION") // Custom filter sets this role

// Option 2: Create ATM authentication filter
.requestMatchers("/atm/**").authenticated() // Then add AtmSessionAuthenticationFilter
```

---

### 2. **Missing Authorization Checks in Controllers** ⚠️ HIGH

**Issue**: Controllers rely solely on SecurityConfig URL patterns for authorization. No method-level security (`@PreAuthorize`) or ownership validation.

**Affected Controllers**:
- `AccountController` - No check if user owns the account
- `CardController` - No check if user owns the card
- `TransactionController` - No check if user owns the account
- `CustomerController` - No check if user can access customer data

**Example Vulnerability in AccountController**:
```java
@GetMapping("/{accountId}")
public ResponseEntity<SuccessResponse<AccountResponse>> getAccount(@PathVariable String accountId) {
    Account account = accountService.getAccount(accountId); // No ownership check!
    return ResponseEntity.ok(SuccessResponse.of(response, metadata));
}
```

**Risk Level**: 🔴 **HIGH**

**Impact**:
- User with CUSTOMER role can access ANY account by guessing account IDs
- Horizontal privilege escalation vulnerability
- IDOR (Insecure Direct Object Reference) vulnerability

**Recommended Fix**:
```java
@GetMapping("/{accountId}")
@PreAuthorize("hasRole('ADMIN') or @accountService.isOwner(authentication.principal.username, #accountId)")
public ResponseEntity<SuccessResponse<AccountResponse>> getAccount(@PathVariable String accountId) {
    // Service should still validate ownership as defense in depth
    Account account = accountService.getAccount(accountId);
    return ResponseEntity.ok(SuccessResponse.of(response, metadata));
}
```

---

### 3. **ATM PIN Change Without Rate Limiting** ⚠️ HIGH

**Issue**: PIN change endpoint has no rate limiting or attempt tracking.

**Location**: `AtmTransactionController.java` line 129
```java
@PostMapping("/pin-change")
public ResponseEntity<?> changePIN(@RequestBody PinChangeRequest request) {
    // No rate limiting
    // No attempt tracking
    // No notification to user
}
```

**Risk Level**: 🔴 **HIGH**

**Impact**:
- Brute force attacks on old PIN
- No user notification of PIN change attempts
- Account compromise risk

**Recommended Fix**:
```java
@PostMapping("/pin-change")
@RateLimiter(name = "pin-change", fallbackMethod = "rateLimitFallback")
public ResponseEntity<?> changePIN(@RequestBody PinChangeRequest request) {
    // Track failed attempts
    // Send SMS/email notification on successful change
    // Lock card after multiple failed attempts
}
```

---

### 4. **Duplicate Controller Endpoints** ⚠️ MEDIUM

**Issue**: AccountController has duplicate endpoint for customer accounts.

**Location**: 
- `AccountController.java` line 101: `GET /api/accounts/customer/{customerId}`
- `CustomerController.java` line 109: `GET /api/customers/{customerId}/accounts`

**Risk Level**: 🟡 **MEDIUM**

**Impact**:
- Confusion in API documentation
- Inconsistent security policies
- Maintenance burden

**Recommended Fix**: Remove duplicate, standardize on REST conventions:
```
Keep: GET /api/customers/{customerId}/accounts (RESTful)
Remove: GET /api/accounts/customer/{customerId}
```

---

### 5. **Missing Input Validation** ⚠️ MEDIUM

**Issue**: Controllers don't use `@Valid` annotation for request body validation.

**Example in AtmAuthController**:
```java
@PostMapping("/init")
public ResponseEntity<?> initAuth(@RequestBody AuthInitRequest request) {
    // Should be: @RequestBody @Valid AuthInitRequest request
}
```

**Risk Level**: 🟡 **MEDIUM**

**Impact**:
- Invalid data reaches service layer
- No standardized validation error responses
- Potential SQL injection or other attacks

**Recommended Fix**:
```java
@PostMapping("/init")
public ResponseEntity<?> initAuth(@RequestBody @Valid AuthInitRequest request) {
    // Validation happens before method execution
}
```

---

### 6. **ATM Session Security Issues** ⚠️ HIGH

**Current Implementation Issues**:

#### a) Weak Session Token Generation
**Location**: Check `AtmAuthService.java` for token generation

**Risk**: If using `UUID.randomUUID()`, tokens might be predictable.

**Recommended**: Use cryptographically secure random:
```java
SecureRandom secureRandom = new SecureRandom();
byte[] tokenBytes = new byte[32];
secureRandom.nextBytes(tokenBytes);
String sessionToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
```

#### b) No Session Timeout Enforcement in Controllers
**Issue**: Session timeout only checked in service layer

**Recommended**: Add controller-level interceptor:
```java
@Component
public class AtmSessionInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // Validate session before reaching controller
        // Reject expired sessions immediately
    }
}
```

#### c) Missing Idempotency Key Enforcement
**Issue**: Idempotency-Key header is optional in some ATM endpoints

**Location**: `AtmTransactionController.java` line 30, 54, 78
```java
@PostMapping("/withdraw")
public ResponseEntity<?> withdraw(
    @RequestBody WithdrawRequest request,
    @RequestHeader("Idempotency-Key") String idempotencyKey) { // Should be required=true
```

**Risk**: Duplicate transactions if network retry occurs

**Fix**: Make mandatory and enforce uniqueness:
```java
@RequestHeader(value = "Idempotency-Key", required = true) String idempotencyKey
```

---

### 7. **Sensitive Data Exposure in Logs** ⚠️ MEDIUM

**Issue**: Controllers log sensitive information.

**Examples**:
```java
// AtmAuthController.java
log.info("PIN verification endpoint called: atmId={}", request.getAtmId());

// AuthController.java
log.info("Login request - RequestID: {}, Username: {}", actualRequestId, request.getUsername());
```

**Risk Level**: 🟡 **MEDIUM**

**Impact**:
- PII exposure in logs
- Compliance violations (PCI-DSS, GDPR)
- Insider threat risk

**Recommended Fix**:
```java
// Don't log usernames in successful operations
log.info("Login request - RequestID: {}", actualRequestId);

// Use DEBUG level for sensitive operations
log.debug("PIN verification for ATM: {}", atmId);
```

---

### 8. **Missing CORS Configuration** ⚠️ MEDIUM

**Issue**: No CORS configuration in SecurityConfig

**Risk Level**: 🟡 **MEDIUM**

**Impact**:
- Frontend applications may face CORS errors
- Need to configure CORS properly for production

**Recommended Fix**:
```java
@Bean
public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(Arrays.asList("https://yourdomain.com"));
    configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));
    configuration.setAllowedHeaders(Arrays.asList("*"));
    configuration.setAllowCredentials(true);
    
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
}
```

---

## 🔍 Controller-Specific Analysis

### 1. AtmAuthController (/atm/auth)

**Purpose**: ATM authentication - card validation, PIN verification, session management

**Endpoints**:
- `POST /atm/auth/init` - Initialize authentication
- `POST /atm/auth/pin` - Verify PIN and create session
- `POST /atm/session/end` - End ATM session

**Security Issues**:
1. ✅ Uses session-based authentication (good)
2. ❌ No rate limiting on PIN verification (allows brute force)
3. ❌ Certificate validation commented out (using dummy thumbprint)
4. ❌ No device fingerprinting for ATM verification
5. ❌ Error responses leak too much information

**Recommendations**:
```java
@PostMapping("/pin")
@RateLimiter(name = "pin-verification", fallbackMethod = "tooManyAttempts")
public ResponseEntity<?> verifyPin(
        @RequestBody @Valid PinVerificationRequest request,
        @RequestHeader(value = "X-ATM-Cert-Serial", required = true) String certSerial,
        @RequestHeader(value = "X-Device-Fingerprint", required = true) String deviceFingerprint,
        HttpServletRequest httpRequest) {
    
    // Validate certificate is not revoked
    if (!certValidationService.isValid(certSerial)) {
        return ResponseEntity.status(403).build();
    }
    
    // Validate device fingerprint matches registered ATM
    if (!atmService.validateFingerprint(request.getAtmId(), deviceFingerprint)) {
        return ResponseEntity.status(403).build();
    }
    
    // Existing PIN verification logic
    PinVerificationResponse response = atmAuthService.verifyPin(request, ...);
    return ResponseEntity.ok(response);
}

public ResponseEntity<?> tooManyAttempts(Exception e) {
    return ResponseEntity.status(429)
        .body(new ErrorResponse("TOO_MANY_ATTEMPTS", "Please try again later"));
}
```

---

### 2. AtmTransactionController (/atm)

**Purpose**: ATM transactions - withdrawals, deposits, transfers, balance inquiry, PIN change

**Endpoints**:
- `POST /atm/withdraw` - Cash withdrawal
- `POST /atm/deposit` - Cash deposit
- `POST /atm/transfer` - Fund transfer
- `GET /atm/balance` - Balance inquiry
- `POST /atm/pin-change` - Change ATM PIN

**Security Issues**:
1. ❌ All endpoints bypass Spring Security (`.permitAll()`)
2. ❌ No transaction amount limits validated in controller
3. ❌ Balance endpoint uses GET with sensitive data in query params
4. ❌ No transaction velocity checks
5. ⚠️ PIN change has no additional verification (2FA, email/SMS OTP)

**Critical Vulnerability - Balance Endpoint**:
```java
// Current (BAD):
@GetMapping("/balance")
public ResponseEntity<?> getBalance(
    @RequestParam String sessionToken,  // ❌ Session token in URL!
    @RequestParam String atmId) {       // ❌ Logged in access logs!
```

**Risk**: Session tokens exposed in:
- Browser history
- Server access logs
- Proxy logs
- Referrer headers

**Fix**:
```java
// Recommended (GOOD):
@PostMapping("/balance")
public ResponseEntity<?> getBalance(
    @RequestBody BalanceRequest request) {  // ✅ In request body
    // Session token not in URL
}

// OR use header:
@GetMapping("/balance")
public ResponseEntity<?> getBalance(
    @RequestHeader("X-Session-Token") String sessionToken,
    @RequestParam String atmId) {
```

**Other Recommendations**:
```java
@PostMapping("/withdraw")
@RateLimiter(name = "atm-withdrawal")
public ResponseEntity<?> withdraw(
        @RequestBody @Valid WithdrawRequest request,
        @RequestHeader(value = "Idempotency-Key", required = true) String idempotencyKey) {
    
    // Validate amount limits in controller as first defense
    if (request.getAmount().compareTo(MAX_WITHDRAWAL_AMOUNT) > 0) {
        return ResponseEntity.status(400)
            .body(new ErrorResponse("AMOUNT_EXCEEDED", "Maximum withdrawal limit exceeded"));
    }
    
    // Check transaction velocity
    if (transactionVelocityService.exceededLimit(request.getSessionToken())) {
        return ResponseEntity.status(429)
            .body(new ErrorResponse("TOO_MANY_TRANSACTIONS", "Daily transaction limit reached"));
    }
    
    WithdrawResponse response = transactionService.withdraw(request, idempotencyKey);
    return ResponseEntity.ok(response);
}
```

---

### 3. AuthController (/api/auth)

**Purpose**: API authentication - login, token refresh, logout, user management

**Endpoints**:
- `POST /api/auth/login` - Login (get JWT tokens)
- `POST /api/auth/refresh` - Refresh access token
- `POST /api/auth/logout` - Logout (revoke refresh token)
- `POST /api/auth/register` - Register new user
- `POST /api/auth/forgot-password` - Initiate password reset
- `POST /api/auth/reset-password` - Reset password with token
- `POST /api/auth/change-password` - Change password (authenticated)
- `GET /api/auth/me` - Get current user info

**Security Issues**:
1. ⚠️ Hardcoded fallback users (for backward compatibility)
2. ⚠️ Reset token returned in API response (dev only, but dangerous)
3. ❌ No rate limiting on login/registration
4. ❌ No CAPTCHA on registration
5. ⚠️ Password change doesn't invalidate existing tokens

**Recommendations**:
```java
@PostMapping("/login")
@RateLimiter(name = "login", fallbackMethod = "loginRateLimitExceeded")
public ResponseEntity<SuccessResponse<LoginResponse>> login(
        @RequestBody @Valid LoginRequest request,
        @RequestHeader(value = "X-Request-ID", required = false) String requestId,
        @RequestHeader(value = "X-Captcha-Token", required = true) String captchaToken,
        HttpServletRequest httpRequest) {
    
    // Verify CAPTCHA
    if (!captchaService.verify(captchaToken, httpRequest.getRemoteAddr())) {
        return ResponseEntity.status(400).build();
    }
    
    // Track login attempts by IP
    loginAttemptService.recordAttempt(httpRequest.getRemoteAddr());
    
    // Rest of login logic...
}

@PostMapping("/forgot-password")
public ResponseEntity<SuccessResponse<ForgotPasswordResponse>> forgotPassword(
        @RequestBody ForgotPasswordRequest request,
        @RequestHeader(value = "X-Request-ID", required = false) String requestId) {
    
    String resetToken = userService.initiatePasswordReset(request.getEmail());
    
    // REMOVE reset token from response in production
    ForgotPasswordResponse response = new ForgotPasswordResponse(
        "If the email exists, a password reset link has been sent"
        // Do NOT include resetToken here!
    );
    
    return ResponseEntity.ok(SuccessResponse.of(response, metadata));
}

@PostMapping("/change-password")
public ResponseEntity<SuccessResponse<ChangePasswordResponse>> changePassword(...) {
    // Change password
    boolean success = userService.changePassword(...);
    
    if (success) {
        // Revoke all existing refresh tokens for this user
        refreshTokenService.revokeAllForUser(username);
        
        // Send notification email
        emailService.sendPasswordChangedNotification(username);
        
        return ResponseEntity.ok(...);
    }
}
```

---

### 4. AccountController (/api/accounts)

**Purpose**: Account management - CRUD operations for customer accounts

**Endpoints**:
- `POST /api/accounts` - Create account
- `GET /api/accounts/{accountId}` - Get account details
- `PUT /api/accounts/{accountId}` - Update account
- `POST /api/accounts/{accountId}/close` - Close account
- `GET /api/accounts/customer/{customerId}` - Get customer accounts (DUPLICATE)

**Security Issues**:
1. ❌ **Critical**: No ownership validation (any CUSTOMER can access any account)
2. ❌ Duplicate endpoint with CustomerController
3. ❌ No audit logging for sensitive operations (close account)
4. ⚠️ Account closure doesn't check for pending transactions

**Critical Fix Needed**:
```java
@GetMapping("/{accountId}")
@PreAuthorize("hasRole('ADMIN') or @accountService.isOwner(authentication.principal.username, #accountId)")
public ResponseEntity<SuccessResponse<AccountResponse>> getAccount(
        @PathVariable String accountId,
        @RequestHeader(value = "X-Request-ID", required = false) String requestId,
        @AuthenticationPrincipal UserDetails userDetails) {
    
    // Double-check ownership in service as defense in depth
    Account account = accountService.getAccountWithOwnershipCheck(accountId, userDetails.getUsername());
    
    // Audit log for sensitive data access
    auditService.logAccountAccess(userDetails.getUsername(), accountId, "VIEW");
    
    AccountResponse response = AccountResponse.fromEntity(account);
    return ResponseEntity.ok(SuccessResponse.of(response, metadata));
}

@PostMapping("/{accountId}/close")
@PreAuthorize("hasRole('ADMIN') or @accountService.isOwner(authentication.principal.username, #accountId)")
public ResponseEntity<SuccessResponse<AccountResponse>> closeAccount(
        @PathVariable String accountId,
        @RequestBody @Valid CloseAccountRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {
    
    // Check for pending transactions
    if (transactionService.hasPendingTransactions(accountId)) {
        throw new IllegalStateException("Cannot close account with pending transactions");
    }
    
    Account account = accountService.closeAccount(accountId, request);
    
    // Audit log for account closure
    auditService.logAccountClosure(userDetails.getUsername(), accountId, request.getReason());
    
    // Send notification
    notificationService.sendAccountClosureConfirmation(account.getCustomerId());
    
    return ResponseEntity.ok(SuccessResponse.of(response, metadata));
}
```

---

### 5. CardController (/api/cards)

**Purpose**: Card management - issuance, retrieval, transaction history

**Endpoints**:
- `POST /api/cards` - Issue new card
- `GET /api/cards/{cardId}` - Get card details
- `GET /api/cards/account/{accountId}` - Get cards for account
- `GET /api/cards/{cardId}/transactions` - Get card transactions (deprecated)
- `GET /api/cards/{cardId}/transactions/filter` - Get filtered transactions

**Security Issues**:
1. ❌ No ownership validation (any TELLER can access any card)
2. ⚠️ Card number masking only in response DTO (check if masked in logs)
3. ❌ No card activation workflow
4. ❌ No limits on transaction queries (could be used for DoS)

**Recommendations**:
```java
@PostMapping
@PreAuthorize("hasAnyRole('ADMIN', 'TELLER')")
public ResponseEntity<SuccessResponse<CardResponse>> issueCard(
        @RequestBody @Valid IssueCardRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {
    
    // Verify teller has permission to issue card for this customer
    if (!authorizationService.canIssuedCard(userDetails.getUsername(), request.getAccountId())) {
        throw new AccessDeniedException("Not authorized to issue card for this account");
    }
    
    CardResponse card = cardService.issueCard(request);
    
    // Audit log
    auditService.logCardIssuance(userDetails.getUsername(), card.getCardId(), request.getAccountId());
    
    // Card starts as INACTIVE - requires activation
    // Send activation instructions to customer
    
    return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of(card));
}

@GetMapping("/{cardId}/transactions/filter")
@PreAuthorize("hasAnyRole('ADMIN', 'TELLER') or @cardService.isOwner(authentication.principal.username, #cardId)")
public ResponseEntity<SuccessResponse<List<TransactionResponse>>> getCardTransactionsWithFilters(
        @PathVariable String cardId,
        @RequestParam(required = false, defaultValue = "0") Integer page,
        @RequestParam(required = false, defaultValue = "20") @Max(100) Integer size, // Limit max page size
        ...) {
    
    // Existing logic
}
```

---

### 6. TransactionController (/api/transactions)

**Purpose**: Transaction history and search

**Endpoints**:
- `GET /api/transactions?accountId={accountId}` - Get transaction history
- `GET /api/transactions/{id}` - Get transaction by ID
- `POST /api/transactions/search` - Search with filters
- `GET /api/transactions/{id}/status` - Get transaction status

**Security Issues**:
1. ❌ No ownership validation on accountId query parameter
2. ❌ Search endpoint could be abused for data mining
3. ⚠️ No pagination limit enforcement (default 50 could be too high)

**Recommendations**:
```java
@GetMapping
@PreAuthorize("hasAnyRole('ADMIN', 'TELLER', 'CUSTOMER')")
public ResponseEntity<SuccessResponse<List<TransactionResponse>>> getTransactionHistory(
        @RequestParam String accountId,
        @AuthenticationPrincipal UserDetails userDetails) {
    
    // Validate ownership for CUSTOMER role
    if (userDetails.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_CUSTOMER"))) {
        if (!accountService.isOwner(userDetails.getUsername(), accountId)) {
            throw new AccessDeniedException("Not authorized to view transactions for this account");
        }
    }
    
    List<TransactionResponse> transactions = transactionService.getTransactionHistory(accountId);
    return ResponseEntity.ok(SuccessResponse.of(transactions));
}

@PostMapping("/search")
@RateLimiter(name = "transaction-search") // Prevent abuse
public ResponseEntity<SuccessResponse<List<TransactionResponse>>> searchTransactions(
        @RequestBody @Valid TransactionSearchRequest searchRequest,
        @AuthenticationPrincipal UserDetails userDetails) {
    
    // Validate access to account
    if (userDetails.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_CUSTOMER"))) {
        if (!accountService.isOwner(userDetails.getUsername(), searchRequest.getAccountId())) {
            throw new AccessDeniedException("Not authorized");
        }
    }
    
    // Limit search scope for CUSTOMER role
    if (userDetails.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_CUSTOMER"))) {
        // Customers can only search last 90 days
        if (searchRequest.getStartDate().isBefore(LocalDateTime.now().minusDays(90))) {
            searchRequest.setStartDate(LocalDateTime.now().minusDays(90));
        }
    }
    
    // Audit log search queries (for compliance)
    auditService.logTransactionSearch(userDetails.getUsername(), searchRequest);
    
    PaginatedResponse<TransactionResponse> paginatedResult = transactionService.searchTransactions(searchRequest);
    return ResponseEntity.ok(SuccessResponse.of(paginatedResult.getData(), metadata));
}
```

---

### 7. CustomerController (/api/customers)

**Purpose**: Customer profile management

**Endpoints**:
- `POST /api/customers` - Create customer
- `GET /api/customers/{customerId}` - Get customer details
- `PUT /api/customers/{customerId}` - Update customer
- `GET /api/customers/search` - Search customers
- `GET /api/customers/{customerId}/accounts` - Get customer accounts

**Security Issues**:
1. ❌ No validation that CUSTOMER role can only access their own profile
2. ❌ Search endpoint could leak PII
3. ⚠️ Update endpoint doesn't validate which fields can be changed
4. ❌ No audit logging for PII access

**Recommendations**:
```java
@GetMapping("/{customerId}")
@PreAuthorize("hasRole('ADMIN') or hasRole('TELLER') or @customerService.isCurrentUser(authentication.principal.username, #customerId)")
public ResponseEntity<SuccessResponse<CustomerResponse>> getCustomer(
        @PathVariable String customerId,
        @AuthenticationPrincipal UserDetails userDetails) {
    
    Customer customer = customerService.getCustomer(customerId);
    
    // Audit log PII access
    auditService.logPIIAccess(userDetails.getUsername(), customerId, "CUSTOMER_VIEW");
    
    CustomerResponse response = CustomerResponse.fromEntity(customer);
    return ResponseEntity.ok(SuccessResponse.of(response, metadata));
}

@GetMapping("/search")
@PreAuthorize("hasAnyRole('ADMIN', 'TELLER')") // Only staff can search
@RateLimiter(name = "customer-search")
public ResponseEntity<SuccessResponse<List<CustomerResponse>>> searchCustomers(
        @RequestParam(required = false) String email,
        @RequestParam(required = false) String phone,
        @RequestParam(required = false) String customerNumber,
        @AuthenticationPrincipal UserDetails userDetails) {
    
    // At least one search criteria required
    if (email == null && phone == null && customerNumber == null) {
        throw new IllegalArgumentException("At least one search criteria required");
    }
    
    List<Customer> customers = customerService.searchCustomers(email, phone, customerNumber);
    
    // Audit log all searches
    auditService.logCustomerSearch(userDetails.getUsername(), email, phone, customerNumber);
    
    List<CustomerResponse> responses = customers.stream()
            .map(CustomerResponse::fromEntity)
            .collect(Collectors.toList());
    
    return ResponseEntity.ok(SuccessResponse.of(responses, metadata));
}

@PutMapping("/{customerId}")
@PreAuthorize("hasRole('ADMIN') or hasRole('TELLER') or @customerService.isCurrentUser(authentication.principal.username, #customerId)")
public ResponseEntity<SuccessResponse<CustomerResponse>> updateCustomer(
        @PathVariable String customerId,
        @RequestBody @Valid UpdateCustomerRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {
    
    // CUSTOMER role can only update limited fields
    if (userDetails.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_CUSTOMER"))) {
        // Validate only allowed fields are set
        request.validateCustomerUpdatableFields();
    }
    
    Customer customer = customerService.updateCustomer(customerId, request);
    
    // Audit log
    auditService.logCustomerUpdate(userDetails.getUsername(), customerId, request.getChangedFields());
    
    CustomerResponse response = CustomerResponse.fromEntity(customer);
    return ResponseEntity.ok(SuccessResponse.of(response, metadata));
}
```

---

## 📋 Summary of Conflicts & Inconsistencies

### 1. Duplicate Endpoints
| Endpoint 1 | Endpoint 2 | Recommendation |
|------------|-----------|----------------|
| `GET /api/accounts/customer/{customerId}` | `GET /api/customers/{customerId}/accounts` | **Remove first, keep second (RESTful)** |

### 2. Authentication Conflicts
| Controller | Current Auth | Should Be |
|------------|-------------|-----------|
| AtmAuthController | Session-based (Redis) | ✅ Correct |
| AuthController | JWT-based | ✅ Correct |
| AtmTransactionController | Session-based via service | ❌ **Should use custom filter** |
| All /api/* controllers | JWT via SecurityConfig | ⚠️ **Need ownership validation** |

### 3. Inconsistent Error Handling
- AtmAuthController: Custom ErrorResponse record
- AuthController: Returns empty 401/400 responses
- Other controllers: Rely on global exception handler

**Recommendation**: Standardize on global exception handler with custom exceptions

---

## 🎯 Recommended Action Plan

### Phase 1: Critical Security Fixes (Immediate - Week 1)

**Priority: 🔴 CRITICAL**

1. **Create ATM Session Authentication Filter**
   ```java
   @Component
   public class AtmSessionAuthenticationFilter extends OncePerRequestFilter {
       @Override
       protected void doFilterInternal(HttpServletRequest request, 
                                     HttpServletResponse response, 
                                     FilterChain filterChain) {
           // Extract session token from header (not query param!)
           // Validate session with AtmAuthService
           // Set Authentication in SecurityContext
           // Continue filter chain or reject
       }
   }
   ```

2. **Add Ownership Validation to All Controllers**
   - Create `@PreAuthorize` expressions
   - Add ownership check methods in services
   - Test with different user roles

3. **Fix Balance Endpoint Security**
   - Change from GET to POST
   - Move session token to request body or header
   - Update documentation

4. **Add Rate Limiting**
   - Install Resilience4j
   - Add rate limiters to sensitive endpoints:
     - Login (5 attempts/minute)
     - PIN verification (3 attempts/5 minutes)
     - ATM transactions (10 transactions/minute)
     - Password reset (2 attempts/hour)

### Phase 2: Authentication & Authorization (Week 2)

**Priority: 🔴 HIGH**

1. **Implement Method-Level Security**
   - Enable `@EnableGlobalMethodSecurity(prePostEnabled = true)`
   - Add `@PreAuthorize` to all controller methods
   - Create custom security expressions

2. **Add CAPTCHA to Registration/Login**
   - Integrate Google reCAPTCHA v3
   - Add verification service
   - Update controllers

3. **Implement Session Monitoring**
   - Track active ATM sessions
   - Alert on concurrent sessions
   - Add session revocation API

4. **Add Audit Logging**
   - Create audit service
   - Log all sensitive operations:
     - Account access
     - PII viewing
     - Transaction queries
     - Configuration changes
   - Store in separate audit database

### Phase 3: Data Protection (Week 3)

**Priority: 🟡 MEDIUM**

1. **Implement Field-Level Encryption**
   - Encrypt PINs at rest
   - Encrypt card CVV
   - Use AWS KMS or similar

2. **Add Data Masking**
   - Mask card numbers in logs
   - Mask account numbers in non-admin views
   - Redact PII from error messages

3. **Secure Logging**
   - Remove sensitive data from logs
   - Use structured logging (JSON)
   - Implement log aggregation (ELK stack)

4. **Add Input Sanitization**
   - Validate all inputs with `@Valid`
   - Add custom validators
   - Sanitize for SQL injection, XSS

### Phase 4: Operational Security (Week 4)

**Priority: 🟡 MEDIUM**

1. **Add Health Checks**
   - Database connectivity
   - Redis connectivity
   - External service availability

2. **Implement Circuit Breakers**
   - Protect external service calls
   - Graceful degradation
   - Fallback responses

3. **Add Monitoring & Alerts**
   - Failed login attempts
   - Unusual transaction patterns
   - High error rates
   - Session anomalies

4. **Security Headers**
   - Add CORS configuration
   - Set security headers (HSTS, CSP, etc.)
   - Implement content type validation

### Phase 5: Compliance & Documentation (Week 5)

**Priority: 🟢 LOW**

1. **API Documentation**
   - Add OpenAPI/Swagger
   - Document authentication flows
   - Add security requirements to each endpoint

2. **Security Testing**
   - Add integration tests for auth
   - Test authorization boundaries
   - Penetration testing

3. **Compliance Checks**
   - PCI-DSS compliance review
   - GDPR compliance (if applicable)
   - Data retention policies

---

## 🔒 Production Readiness Checklist

### Authentication & Authorization
- [ ] ATM endpoints use custom authentication filter
- [ ] All API endpoints have role-based access control
- [ ] Ownership validation on all resource access
- [ ] Rate limiting on all authentication endpoints
- [ ] CAPTCHA on registration and sensitive operations
- [ ] Multi-factor authentication for admin operations

### Data Protection
- [ ] PINs encrypted at rest
- [ ] Sensitive data encrypted in transit (HTTPS)
- [ ] PII masked in logs
- [ ] Card numbers masked in responses
- [ ] Field-level encryption for sensitive data
- [ ] Secure key management (HSM/KMS)

### Session Management
- [ ] Secure session token generation
- [ ] Session timeout enforcement
- [ ] Session revocation on logout
- [ ] Concurrent session detection
- [ ] Session fixation protection

### Input Validation
- [ ] All request DTOs use `@Valid`
- [ ] Custom validators for business rules
- [ ] Input sanitization for SQL injection
- [ ] Input sanitization for XSS
- [ ] Max file size limits (if applicable)

### Error Handling
- [ ] Consistent error response format
- [ ] No sensitive data in error messages
- [ ] Proper HTTP status codes
- [ ] Global exception handler
- [ ] Error logging with correlation IDs

### Monitoring & Logging
- [ ] Audit logging for all sensitive operations
- [ ] Security event logging
- [ ] Centralized logging (ELK, CloudWatch, etc.)
- [ ] Alert on suspicious activities
- [ ] Performance monitoring

### Infrastructure
- [ ] HTTPS/TLS enabled
- [ ] mTLS for ATM communication
- [ ] Certificate validation (OCSP/CRL)
- [ ] DDoS protection
- [ ] Web Application Firewall (WAF)

### Compliance
- [ ] PCI-DSS compliance
- [ ] GDPR compliance (if applicable)
- [ ] Data retention policies
- [ ] Right to erasure (GDPR)
- [ ] Data breach notification process

---

## 📚 Recommended Libraries & Tools

### Security
- **Spring Security**: Core security framework ✅ Already using
- **Resilience4j**: Rate limiting, circuit breakers
- **OWASP Java Encoder**: XSS prevention
- **Tink**: Cryptography library by Google
- **Bouncy Castle**: Additional crypto algorithms

### Monitoring
- **Spring Boot Actuator**: Health checks, metrics ✅ Should enable
- **Micrometer**: Metrics collection
- **Prometheus**: Metrics storage
- **Grafana**: Metrics visualization
- **ELK Stack**: Centralized logging

### API Documentation
- **Springdoc OpenAPI**: Auto-generate API docs
- **Swagger UI**: Interactive API explorer

### Testing
- **Spring Security Test**: Security testing utilities
- **OWASP ZAP**: Automated security testing
- **Burp Suite**: Manual security testing

---

## 🎓 Security Best Practices

### 1. Defense in Depth
- Multiple layers of security
- Controller → Service → Repository
- Each layer validates independently

### 2. Principle of Least Privilege
- Users have minimum necessary permissions
- Role-based access control
- Time-limited permissions

### 3. Fail Securely
- Default deny approach
- Secure error handling
- No information leakage

### 4. Don't Trust User Input
- Validate everything
- Sanitize inputs
- Use parameterized queries

### 5. Keep Security Simple
- Avoid complex custom crypto
- Use established libraries
- Follow OWASP guidelines

### 6. Assume Breach
- Monitor for anomalies
- Quick incident response
- Regular security audits

---

## 📞 Next Steps & Support

### Immediate Actions Required:
1. **Review this document with the development team**
2. **Prioritize critical security fixes (Phase 1)**
3. **Set up security testing environment**
4. **Schedule penetration testing**
5. **Create security incident response plan**

### Questions to Answer:
1. What is the timeline for production deployment?
2. What compliance standards must be met (PCI-DSS, GDPR, etc.)?
3. Is there a security team for review?
4. What is the budget for security tools/services?
5. What is the risk appetite for the organization?

### Resources:
- **OWASP Top 10**: https://owasp.org/www-project-top-ten/
- **Spring Security Docs**: https://docs.spring.io/spring-security/
- **PCI-DSS Requirements**: https://www.pcisecuritystandards.org/
- **NIST Cybersecurity Framework**: https://www.nist.gov/cyberframework

---

**Document Version**: 1.0  
**Last Updated**: November 7, 2025  
**Next Review**: Before Production Deployment  
**Classification**: Internal - Security Sensitive
