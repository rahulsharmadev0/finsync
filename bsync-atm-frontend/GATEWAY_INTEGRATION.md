# ATM Frontend - Gateway Integration

## Overview

This document describes the integration between the ATM Frontend (ZK Framework) and the Banking Gateway backend service using REST API.

## Architecture

```
ATM Frontend (ZK) → HTTP Client → Gateway REST API → Card Network/Database
```

### Components

1. **GatewayHttpClient** - HTTP client for making REST API calls to the gateway
2. **AtmSessionManager** - Session state manager for storing authentication context
3. **AtmConfig** - Configuration manager for API endpoints and ATM settings

## Authentication Flow

### Step 1: Card Verification (virtual-card-login.zul)

**Endpoint**: `POST /atm/auth/init`

**Request**:
```json
{
  "atmId": "ATM-001",
  "cardNumber": "1234567890123456",
  "expiry": "122025",
  "cvv": "123"
}
```

**Response (Success - 200)**:
```json
{
  "cardHolderName": "John Doe",
  "accountType": "SAVINGS",
  "accountNumber": "9876543210",
  "cardNumber": "****3456",
  "expiryDate": "12/2025",
  "cardStatus": "ACTIVE",
  "cardType": "DEBIT",
  "status": "SUCCESS"
}
```

**Response (Error - 400)**:
```json
{
  "error": "AUTH_FAILED",
  "message": "Invalid card details"
}
```

**Frontend Flow**:
1. User enters card number, expiry, CVV
2. Click "Verify" button
3. `VirtualCardLoginComposer.onVerify()` validates input locally
4. Calls `GatewayHttpClient.initAuth()` to verify card with gateway
5. On success:
   - Stores card info in `AtmSessionManager`
   - Shows success message with cardholder name
   - Redirects to PIN entry page (virtual-card-login-otp.zul)
6. On failure:
   - Shows error message
   - User can retry with correct details

### Step 2: PIN Verification (virtual-card-login-otp.zul)

**Endpoint**: `POST /atm/auth/pin`

**Request**:
```json
{
  "atmId": "ATM-001",
  "cardNumber": "1234567890123456",
  "expiry": null,
  "pin": "1234"
}
```

**Response (Success - 200)**:
```json
{
  "sessionToken": "sess-abc-123-xyz",
  "accountId": "ACC-001",
  "cardHolderName": "John Doe",
  "status": "SUCCESS",
  "expiresAt": 1699999999000
}
```

**Response (Error - 401)**:
```json
{
  "error": "PIN_VERIFICATION_FAILED",
  "message": "Incorrect PIN"
}
```

**Frontend Flow**:
1. User enters 4-digit PIN
2. Click "Verify" button
3. `VirtualCardLoginOtpComposer.onVerifyPin()` validates PIN format
4. Calls `GatewayHttpClient.verifyPin()` to verify PIN with gateway
5. On success:
   - Stores session token in `AtmSessionManager`
   - Shows success message
   - Redirects to welcome page (welcome.zul)
6. On failure:
   - Shows error message
   - User can retry

### Step 3: Welcome Page (welcome.zul)

**Frontend Flow**:
1. `WelcomeComposer.doAfterCompose()` checks authentication status
2. If not authenticated, redirects to login
3. If authenticated:
   - Displays cardholder name
   - Shows account number and type
   - User can proceed with transactions

## Configuration

### atm.properties

```properties
# Gateway API Configuration
api.base.url=http://localhost:8080
api.timeout.seconds=30
api.cert.serial=ATM-CERT-001

# ATM Identity
atm.id=ATM-001

# Session Configuration
session.timeout.minutes=5
session.warning.seconds=30
```

## Security Considerations

1. **HTTPS**: In production, always use HTTPS for API communication
2. **Certificate Validation**: The `X-ATM-Cert-Serial` header should contain actual ATM certificate serial
3. **Session Management**: Session tokens should be cleared on logout/timeout
4. **PIN Handling**: PIN is sent over secure connection and never stored locally
5. **CVV Handling**: CVV is only used for initial verification and not stored

## Error Handling

### NetworkException
- Thrown when network connectivity issues occur
- User should be prompted to check connection and retry

### AuthenticationException
- Thrown when card details or PIN are invalid
- User should be shown specific error message and allowed to retry

### Generic Exception
- Catch-all for unexpected errors
- Log error for debugging and show generic message to user

## Testing

### Local Testing Setup

1. Start Gateway service:
```bash
cd gateway
mvn spring-boot:run
```

2. Start ATM Frontend:
```bash
cd bsync-atm-frontend
mvn jetty:run
```

3. Access ATM at: `http://localhost:8080`

### Test Card Details

Use valid card details from the gateway database for testing.

## Future Enhancements

1. **Session Timeout**: Implement automatic session timeout with warning
2. **Session Refresh**: Extend session on user activity
3. **Biometric Auth**: Add fingerprint/face recognition support
4. **Transaction History**: Display recent transactions on welcome page
5. **Multi-language**: Add support for multiple languages
6. **Accessibility**: Improve screen reader support and keyboard navigation

## Troubleshooting

### Issue: "Network error: Connection refused"
**Solution**: Ensure gateway service is running on correct port

### Issue: "Invalid card details"
**Solution**: Verify card exists in database and is ACTIVE status

### Issue: "Session expired"
**Solution**: Re-authenticate by going back to card entry page

### Issue: "PIN verification failed"
**Solution**: Ensure correct PIN is entered and card is not locked

## API Endpoints Reference

| Endpoint | Method | Purpose |
|----------|--------|---------|
| `/atm/auth/init` | POST | Verify card details |
| `/atm/auth/pin` | POST | Verify PIN and create session |
| `/atm/auth/session/end` | POST | End ATM session |
| `/atm/withdraw` | POST | Cash withdrawal |
| `/atm/deposit` | POST | Cash deposit |
| `/atm/transfer` | POST | Fund transfer |
| `/atm/balance` | GET | Balance inquiry |
| `/atm/pin-change` | POST | Change PIN |

## Contact & Support

For issues or questions, please contact the development team.
