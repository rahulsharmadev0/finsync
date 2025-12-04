## Card Network Service

A Card Network Service enables seamless and secure communication between different banks during financial transactions. It acts as an intelligent intermediary that validates card or account details, routes each request to the appropriate issuing bank, and ensures the transaction is processed efficiently and reliably.

Banks rely on the Card Network Service in scenarios such as:

1. When the card issuer bank is different from the bank processing the request.
2. When a customer initiates a fund transfer from one bank to another (interbank transfer).

### Examples

1. A user inserts an SBI debit card into an HDFC ATM to perform withdrawal, deposit, balance enquiry, fund transfer, or mini-statement operations. Since the issuer (SBI) and the acquiring bank (HDFC) are different, the Card Network Service connects both banks for authorization.

2. A user initiates a fund transfer from SBI to ICICI. This cross-bank transaction requires the Card Network Service to securely route and validate the transfer request between the two banks.

--

### What Should a Card Network Request & Response Contain?

For any transaction routed through a Card Network Service, both request and response must carry all essential information required to process the transaction securely and display the correct output to the cardholder.

#### 1. Request Requirements

The request must include all data that the issuing bank needs to validate the transaction and authorize it. At minimum, it should contain:

Example:
When a user inserts an SBI card into an HDFC ATM, the ATM must send the card details and the requested operation to the Card Network Service.

#### 2. Response Requirements

The response must include everything the cardholder expects to see on the ATM screen or transaction slip. It should contain:

Example:
If the user performs a balance enquiry, the Card Network Service must return SBI’s response containing the current balance so HDFC’s ATM can display it correctly.

[Tip]: Card network service work for debit card only. so most of the request and response are same as `atm_service.proto`.

---

1. Analysis the current `atm_service.proto` file.
2. Complete ATM service implementation.
3. Analysis the `card_network` project [Remember card_network is incomplete project.]
4. Analysis the current `card_network.proto` file.
5. Create a step-by-step plan to correct and complete the entire card_network project And Fix and complete the `card_network.proto` file
