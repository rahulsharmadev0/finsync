Rahul, AWESOME — your database schema is _perfect_ for a multi-stage “Account Creation Portal”!
Let’s break down **exactly** what fields the user must fill at each step, based on your schema.
I’ll also tell you which fields should be auto-generated or system-handled (not entered by user).

---

# ✅ **Goal:** Build a 3-Stage Account Creation Flow

The stages will be:

### **Stage 1 → User Information (Authentication Data)**

**→ Feeds into:** `users` table

### **Stage 2 → Customer KYC + Profile Information**

**→ Feeds into:** `customer` table

### **Stage 3 → Account Setup (Bank Account Details)**

**→ Feeds into:** `account` table

---

# 🚀 **STAGE 1 – USER INFORMATION (Authentication Portal)**

This stage creates a system login user.

✔ **User inputs:**

| Field      | Required? | Notes                      |
| ---------- | --------- | -------------------------- |
| username   | YES       | must be unique             |
| email      | YES       | must be unique             |
| password   | YES       | store `password_hash` only |
| first_name | OPTIONAL  |                            |
| last_name  | OPTIONAL  |                            |

✔ **System-generated fields (no UI input):**

- id (UUID)
- role (`CUSTOMER` default)
- enabled, locked
- failed_login_attempts
- timestamps
- reset tokens

✔ **Why Stage 1 exists?**
Because the user must be able to sign in before entering KYC or account details.

---

# 🔥 **STAGE 2 – CUSTOMER INFORMATION + KYC DOCUMENTATION**

This stage creates a **customer profile**.

✔ **User inputs:**

| Category      | Field                                                   |
| ------------- | ------------------------------------------------------- |
| Basic Details | first_name, last_name, date_of_birth, gender            |
| Contact       | email, phone                                            |
| Address       | address, city, state, postal_code, country              |
| KYC Inputs    | kyc_document_type, kyc_document_number, upload document |

✔ **System-generated fields:**

- customer_id (UUID or generated)
- customer_number (e.g., 12-digit customer no)
- kyc_status = `PENDING` initially
- customer_status = `ACTIVE`
- kyc_approved_date = NULL (set by admin later)

✔ **Important UI logic:**

- Email must match Stage 1 email OR be optional depending on design.
- KYC document upload triggers backend validation.

---

# 🌟 **STAGE 3 – ACCOUNT CREATION (Bank Account Setup)**

This stage creates a **bank account** for the customer.

✔ **User inputs:**

| Field           | Required? | Notes                  |
| --------------- | --------- | ---------------------- |
| account_type    | YES       | SAVINGS / CURRENT / FD |
| ifsc_code       | YES       | choose branch          |
| initial_deposit | OPTIONAL  | will update balance    |

✔ **System-generated:**

- account_id
- account_number (16-digit or bank format)
- balance = 0 (or initial deposit)
- currency = INR
- account_status = ACTIVE
- opened_at = NOW
- closed_at = NULL

✔ **Foreign key**
`customer_id` from Stage 2 auto-linked.

---

# 🎯 **FINAL STRUCTURE: WHAT USER ACTUALLY ENTERS IN PORTAL**

## **Stage 1 – Authentication (users table)**

- Username
- Email
- Password
- First name (optional)
- Last name (optional)

---

## **Stage 1 – Customer KYC Profile (customer table)**

**Personal Details**

- First name
- Last name
- Date of birth
- Gender

**Contact Information**

- Phone
- Email (prefilled from Stage 1 if same)

**Address Details**

- Address
- City
- State
- Postal code
- Country (default India)

## Stage 2 Kyc

- KYC Document Type (Aadhar / PAN / Passport)
- KYC Document Number
- Upload Document (UI)

---

## **Stage 3 – Account Details (account table)**

- Account type (Savings / Current / FD)
- IFSC code (select branch)
- Initial deposit (optional)

---

# 🧠 **SYSTEM-FLOW LOGIC (VERY IMPORTANT)**

### ✔ After Stage 1

Create entry in `users`.

### ✔ After Stage 2

1. Ensure `users.email = customer.email` consistency
2. Create entry in `customer`
3. Link to user via either:

   - Matching email, OR
   - Storing user_id inside customer (you may add this column if needed)

### ✔ After Stage 3

Create an account linked to the customer.

---

# 💡 **Want me to generate the UI fields list or wireframes for each stage?**

I can also generate:

✅ ZK form definitions
✅ Spring Boot DTO + Controllers
✅ Stepper UI design
✅ Validation rules per field
✅ Auto-generation logic for customer_number & account_number
✅ Service-layer flow diagrams

Just tell me **“Generate UI fields”** or **“Generate backend flow”**, and I’ll build it!
