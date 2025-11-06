# Authentication Implementation Guide

## Overview

The Banking System API Gateway implements a **dual authentication strategy**:

1. **JWT-based Authentication** for API endpoints (`/api/**`)
2. **Session-based Authentication** for ATM operations (`/atm/**`)

This design provides appropriate security for different client types while maintaining stateless API access and stateful ATM sessions.

---

## Architecture

### JWT Authentication (API Endpoints)

```
┌─────────┐          ┌──────────┐          ┌────────────┐          ┌──────────┐
│ Client  │──Login──>│   Auth   │──Token──>│   JWT      │──Valid──>│Protected │
│         │          │Controller│          │Filter      │          │Endpoint  │
└─────────┘          └──────────┘          └────────────┘          └──────────┘
                          │                       │
                          │                       ▼
                          │                  ┌──────────┐
                          └─────Invalid─────>│ 401/403  │
                                             └──────────┘
```

### Session Authentication (ATM Endpoints)

```
┌─────────┐          ┌──────────┐          ┌────────────┐          ┌──────────┐
│   ATM   │──Init───>│   ATM    │──PIN────>│  Session   │──Valid──>│   ATM    │
│ Machine │          │Auth Ctrl │Verify    │ Repository │          │Operations│
└─────────┘          └──────────┘          └────────────┘          └──────────┘
                          │                       │
                          │                       ▼
                          └─────Invalid─────> Session  
                                             └──Expired──┘
```

---

## JWT Authentication Implementation

### 1. Login Endpoint

**Endpoint:** `POST /api/auth/login`

**Request:**
```json
{
  "username": "admin",
  "password": "admin123"
}
```

**Response:**
```json
{
  "data": {
    "accessToken": "eyJhbGciOiJIUzUxMiJ9...",
    "tokenType": "Bearer",
    "expiresIn": 86400,
    "username": "admin",
    "role": "ADMIN"
  },
  "metadata": {
    "requestId": "uuid",
    "timestamp": [...],
    "version": "v1"
  }
}
```

### 2. Using JWT Tokens

Include the token in the `Authorization` header for all API requests:

```bash
curl -X GET "http://localhost:8080/api/customers/CUST000001" \
  -H "Authorization: Bearer eyJhbGciOiJIUzUxMiJ9..."
```

### 3. Token Validation

**Endpoint:** `GET /api/auth/me`

Returns current user information from the JWT token:

```json
{
  "data": {
    "username": "admin",
    "role": "ADMIN"
  }
}
```

---

## Role-Based Access Control (RBAC)

The system implements three roles with different access levels:

### ADMIN Role
- Full access to all API endpoints
- Can manage customers, accounts, cards, and transactions
- User: `admin` / Password: `admin123`

### TELLER Role
- Access to customer and account management
- Can view and manage transactions
- Cannot access admin-specific operations
- User: `teller` / Password: `teller123`

### CUSTOMER Role
- Limited access to transaction queries
- Can view own account information
- User: `customer` / Password: `customer123`

### Endpoint Access Matrix

| Endpoint Pattern | ADMIN | TELLER | CUSTOMER |
|-----------------|-------|--------|----------|
| `/api/customers/**` | ✅ | ✅ | ❌ |
| `/api/accounts/**` | ✅ | ✅ | ❌ |
| `/api/cards/**` | ✅ | ✅ | ❌ |
| `/api/transactions/**` | ✅ | ✅ | ✅ |
| `/api/auth/**` | ✅ | ✅ | ✅ |
| `/atm/**` | ✅ (No JWT) | ✅ (No JWT) | ✅ (No JWT) |

---

## Session-Based Authentication (ATM)

ATM endpoints use **session tokens** stored in Redis with a **180-second timeout**.

### Authentication Flow

1. **Initialize Session:**
   ```bash
   POST /atm/auth/init
   {
     "cardNumber": "4532123456789012"
   }
   ```

2. **Verify PIN:**
   ```bash
   POST /atm/auth/pin
   {
     "sessionToken": "xxx",
     "pin": "1234"
   }
   ```

3. **Perform Operations:**
   ```bash
   POST /atm/transactions/balance
   {
     "sessionToken": "xxx"
   }
   ```

### Session Management

- **Timeout:** 180 seconds (3 minutes)
- **Storage:** Redis (in-memory)
- **Validation:** Service layer validates session on each request
- **No JWT Required:** ATM endpoints bypass JWT filter

---

## Security Configuration

### Spring Security Setup

