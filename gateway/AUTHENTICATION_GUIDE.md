# Authentication & User Management Guide

## Overview

The Banking System API Gateway provides a complete authentication and user management system with:

- **JWT-based authentication** with access and refresh tokens
- **User registration** with password strength validation
- **Password reset** functionality
- **Password change** for authenticated users
- **Account lockout** after failed login attempts
- **Role-based access control** (RBAC)

## Table of Contents

1. [Authentication Flow](#authentication-flow)
2. [User Registration](#user-registration)
3. [Login](#login)
4. [Token Refresh](#token-refresh)
5. [Password Reset](#password-reset)
6. [Password Change](#password-change)
7. [Logout](#logout)
8. [Security Features](#security-features)
9. [Password Requirements](#password-requirements)
10. [Error Handling](#error-handling)

---

## Authentication Flow

```
┌─────────┐                    ┌──────────┐                    ┌──────────┐
│ Client  │                    │   API    │                    │  Redis   │
└────┬────┘                    └────┬─────┘                    └────┬─────┘
     │                              │                                │
     │  1. POST /api/auth/login     │                                │
     ├─────────────────────────────>│                                │
     │  username & password          │                                │
     │                              │                                │
     │                              │  2. Validate credentials        │
     │                              │     (Database)                 │
     │                              │                                │
     │  3. Access + Refresh Tokens  │                                │
     │<─────────────────────────────┤                                │
     │                              │  4. Store refresh token        │
     │                              ├───────────────────────────────>│
     │                              │                                │
     │  5. API Request + Access Token                                │
     ├─────────────────────────────>│                                │
     │  Authorization: Bearer <token>                                │
     │                              │  6. Validate JWT               │
     │                              │                                │
     │  7. Response                 │                                │
     │<─────────────────────────────┤                                │
     │                              │                                │
```

---

## User Registration

### Endpoint
```
POST /api/auth/register
```

### Request Body
```json
{
  "username": "johndoe",
  "email": "john.doe@example.com",
  "password": "SecurePass123@",
  "firstName": "John",
  "lastName": "Doe",
  "role": "CUSTOMER"
}
```

### Response (Success - 200 OK)
```json
{
  "data": {
    "userId": 1,
    "username": "johndoe",
    "email": "john.doe@example.com",
    "role": "CUSTOMER",
    "message": "User registered successfully"
  },
  "metadata": {
    "requestId": "uuid",
    "timestamp": "2025-11-07T02:17:45Z",
    "version": "v1"
  }
}
```

### Password Requirements
- ✅ Minimum 8 characters
- ✅ At least one uppercase letter (A-Z)
- ✅ At least one lowercase letter (a-z)
- ✅ At least one digit (0-9)
- ✅ At least one special character (@#$%^&+=!*()_-)
- ✅ No whitespace allowed

### Validation Rules
1. **Username must be unique** - Cannot register with an existing username
2. **Email must be unique** - Cannot register with an existing email
3. **Password strength** - Must meet all password requirements
4. **Role validation** - Supported roles: CUSTOMER, ADMIN, STAFF

### Example cURL
```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "username": "johndoe",
    "email": "john.doe@example.com",
    "password": "SecurePass123@",
    "firstName": "John",
    "lastName": "Doe",
    "role": "CUSTOMER"
  }'
```

---

## Login

### Endpoint
```
POST /api/auth/login
```

### Request Body
```json
{
  "username": "johndoe",
  "password": "SecurePass123@"
}
```

### Response (Success - 200 OK)
```json
{
  "data": {
    "accessToken": "eyJhbGciOiJIUzUxMiJ9...",
    "refreshToken": "550e8400-e29b-41d4-a716-446655440000",
    "tokenType": "Bearer",
    "expiresIn": 900,
    "role": "CUSTOMER"
  },
  "metadata": {
    "requestId": "uuid",
    "timestamp": "2025-11-07T02:17:45Z",
    "version": "v1"
  }
}
```

### Token Lifetimes
- **Access Token**: 15 minutes (900 seconds)
- **Refresh Token**: 7 days

### Authentication Methods
1. **Database-backed users** (primary)
   - Registered users stored in MySQL
   - Password hashed with BCrypt
   - Account lockout after failed attempts

2. **Hardcoded users** (fallback for backward compatibility)
   - `admin:admin123` - ADMIN role
   - `user:user123` - CUSTOMER role
   - `staff:staff123` - STAFF role

### Example cURL
```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "username": "johndoe",
    "password": "SecurePass123@"
  }'
```

### Using Access Token
```bash
curl http://localhost:8080/api/customers \
  -H "Authorization: Bearer eyJhbGciOiJIUzUxMiJ9..."
```

---

## Token Refresh

### Endpoint
```
POST /api/auth/refresh
```

### Request Body
```json
{
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
}
```

### Response (Success - 200 OK)
```json
{
  "data": {
    "accessToken": "eyJhbGciOiJIUzUxMiJ9...",
    "tokenType": "Bearer",
    "expiresIn": 900
  },
  "metadata": {
    "requestId": "uuid",
    "timestamp": "2025-11-07T02:17:45Z",
    "version": "v1"
  }
}
```

### When to Refresh
- Access token expires in 15 minutes
- Refresh before expiration to maintain session
- Use refresh token to get new access token without re-login

### Example cURL
```bash
curl -X POST http://localhost:8080/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{
    "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
  }'
```

---

## Password Reset

### Step 1: Initiate Password Reset

#### Endpoint
```
POST /api/auth/forgot-password
```

#### Request Body
```json
{
  "email": "john.doe@example.com"
}
```

#### Response (Success - 200 OK)
```json
{
  "data": {
    "message": "If the email exists, a password reset link has been sent",
    "resetToken": "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
  },
  "metadata": {
    "requestId": "uuid",
    "timestamp": "2025-11-07T02:17:45Z",
    "version": "v1"
  }
}
```

**Note**: 
- In production, the `resetToken` should be sent via email only
- Currently returns token in response for development/testing
- Always returns success message even if email doesn't exist (prevents email enumeration)

#### Example cURL
```bash
curl -X POST http://localhost:8080/api/auth/forgot-password \
  -H "Content-Type: application/json" \
  -d '{
    "email": "john.doe@example.com"
  }'
```

### Step 2: Reset Password

#### Endpoint
```
POST /api/auth/reset-password
```

#### Request Body
```json
{
  "resetToken": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "newPassword": "NewSecurePass456@"
}
```

#### Response (Success - 200 OK)
```json
{
  "data": {
    "message": "Password has been reset successfully"
  },
  "metadata": {
    "requestId": "uuid",
    "timestamp": "2025-11-07T02:17:45Z",
    "version": "v1"
  }
}
```

#### Reset Token Properties
- **Validity**: 1 hour from generation
- **Single-use**: Token is cleared after successful reset
- **Account unlock**: Locked accounts are unlocked upon password reset

#### Example cURL
```bash
curl -X POST http://localhost:8080/api/auth/reset-password \
  -H "Content-Type: application/json" \
  -d '{
    "resetToken": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
    "newPassword": "NewSecurePass456@"
  }'
```

---

## Password Change

### Endpoint
```
POST /api/auth/change-password
```
**Requires authentication** (JWT token in Authorization header)

### Request Body
```json
{
  "oldPassword": "SecurePass123@",
  "newPassword": "NewSecurePass456@"
}
```

### Response (Success - 200 OK)
```json
{
  "data": {
    "message": "Password changed successfully"
  },
  "metadata": {
    "requestId": "uuid",
    "timestamp": "2025-11-07T02:17:45Z",
    "version": "v1"
  }
}
```

### Validation
- Old password must be correct
- New password must meet password requirements
- New password cannot be the same as old password

### Example cURL
```bash
curl -X POST http://localhost:8080/api/auth/change-password \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzUxMiJ9..." \
  -d '{
    "oldPassword": "SecurePass123@",
    "newPassword": "NewSecurePass456@"
  }'
```

---

## Logout

### Endpoint
```
POST /api/auth/logout
```

### Request Body
```json
{
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
}
```

### Response (Success - 200 OK)
```json
{
  "data": {
    "message": "Successfully logged out"
  },
  "metadata": {
    "requestId": "uuid",
    "timestamp": "2025-11-07T02:17:45Z",
    "version": "v1"
  }
}
```

### What Happens on Logout
1. Refresh token is revoked in Redis
2. Refresh token can no longer be used to get new access tokens
3. Access token remains valid until expiration (15 minutes)

### Example cURL
```bash
curl -X POST http://localhost:8080/api/auth/logout \
  -H "Content-Type: application/json" \
  -d '{
    "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
  }'
```

---

## Security Features

### 1. Password Security
- **BCrypt hashing** with automatic salt generation
- **Password strength validation** with regex pattern
- **No password stored in plain text**

### 2. Account Lockout
- **Threshold**: 5 failed login attempts
- **Status**: Account locked automatically
- **Unlock**: 
  - Password reset (automatic unlock)
  - Manual unlock by admin (future feature)
- **Counter reset**: Successful login resets failed attempt counter

### 3. Token Security
- **Short-lived access tokens** (15 minutes)
- **Long-lived refresh tokens** (7 days, stored in Redis)
- **Token revocation** on logout
- **Automatic expiration** of expired tokens

### 4. Email Enumeration Prevention
- Password reset always returns success message
- Doesn't reveal if email exists in system
- Token sent only if email is valid

### 5. Audit Trail
- **Created at**: User registration timestamp
- **Updated at**: Last modification timestamp
- **Last login**: Timestamp of last successful login
- **Password changed at**: Timestamp of last password change

### 6. Role-Based Access Control (RBAC)
- **Roles**: ADMIN, CUSTOMER, STAFF
- **JWT contains role** for authorization
- **Endpoints protected** based on role

---

## Password Requirements

### Regular Expression
```regex
^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[@#$%^&+=!*()_-])(?=\S+$).{8,}$
```

### Requirements Breakdown

| Requirement | Regex | Description |
|------------|-------|-------------|
| Minimum length | `.{8,}` | At least 8 characters |
| Digit | `(?=.*[0-9])` | At least one number (0-9) |
| Lowercase | `(?=.*[a-z])` | At least one lowercase letter |
| Uppercase | `(?=.*[A-Z])` | At least one uppercase letter |
| Special char | `(?=.*[@#$%^&+=!*()_-])` | At least one special character |
| No whitespace | `(?=\S+$)` | No spaces allowed |

### Valid Password Examples
✅ `SecurePass123@`  
✅ `MyP@ssw0rd`  
✅ `Bank!ng2025`  
✅ `Admin#123Pass`  

### Invalid Password Examples
❌ `password` - Missing uppercase, digit, special char  
❌ `PASSWORD123` - Missing lowercase, special char  
❌ `Pass@123` - Too short (less than 8 characters)  
❌ `Pass word123@` - Contains whitespace  

---

## Error Handling

### Common Error Responses

#### 400 Bad Request - Weak Password
```json
{
  "error": {
    "code": 400,
    "status": "BAD_REQUEST",
    "message": "Password must be at least 8 characters and contain uppercase, lowercase, digit, and special character",
    "retryable": false
  },
  "metadata": {
    "requestId": "uuid",
    "timestamp": "2025-11-07T02:17:45Z",
    "version": "v1"
  }
}
```

#### 400 Bad Request - Duplicate Username
```json
{
  "error": {
    "code": 400,
    "status": "BAD_REQUEST",
    "message": "Username already exists",
    "retryable": false
  }
}
```

#### 401 Unauthorized - Invalid Credentials
```json
{
  "error": {
    "code": 401,
    "status": "UNAUTHORIZED",
    "message": "Invalid username or password",
    "retryable": false
  }
}
```

#### 401 Unauthorized - Account Locked
```json
{
  "error": {
    "code": 401,
    "status": "UNAUTHORIZED",
    "message": "Account is locked due to multiple failed login attempts",
    "retryable": false
  }
}
```

#### 401 Unauthorized - Invalid Refresh Token
```json
{
  "error": {
    "code": 401,
    "status": "UNAUTHORIZED",
    "message": "Invalid or expired refresh token",
    "retryable": false
  }
}
```

#### 400 Bad Request - Invalid Reset Token
```json
{
  "error": {
    "code": 400,
    "status": "BAD_REQUEST",
    "message": "Invalid or expired reset token",
    "retryable": false
  }
}
```

---

## Testing Guide

### Complete Test Sequence

```bash
#!/bin/bash

BASE_URL="http://localhost:8080"

# 1. Register a new user
curl -X POST "$BASE_URL/api/auth/register" \
  -H "Content-Type: application/json" \
  -d '{
    "username": "testuser",
    "email": "test@example.com",
    "password": "TestPass123@",
    "firstName": "Test",
    "lastName": "User",
    "role": "CUSTOMER"
  }'

# 2. Login
LOGIN_RESPONSE=$(curl -s -X POST "$BASE_URL/api/auth/login" \
  -H "Content-Type: application/json" \
  -d '{
    "username": "testuser",
    "password": "TestPass123@"
  }')

ACCESS_TOKEN=$(echo $LOGIN_RESPONSE | jq -r '.data.accessToken')
REFRESH_TOKEN=$(echo $LOGIN_RESPONSE | jq -r '.data.refreshToken')

# 3. Make authenticated request
curl "$BASE_URL/api/customers" \
  -H "Authorization: Bearer $ACCESS_TOKEN"

# 4. Refresh token
curl -X POST "$BASE_URL/api/auth/refresh" \
  -H "Content-Type: application/json" \
  -d "{\"refreshToken\": \"$REFRESH_TOKEN\"}"

# 5. Change password
curl -X POST "$BASE_URL/api/auth/change-password" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -d '{
    "oldPassword": "TestPass123@",
    "newPassword": "NewTestPass456@"
  }'

# 6. Logout
curl -X POST "$BASE_URL/api/auth/logout" \
  -H "Content-Type: application/json" \
  -d "{\"refreshToken\": \"$REFRESH_TOKEN\"}"
```

### Automated Test Script

A comprehensive test script is available: `/tmp/test_user_registration.sh`

Run with:
```bash
chmod +x /tmp/test_user_registration.sh
./tmp/test_user_registration.sh
```

Tests include:
- ✅ User registration with validation
- ✅ Login with database-backed users
- ✅ Weak password rejection
- ✅ Password reset flow
- ✅ Password change for authenticated users
- ✅ Duplicate registration prevention

---

## Production Considerations

### Immediate Changes Needed for Production

1. **Email Service Integration**
   - Remove `resetToken` from forgot-password response
   - Integrate email service (SendGrid, AWS SES, etc.)
   - Send reset link via email only

2. **Rate Limiting**
   - Add rate limiting for registration endpoint
   - Add rate limiting for login endpoint
   - Add rate limiting for password reset endpoint
   - Prevent brute force attacks

3. **CAPTCHA**
   - Add CAPTCHA to registration form
   - Add CAPTCHA to login after failed attempts
   - Prevent automated bot registrations

4. **Email Verification**
   - Send verification email on registration
   - Users must verify email before login
   - Resend verification email functionality

5. **Password History**
   - Store hashed password history
   - Prevent password reuse (last 5 passwords)
   - Enforce password rotation policy

6. **Session Management**
   - Track active sessions per user
   - Allow users to view/revoke sessions
   - Automatic session cleanup

7. **Two-Factor Authentication (2FA)**
   - TOTP-based 2FA
   - SMS-based 2FA
   - Backup codes

8. **Logging & Monitoring**
   - Log all authentication events
   - Monitor failed login attempts
   - Alert on suspicious activities

### HTTPS/TLS Configuration

For production deployment with HTTPS:

1. Edit `application.properties`:
   ```properties
   # Uncomment SSL configuration
   server.ssl.enabled=true
   server.ssl.key-store=classpath:keystore/banking-system.p12
   server.ssl.key-store-password=banking123
   server.ssl.key-store-type=PKCS12
   server.ssl.key-alias=banking-system
   server.port=8443
   
   # Security headers
   server.ssl.enabled-protocols=TLSv1.2,TLSv1.3
   ```

2. For production, replace self-signed certificate with CA-signed certificate
3. Use Let's Encrypt for free SSL certificates

---

## API Reference Summary

| Endpoint | Method | Auth Required | Description |
|----------|--------|---------------|-------------|
| `/api/auth/register` | POST | No | Register new user |
| `/api/auth/login` | POST | No | Login and get tokens |
| `/api/auth/refresh` | POST | No | Refresh access token |
| `/api/auth/logout` | POST | No | Revoke refresh token |
| `/api/auth/forgot-password` | POST | No | Initiate password reset |
| `/api/auth/reset-password` | POST | No | Reset password with token |
| `/api/auth/change-password` | POST | Yes (JWT) | Change password |

---

## Support

For issues or questions:
- **Email**: support@finsync.com
- **Documentation**: [REST_API_REQUIREMENTS_REPORT.md](./REST_API_REQUIREMENTS_REPORT.md)
- **GitHub**: [Repository Issues](https://github.com/your-org/banking-system/issues)

---

## License

Copyright © 2025 FinSync Banking System. All rights reserved.
