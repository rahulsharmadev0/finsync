# ATM Card Login System - Setup Guide

## 🚀 Quick Start

### Prerequisites
- Java 8 or higher
- Maven 3.6+
- Backend API running on `http://localhost:8080`
- ZK Framework (included in project)

### Installation Steps

#### 1. Add Required Dependency
Add Google Gson to your `pom.xml`:

```xml
<dependency>
    <groupId>com.google.code.gson</groupId>
    <artifactId>gson</artifactId>
    <version>2.10.1</version>
</dependency>
```

#### 2. Configure Backend URL
Edit `src/main/resources/atm.properties`:

```properties
api.base.url=http://localhost:8080
atm.id=ATM-001
api.cert.serial=CERT-12345
```

#### 3. Build the Project
```bash
mvn clean install
```

#### 4. Deploy to Server
Deploy the WAR file to your Tomcat server or run using Maven:
```bash
mvn tomcat7:run
```

#### 5. Access the Application
Open browser and navigate to:
```
http://localhost:8080/bsync-atm-frontend/virtual-card-login.zul
```

---

## 📋 Usage Flow

### Step 1: Card Validation
1. Open `virtual-card-login.zul`
2. Click on Card Number field
3. Use the numpad to enter 16-digit card number
4. Switch to Expiry field and enter MM/YYYY
5. Switch to CVV field and enter 3-digit CVV
6. Click "Verify" button

**Backend Call**: `POST /atm/auth/init`

### Step 2: PIN Entry
1. After successful card validation, you'll be redirected to `index.zul`
2. Card holder name will be displayed
3. Enter your 4-6 digit PIN using the numpad
4. Click "Enter" button

**Backend Call**: `POST /atm/auth/pin`

### Step 3: Session Management
1. On successful PIN verification, session is created
2. Session token is stored in SessionManager
3. You can now perform transactions
4. Click "Exit" to end session

**Backend Call**: `POST /atm/auth/session/end`

---

## 🧪 Testing

### Test Card Numbers (for development)
Use these Luhn-valid card numbers:

- `4532015112830366` - Valid Visa
- `5425233430109903` - Valid Mastercard
- `378282246310005` - Valid American Express

### Test Scenarios

#### 1. Successful Card Validation
```
Card Number: 4532 0151 1283 0366
Expiry: 12/2026
CVV: 123
Expected: Success → Redirect to PIN entry
```

#### 2. Invalid Card Number
```
Card Number: 1234 5678 9012 3456
Expected: Validation Error - "Invalid card number (failed Luhn check)"
```

#### 3. Expired Card
```
Card Number: 4532 0151 1283 0366
Expiry: 01/2020
Expected: Validation Error - "Card has expired"
```

#### 4. Network Error
```
Backend not running
Expected: Network Error - "Network error occurred"
```

---

## 🏗️ Architecture Overview

### Layers
1. **UI Layer** - ZK Composers (VirtualCardLoginComposer, AtmPageComposer)
2. **Service Layer** - Business logic (AtmAuthService, SessionManager)
3. **Repository Layer** - API communication (AtmAuthRepository)
4. **Utility Layer** - Helpers (HttpClient, ValidationUtil, JsonUtil)

### Design Patterns
- **Singleton**: Config, Service, SessionManager
- **Repository**: AtmAuthRepository
- **Facade**: AtmAuthService
- **DTO**: Request/Response objects

See [ARCHITECTURE.md](ARCHITECTURE.md) for detailed documentation.

---

## 🔧 Configuration

### Application Properties
Located at: `src/main/resources/atm.properties`

```properties
# Backend API URL
api.base.url=http://localhost:8080

# API timeout in seconds
api.timeout.seconds=30

# ATM certificate serial (for mTLS)
api.cert.serial=CERT-12345

# ATM machine ID
atm.id=ATM-001

# ATM location
atm.location=Main Branch
```

---

## 🐛 Troubleshooting

### Issue: "Please validate your card first"
**Cause**: Trying to access PIN page without card validation
**Solution**: Start from virtual-card-login.zul

### Issue: "Network error occurred"
**Cause**: Backend API not reachable
**Solution**: 
1. Check backend is running on configured URL
2. Verify `api.base.url` in atm.properties
3. Check network connectivity

