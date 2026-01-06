Your task is to design and help implement/integrate features given below in current project.

========================
ATM FEATURES OVERVIEW
========================

The ATM Server manages multiple ATM machines concurrently.

Key rules:

- Each ATM machine operates in its own **independent session**.
- The server maintains **session,state and lifecycle per ATM machine**.
- Exactly:
  > 1 ZK Session = 1 ATM Machine
- Each session allows **only one Desktop (UI screen)**.
- No Desktop sharing or multi-tab behavior is allowed.

========================
ATM LIFECYCLE & WORKFLOW
========================

Possible States: ONLINE/OFFLINE/MAINTENANCE/OUT_OF_SERVICE
Initial State: OFFLINE

Engineer Login Flow:

1. Engineer logs in using bank-provided credentials (username & password)
   NOTES: Currently Objective is to setup hardcoded credentials in `AtmUserDetailsService.java` and role description in `applicationContext-security.xml`.
2. After login:
   - If the ATM machine is NOT connected to any Bank ATM record:
     - Fetch available ATM records from Bank system.
     - Display selectable ATM list.
     - Engineer selects one ATM to bind this machine.
   - If already connected:
     - Redirect to Engineer Dashboard.

Once ATM is successfully connected:

- ATM becomes operational.
- Public ATM screens become available (card login, menu, withdrawal, etc.).

========================
SECURITY & ACCESS CONTROL
========================

Path: /secure/\*\*
Access: ROLE_ENGINEER
Purpose:

- Engineer-only pages (dashboard, logs, configuration, maintenance)

Path: /secure/login.zul
Access: IS_AUTHENTICATED_ANONYMOUSLY
Purpose:

- Engineer login page

Path: /{xyz}.zul
Access: IS_AUTHENTICATED_ANONYMOUSLY
Purpose:

- Public ATM pages:
  - Card login
  - Main menu
  - Withdraw
  - Deposit
  - Balance inquiry
  - Mini statement
  - PIN change ......more

========================
ENGINEER DASHBOARD REQUIREMENTS
========================

The Engineer Dashboard must display:

1. ATM Metadata

   - ATM ID
   - Location
   - ATM Type: ENUM('ONSITE', 'OFFSITE')
   - ATM Status: ENUM('ONLINE', 'OFFLINE', 'MAINTENANCE', 'OUT_OF_SERVICE')
   - Acquirer bank name
   - IFSC code

2. Cash & Capability Details

   - current_cash_balance
   - total_cash_capacity
   - cash_withdrawal_enabled
   - cash_deposit_enabled
   - balance_inquiry_enabled
   - mini_statement_enabled
   - pin_change_enabled

3. Maintenance Information

   - last_maintenance_at
   - next_maintenance_at
   - last_cash_refilled_at

4. Activity Logs
   - Engineer login events
   - Card login events
   - Transactions (withdraw, deposit, balance inquiry, mini statement)
   - Errors and exceptions