```java
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    
    @Bean
    @Profile("!test")
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        return http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> 
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Public endpoints
                .requestMatchers("/api/auth/login").permitAll()
                .requestMatchers("/atm/auth/init", "/atm/auth/pin").permitAll()
                
                // ATM endpoints (session-based)
                .requestMatchers("/atm/**").permitAll()
                
                // API endpoints (JWT-based)
                .requestMatchers("/api/customers/**").hasAnyRole("ADMIN", "TELLER")
                .requestMatchers("/api/accounts/**").hasAnyRole("ADMIN", "TELLER")
                .requestMatchers("/api/cards/**").hasAnyRole("ADMIN", "TELLER")
                .requestMatchers("/api/transactions/**")
                    .hasAnyRole("ADMIN", "TELLER", "CUSTOMER")
                
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, 
                UsernamePasswordAuthenticationFilter.class)
            .build();
    }
}
```

### JWT Configuration (application.properties)

```properties
# JWT Configuration
jwt.secret=YourSecretKeyForBankingSystemThatIsAtLeast256BitsLongForHS256AlgorithmPleaseChangeInProduction
jwt.expiration=86400000

# Security Profile (default is production mode)
spring.profiles.active=default
```

---

## Implementation Components

### 1. JwtUtil.java
Handles JWT token generation and validation:
- `generateToken(username, role)` - Creates JWT token
- `validateToken(token, username)` - Validates token
- `extractUsername(token)` - Extracts username from token
- `extractRole(token)` - Extracts role from token

### 2. JwtAuthenticationFilter.java
Spring Security filter that:
- Intercepts all requests
- Extracts Bearer token from Authorization header
- Skips ATM endpoints (they use session-based auth)
- Sets Spring Security context with user and role

### 3. AuthController.java
Provides authentication endpoints:
- `POST /api/auth/login` - User login and token generation
- `GET /api/auth/me` - Get current user info

### 4. SecurityConfig.java
Main security configuration:
- Defines endpoint access rules
- Configures JWT filter chain
- Sets up role-based access control
- Profile-based configuration (production vs test)

---

## Testing Authentication

### 1. Test JWT Login

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username": "admin", "password": "admin123"}'
```

### 2. Test Protected Endpoint (Without Token)

```bash
curl -X GET http://localhost:8080/api/customers/search
# Expected: 401 Unauthorized or 403 Forbidden
```

### 3. Test Protected Endpoint (With Token)

```bash
TOKEN="your_jwt_token_here"

curl -X GET http://localhost:8080/api/customers/search \
  -H "Authorization: Bearer $TOKEN"
# Expected: 200 OK with customer list
```

### 4. Test Role Access

```bash
# Login as TELLER
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username": "teller", "password": "teller123"}'

# Try accessing customer endpoint (should work)
curl -X GET http://localhost:8080/api/customers/search \
  -H "Authorization: Bearer $TELLER_TOKEN"
```

### 5. Test ATM Session (No JWT)

```bash
# ATM authentication doesn't require JWT
curl -X POST http://localhost:8080/atm/auth/init \
  -H "Content-Type: application/json" \
  -d '{"cardNumber": "4532123456789012"}'
