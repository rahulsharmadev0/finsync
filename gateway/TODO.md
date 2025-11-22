deep observe the current implementation, and stricly look that best practices are not compompromized.

repository, service and contorller do only it work and always follow SOLID principles.

in service layer have acces of repositories, a if a service nead a data from different tabels/repository, so it can use multiple repository in a service.

TODO IN ATM:

InBound Service which handle Card Network gRPC Request - withdrawal transaction request - deposit transaction request - transfer transaction request

Handle Reqeust at Card Network which initiate from Banking Site: - Card Issued - Expiry Update of Card

IN Cart Network what need to handle dynamicly: - dynaminc banking gRPC Client Configuration

---

Service and DTO Layers: Deep Analysis and Optimization Report

This report provides an in-depth analysis of the service (/service) and Data Transfer Object (/dto) layers. The current implementation is of high quality,
demonstrating a strong separation of concerns and a solid understanding of modern Java development practices. The analysis will focus on identifying
opportunities for further optimization and refinement, primarily by leveraging more advanced features of the Jakarta Bean Validation framework.

---

1. DTO Layer Analysis

The DTO layer is well-structured, with clear packaging by domain (account, card, customer, etc.). The use of Lombok (@Data, @Builder) is excellent,
significantly reducing boilerplate code.

##### Strengths:

- Strong Initial Validation: The request DTOs (...Request) make extensive and correct use of standard Jakarta Validation annotations like @NotBlank, @Pattern,
  @Size, @Email, and @Past. This "fail-fast" approach is highly effective, catching malformed data at the controller boundary before it reaches the service
  layer.
- Nested Validation: The use of @Valid on nested objects (e.g., NomineeDetails in CreateAccountRequest) ensures that the entire object graph is validated, which
  is a key best practice.
- Custom Constraints: The project already uses custom constraints (@ValidAtmId, @ValidIfscCode, @ValidTransactionAmount). This is an outstanding practice for
  encapsulating complex, domain-specific validation logic, making the DTOs more declarative and the validation logic reusable.
- Clear DTO Purpose: There is a clear distinction between request DTOs (which carry validation rules) and response DTOs (which are simple data carriers, often
  with data masking for security).

##### Optimization Opportunity: Shifting Logic with Class-Level Constraints

Currently, some validation logic that depends on the relationship between multiple fields is handled imperatively inside the service layer. While this works,
moving this logic into the DTO layer using custom class-level constraints offers several advantages:

- It makes the validation rules declarative and co-located with the DTO.
- It allows validation to occur automatically at the controller boundary with @Valid.
- It simplifies the service layer by removing boilerplate validation code.

Recommendation 1: Implement a Class-Level Constraint for `CreateAccountRequest`

- Current State: In AccountService.createAccount, there is a manual call to validateInitialDeposit, which checks if the initialDeposit amount meets the minimum
  requirement for the specified accountType.
- Proposed Optimization: Create a class-level annotation @ValidInitialDeposit to handle this logic automatically.

Example Implementation:

1.  Create the annotation:

1 @Target(ElementType.TYPE)
2 @Retention(RetentionPolicy.RUNTIME)
3 @Constraint(validatedBy = InitialDepositValidator.class)
4 public @interface ValidInitialDeposit {
5 String message() default "Initial deposit does not meet the minimum requirement for the selected account type.";
6 Class<?>[] groups() default {};
7 Class<? extends Payload>[] payload() default {};
8 }

2.  Create the validator:


    1     public class InitialDepositValidator implements ConstraintValidator<ValidInitialDeposit, CreateAccountRequest> {
    2         private static final BigDecimal SAVINGS_MIN = new BigDecimal("1000.00");
    3         // ... other minimums
    4
    5         @Override
    6         public boolean isValid(CreateAccountRequest request, ConstraintValidatorContext context) {
    7             if (request.getAccountType() == null || request.getInitialDeposit() == null) {
    8                 return true; // Let @NotNull handle this
    9             }

10 BigDecimal minBalance = switch (Account.AccountType.valueOf(request.getAccountType())) {
11 case SAVINGS -> SAVINGS_MIN;
12 // ... other cases
13 };
14 return request.getInitialDeposit().compareTo(minBalance) >= 0;
15 }
16 }

3.  Apply the annotation to the DTO:

1 @Data
2 @Builder
3 @ValidInitialDeposit // Apply the class-level constraint
4 public class CreateAccountRequest {
5 // ... existing fields
6 }
With this change, the manual call to validateInitialDeposit in AccountService can be removed, simplifying the service code.

Recommendation 2: Implement a Class-Level Constraint for `IssueCardRequest`

- Current State: In CardService.issueCard, the logic checks if creditLimit is provided when cardType is CREDIT.
- Proposed Optimization: Create a class-level annotation @ValidCreditCardRequest to enforce this rule on the DTO. The implementation would follow the same
  pattern as the example above.

---

2. Service Layer Analysis

The service layer is robust, correctly layered, and leverages Spring features effectively.

##### Strengths:

- Clear Responsibilities: Each service has a well-defined responsibility (e.g., AccountService for accounts, AtmTransactionService for ATM transactions). This
  follows the Single Responsibility Principle.
- Transactional Integrity: The use of @Transactional is correct, ensuring that business operations that involve multiple database writes are atomic.
- `@Validated` Annotation: The use of @Validated on service classes is a key enabler for method-level validation, which is an area with further optimization
  potential.
- Dependency Injection: The consistent use of @RequiredArgsConstructor for constructor injection is a modern best practice that promotes immutability and ease of
  testing.

##### Optimization Opportunity: Activating Method-Level Validation

The @Validated annotation on the service classes is currently underutilized. It can be used to validate primitive types like String IDs and query parameters
directly in method signatures, allowing for even earlier failure detection.

