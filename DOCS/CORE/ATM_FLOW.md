
# High-Level Overview of ATM System Flow

## 💳 How an ATM System Works

### 1. **Card Insertion and Validation**

When a user inserts their card into an ATM:

- The **ATM sends a validation request** to the cardholder’s **bank (issuer bank)**.
- The issuer bank forwards this request to the **card network** (such as Visa, Mastercard, or RuPay) to verify the card details — including **card number, expiry date, and CVV**.
- The **card network** checks the validity of the card and returns a response back to the **issuer bank**, which then passes it to the **ATM machine**.
- If the response is **positive (valid card)**, the ATM grants access to services like **Cash Withdrawal, Deposit, Fund Transfer**, and others.

---

### 2. **Cash Withdrawal Process**

When a user selects _Withdraw Money_ and enters an amount:

1. The **ATM** sends a withdrawal request to the **issuer bank**.
2. The **issuer bank** forwards this request to the **card network**.
3. The **card network** identifies which bank issued the card and routes the transaction to that **issuer bank**.
4. The **issuer bank** verifies:

   - Whether the card and encryptedPin are valid,
   - Whether sufficient funds are available.

5. Based on the verification:

   - If **approved**, the amount is **deducted** from the customer’s account.
   - If **declined**, the reason may be **insufficient balance**, **technical error**, or **card restrictions**.

6. The **approval or denial response** travels back through the same path:
   `Issuer Bank → Card Network → ATM → Customer`
7. If approved, the **ATM dispenses the cash** to the user.

---

### 3. **Cash Deposit Process**

When a user selects _Deposit Money_ and inserts cash into the ATM:

1. The **ATM** counts and validates the inserted cash amount.
2. The **ATM** sends a deposit request to the **issuer bank** with the deposit amount details.
3. The **issuer bank** forwards this request to the **card network**.
4. The **card network** identifies which bank issued the card and routes the transaction to that **issuer bank**.
5. The **issuer bank** verifies:

   - Whether the card and PIN are valid,
   - Whether the account is active and can accept deposits.

6. Based on the verification:

   - If **approved**, the amount is **credited** to the customer's account.
   - If **declined**, the reason may be **account restrictions**, **technical error**, or **invalid card status**.

7. The **approval or denial response** travels back through the same path:
   `Issuer Bank → Card Network → ATM → Customer`
8. If approved, the **ATM accepts the cash** and updates the account balance. The customer receives a receipt confirming the deposit.
9. If declined, the **ATM returns the cash** to the customer.

---

### 4. **Fund Transfer Process**

When a user selects _Transfer Funds_ and enters the recipient's account details and amount:

1. The **ATM** sends a fund transfer request to the **issuer bank** (sender's bank).
2. The **issuer bank** forwards this request to the **card network**.
3. The **card network** identifies the sender's bank and routes the transaction for verification.
4. The **issuer bank** verifies:

   - Whether the card and PIN are valid,
   - Whether sufficient funds are available in the sender's account,
   - Whether the recipient's account details are valid.

5. The **card network** then routes the request to the **recipient's bank** (beneficiary bank) to verify:

   - Whether the recipient's account exists and is active,
   - Whether the account can receive funds.

6. Based on the verification from both banks:

   - If **approved**, the amount is **debited** from the sender's account and **credited** to the recipient's account.
   - If **declined**, the reason may be **insufficient balance**, **invalid recipient account**, **technical error**, or **transfer restrictions**.

7. The **approval or denial response** travels back through the same path:
   `Recipient Bank → Card Network → Issuer Bank → ATM → Customer`
8. If approved, both accounts are updated accordingly, and the customer receives a receipt confirming the transfer with transaction details.

---
