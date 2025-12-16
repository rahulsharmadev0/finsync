## Card Network Service

A Card Network Service enables seamless and secure communication between different banks during financial transactions. It acts as an intelligent intermediary that validates card or account details, routes each request to the appropriate issuing bank, and ensures the transaction is processed efficiently and reliably.

Banks rely on the Card Network Service in scenarios, When the card issuer bank is different from the bank processing the request.

## Case 1: When the card acquiring bank is different from the card issuer bank.

eg. A user inserts an SBI debit card into an HDFC ATM to perform withdrawal, deposit, balance enquiry, fund transfer, or mini-statement operations. Since the issuer (SBI) and the acquiring bank (HDFC) are different, the Card Network Service connects both banks for authorization.

### Login Process(How session is created):

1. Acquiring bank receive the Login request(Creating the session) from the its on ATM.
2. After ensuring the card is not belong to the acquiring bank.
3. Acquiring bank send the login request to the card network.
4. Card network receive the login request and send the login request to the issuer bank.
5. Issuer bank receive the login request and send the login response to the card network.
6. Card network receive the login response and send the login response to the acquiring bank.
7. Acquiring bank receive the login response and send the login response to the ATM.