Recommendation 3: Add Constraints to Service Method Parameters

- Current State: Methods like AccountService.getAccount(String accountId) take a raw String. Any validation on the format of accountId would have to be done
  manually inside the method.
- Proposed Optimization: Add validation annotations directly to the method parameters. The @Validated on the class will ensure they are triggered.

Example Implementation:

    1 @Service
    2 @Validated // This annotation is already present and enables this feature
    3 @RequiredArgsConstructor
    4 public class AccountService {
    5
    6     // Example: Add validation to the accountId parameter
    7     public Account getAccount(
    8         @NotBlank @Pattern(regexp = "^ACCT-[0-9a-fA-F-]+$", message = "Invalid account ID format") String accountId
    9     ) {

10 log.info("Fetching account details: accountId={}", accountId);
11
12 return accountRepository.findById(accountId)
13 .orElseThrow(() -> new BusinessException(AccountException.ACCOUNT_NOT_FOUND));
14 }
15
16 // Example: Add validation to search parameters
17 public List<Customer> searchCustomers(
18 @Email(message = "Invalid email format") String email,
19 @Pattern(regexp = "^\\d{10}$", message = "Phone must be 10 digits") String phone,
20 String customerNumber
21 ) {
22 // ... service logic
23 }
24 }
This change ensures that a call like accountService.getAccount("invalid-id") will fail with a ConstraintViolationException before it even attempts a database
lookup, making the service more efficient and secure.

---

3. Advanced Technique for Future Optimization: Validation Groups

For more complex applications, Jakarta Validation Groups provide a powerful way to apply different sets of validation rules to the same DTO based on the
context. While not immediately necessary for the current codebase, it is a valuable technique to be aware of.

- Concept: Validation groups allow you to associate constraints with a specific group (defined as a marker interface). When validating, you can specify which
  group(s) to apply.
- Use Case Example: Imagine an UpdateUserRequest DTO.
  - A regular user might only be allowed to update their firstName and lastName.
  - An admin might be allowed to update the role and locked status as well.
- Implementation:
  1.  Define marker interfaces: interface OnUserUpdate {}, interface OnAdminUpdate {}.
  2.  Annotate DTO fields: @NotBlank(groups = OnUserUpdate.class) String firstName;, @NotNull(groups = OnAdminUpdate.class) String role;.
  3.  Trigger specific validation in the service: updateUserAsAdmin(@Valid(OnAdminUpdate.class) UpdateUserRequest request).

---

4. Conclusion

The service and DTO layers are well-implemented and follow many best practices. The use of Jakarta Validation is already strong. The primary path for
optimization is to shift more business-rule validation from imperative code in the service layer to declarative annotations in the DTO layer.

Summary of Recommendations:

1.  Utilize Class-Level Constraints: Move cross-field validation logic (e.g., minimum deposit for an account type) from services into custom class-level
    constraints on the corresponding DTOs.
2.  Activate Method-Level Validation: Add constraint annotations (@Pattern, @NotBlank, etc.) to primitive parameters in service methods to fail faster and keep
    validation logic declarative.
3.  Refactor Services: After moving validation logic to DTOs, simplify the service methods by removing the now-redundant manual validation checks.

By adopting these recommendations, the codebase will become even cleaner, more robust, and easier to maintain, with validation rules that are self-documenting
and automatically enforced by the framework.

---

# High-level story (plain language)

1. **Card issuance (ATM / Card issuer):**

   - When a card is issued, the system generates a random 4-digit PIN in memory (`char[]`).
   - The ATM/issuer uses the shared `masterKey` + AAD (e.g., `CARD_NUMBER|KEY_VERSION`) and calls `HsmModule.encryptPINBlock(masterKey, pin, aad)`.
   - The HSM returns an `ciphertext` String.
   - The bank stores the ciphertext in an **card** table along with metadata (masterKey, encrypted_pin, key_version, aad).
   - The issuance response to caller contains the pin(4-digit PIN) and card details.

2. **Normal transaction (card used at ATM):**

   - ATM collects PIN from cardholder as `char[]`, encrypts it locally using the atm `masterTransactionDemoKey` and ADD `atm_id`, producing an `ciphertext` that accompanies the transaction request.
   - The bank receives the transaction request with the encrypted_pin.
   - Bank decrypt the encrypted_pin with same ``masterTransactionDemoKey` and ADD `atm_id`.
   - final bank have user entered inputPin.
   - Bank calls `HsmModule.verifyPIN(masterKey, inputPin, encrypted_pin, aad)` — masterKey, encrypted_pin, and aad present in **card** table.
   - If valid → continue transaction processing; if invalid → reject with transaction failure and audit.

3. **Edge cases / variants:**

   - **On-Us (same-bank)**: After PIN verification, check available balance, atomically debit account, update ATM cash, record APPROVED.
   - **Off-Us (card from other bank)**: Verify only card-present requirements locally, create PENDING audit entry, forward encrypted PIN / auth to card network, wait for response, dispense or not based on response (already implemented).
---

Reason why use `masterTransactionDemoKey` and ADD `atm_id` for pin encrypt ?

For this demo banking system, PIN protection is implemented using a simplified key-derivation scheme.
All bank microservices share a constant masterTransactionDemoKey from which a unique per-ATM encryption key is derived using atm_id as Additional Authenticated Data (AAD).

This design intentionally avoids the full PCI PIN key-management lifecycle (terminal key injection, ZPK/TMK distribution, DUKPT, TR-31 key blocks, etc.) to reduce implementation time.
However, it still ensures that raw PIN values are never transmitted in plaintext.

This setup is exclusively for educational and demonstration purposes and must not be used in real banking environments.