```

---

## Production Considerations

### 🔒 Security Enhancements

1. **Replace Hardcoded Users**
   - Implement database-backed user service
   - Use proper password hashing (BCrypt already configured)
   - Store user credentials securely

2. **JWT Secret Management**
   - Use environment variables or secure vaults
   - Rotate secrets regularly
   - Use strong, random secrets (minimum 256 bits)

3. **HTTPS/TLS**
   - Enable TLS for all endpoints
   - Consider mTLS for ATM operations
   - Use valid SSL certificates

4. **Rate Limiting**
   - Implement rate limiting on login endpoint
   - Prevent brute force attacks
   - Use tools like Bucket4j or Spring Cloud Gateway

5. **Refresh Tokens**
   - Implement refresh token mechanism
   - Short-lived access tokens (15 minutes)
   - Long-lived refresh tokens (7 days)

6. **Password Policies**
   - Enforce password complexity
   - Implement password expiration
   - Track password history

7. **Account Lockout**
   - Lock accounts after failed attempts (e.g., 5 failed logins)
   - Implement unlock mechanism (email/admin)
   - Log security events

8. **Audit Logging**
   - Log all authentication attempts
   - Track token usage and expiration
   - Monitor suspicious activities

### 📊 Monitoring

1. **Metrics to Track**
   - Login success/failure rates
   - Token validation failures
   - Session timeout events
   - Role-based access violations

2. **Alerts**
   - Multiple failed login attempts
   - Invalid token usage patterns
   - Unauthorized access attempts
   - Session hijacking indicators

### 🧪 Testing Strategy

1. **Unit Tests**
   - Test JWT generation and validation
   - Test role-based access control
   - Test session management

2. **Integration Tests**
   - Test authentication flow end-to-end
   - Test concurrent sessions
   - Test token expiration

3. **Security Tests**
   - Test with expired tokens
   - Test with manipulated tokens
   - Test with invalid credentials
   - Test role escalation attempts

---

## Example Usage Scenarios

### Scenario 1: Web Application Login

```javascript
// Frontend code example
async function login(username, password) {
  const response = await fetch('/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  });
  
  const data = await response.json();
  localStorage.setItem('jwt_token', data.data.accessToken);
  localStorage.setItem('user_role', data.data.role);
  
  return data.data;
}

async function fetchCustomers() {
  const token = localStorage.getItem('jwt_token');
  
  const response = await fetch('/api/customers/search', {
    headers: {
      'Authorization': `Bearer ${token}`
    }
  });
  
  return response.json();
}
```

### Scenario 2: ATM Machine Integration

```java
// ATM machine code example
public class ATMClient {
    
    public String initializeSession(String cardNumber) {
        // Step 1: Initialize session
        AuthInitDto request = new AuthInitDto(cardNumber);
        SessionResponse session = atmAuthService.initSession(request);
        return session.getSessionToken();
    }
    
    public boolean verifyPin(String sessionToken, String pin) {
        // Step 2: Verify PIN
        PinVerificationDto request = new PinVerificationDto(sessionToken, pin);
        boolean verified = atmAuthService.verifyPin(request);
        return verified;
    }
    
    public BigDecimal checkBalance(String sessionToken) {
        // Step 3: Perform operation
        BalanceRequest request = new BalanceRequest(sessionToken);
        BalanceResponse balance = atmTransactionService.checkBalance(request);
        return balance.getAvailableBalance();
    }
}
```

---

## Troubleshooting

### Issue: 401 Unauthorized on API Endpoints

**Cause:** Missing or invalid JWT token

**Solution:**
1. Ensure you're including the Authorization header
2. Check token format: `Bearer <token>`
3. Verify token hasn't expired
4. Re-login to get a fresh token

### Issue: 403 Forbidden

**Cause:** Insufficient role permissions

**Solution:**
1. Check your user role with `/api/auth/me`
2. Verify endpoint requires your role
3. Login with appropriate user credentials

### Issue: ATM Session Expired

**Cause:** 180-second timeout exceeded

**Solution:**
1. Re-initialize session with `/atm/auth/init`
2. Complete PIN verification within timeout
3. Consider increasing timeout for production (config in service)

### Issue: JWT Token Invalid

**Cause:** Token signature mismatch or expired

**Solution:**
1. Check JWT secret in application.properties
2. Ensure same secret is used for generation and validation
3. Verify token expiration time
4. Re-login to get new token

---

## API Quick Reference

### Authentication Endpoints

| Endpoint | Method | Auth | Description |
|----------|--------|------|-------------|
| `/api/auth/login` | POST | None | User login, returns JWT |
| `/api/auth/me` | GET | JWT | Get current user info |

### ATM Authentication Endpoints

| Endpoint | Method | Auth | Description |
|----------|--------|------|-------------|
| `/atm/auth/init` | POST | None | Initialize ATM session |
| `/atm/auth/pin` | POST | None | Verify PIN, activate session |

### Protected API Endpoints

All endpoints under `/api/*` (except `/api/auth/login`) require JWT authentication with appropriate roles.

See [REST_API_REQUIREMENTS_REPORT.md](./REST_API_REQUIREMENTS_REPORT.md) for complete API documentation.

---

## Version History

| Version | Date | Changes |
|---------|------|---------|
| 1.0.0 | 2025-11-07 | Initial implementation |
| | | - JWT authentication for API endpoints |
| | | - Session-based authentication for ATM |
| | | - Role-based access control (ADMIN, TELLER, CUSTOMER) |
| | | - Hardcoded demo users |

---

## Next Steps

1. ✅ **Test authentication system** (Completed)
2. 🔄 **Replace hardcoded users with database service** (Pending)
3. 🔄 **Implement user registration** (Pending)
4. 🔄 **Add refresh token mechanism** (Pending)
5. 🔄 **Enable HTTPS/TLS** (Pending)
6. 🔄 **Implement rate limiting** (Pending)
7. 🔄 **Add comprehensive audit logging** (Pending)

---

## Support

For questions or issues related to authentication:
- Review this guide thoroughly
- Check application logs for detailed error messages
- Verify JWT token format and expiration
- Test with provided demo users first

**Support Contact:** support@finsync.com