### Issue: "Card validation failed"
**Cause**: Backend rejected the card
**Solution**: Check backend logs for details

### Issue: Numpad not updating textboxes
**Cause**: NumpadComposer not properly initialized
**Solution**: 
1. Verify `targetId` attribute is set on numpad component
2. Check console for JavaScript errors
3. Ensure textbox IDs match targetId values

---

## 📝 API Contract

### 1. Card Validation Endpoint
```
POST /atm/auth/init
Headers:
  Content-Type: application/json
  X-ATM-Cert-Serial: CERT-12345

Request:
{
  "atmId": "ATM-001",
  "cardNumber": "4532015112830366",
  "expiry": "122026",
  "cvv": "123"
}

Response (Success):
{
  "cardHolderName": "John Doe",
  "accountType": "SAVINGS",
  "accountNumber": "****1234",
  "cardNumber": "4532********0366",
  "expiryDate": "12/2026",
  "cardStatus": "ACTIVE",
  "cardType": "VISA",
  "status": "SUCCESS"
}

Response (Error):
{
  "error": "AUTH_FAILED",
  "message": "Invalid card details"
}
```

### 2. PIN Verification Endpoint
```
POST /atm/auth/pin
Headers:
  Content-Type: application/json
  X-ATM-Cert-Serial: CERT-12345

Request:
{
  "atmId": "ATM-001",
  "cardNumber": "4532015112830366",
  "pin": "1234"
}

Response (Success):
{
  "sessionToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "accountId": "ACC-123456",
  "cardHolderName": "John Doe",
  "status": "SUCCESS",
  "expiresAt": 1730566800000
}

Response (Error):
{
  "error": "PIN_VERIFICATION_FAILED",
  "message": "Invalid PIN"
}
```

### 3. Session End Endpoint
```
POST /atm/auth/session/end
Headers:
  Content-Type: application/json

Request:
{
  "sessionToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "atmId": "ATM-001"
}

Response:
{
  "status": "SESSION_CLOSED",
  "message": "Session ended successfully"
}
```

---

## 🔒 Security Features

✅ PIN masking in UI  
✅ Automatic PIN clearing on failed attempts  
✅ Session token management  
✅ Card number masking in responses  
✅ Secure session termination  
✅ Input validation (Luhn algorithm)  
✅ HTTPS ready (configure in production)  
✅ mTLS certificate header support  

---

## 📚 File Structure
```
bsync-atm-frontend/
├── src/main/java/
│   ├── com/bsync/atm/
│   │   ├── config/AtmConfig.java
│   │   ├── dto/
│   │   ├── exception/
│   │   ├── repository/
│   │   ├── service/
│   │   └── util/
│   └── ui/
│       ├── components/NumpadComposer.java
│       └── pages/
│           ├── VirtualCardLoginComposer.java
│           └── AtmPageComposer.java
├── src/main/resources/
│   └── atm.properties
├── src/main/webapp/
│   ├── virtual-card-login.zul
│   ├── index.zul
│   ├── components/numpad.zul
│   └── theme/style.css
├── ARCHITECTURE.md
└── README.md
```

---

## 🎯 Features

- ✅ Card validation with Luhn algorithm
- ✅ Expiry date validation
- ✅ CVV validation
- ✅ PIN verification
- ✅ Session management
- ✅ Error handling with user-friendly messages
- ✅ Automatic input formatting
- ✅ Numpad component for secure input
- ✅ Chrome/Safari/Firefox compatible
- ✅ SOLID principles architecture
- ✅ Comprehensive logging
- ✅ Configurable endpoints

---

## 📞 Support

For issues or questions:
1. Check [ARCHITECTURE.md](ARCHITECTURE.md) for detailed documentation
2. Review console logs for error messages
3. Verify backend API is running and accessible
4. Check configuration in atm.properties

---

## 🚀 Production Deployment

### Checklist
- [ ] Update `api.base.url` to production URL
- [ ] Configure HTTPS/SSL certificates
- [ ] Set up proper mTLS certificates
- [ ] Configure firewall rules
- [ ] Enable request/response logging
- [ ] Set up monitoring and alerts
- [ ] Test all error scenarios
- [ ] Perform security audit
- [ ] Load testing
- [ ] Backup and disaster recovery plan

---

## 📄 License

Copyright © 2025 BSync ATM System
