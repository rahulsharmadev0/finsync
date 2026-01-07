# Aggressive Smart Refactoring (Java 17)

### Objective

Refactor code aggressively and intelligently to maximize clarity, reuse, and maintainability without changing observable behavior.
This is not cosmetic refactoring. Boilerplate, duplication, and weak abstractions must be eliminated decisively.

---

## 1. Behavioral Contract (Non-Negotiable)

### Zero Behavioral Drift

- Do not change:

  - Publicly exposed method signatures
  - Return values
  - Exceptions thrown
  - Execution order where it affects behavior
  - Side effects (database, network, logs, shared state)

- If behavior _might_ change, do not refactor that part

Allowed:

- Internal restructuring
- Extraction, inlining, consolidation
- Reordering of private logic when safe

## 2. Boilerplate & Duplication Elimination (Aggressive)

### Mandatory Actions

- Identify repeated intent, even if:

  - Variable or method names differ
  - Types differ
  - Code is copy-pasted with minor variations

- Collapse duplication using:

  - Utility methods
  - Helper classes
  - Higher-order functions
  - Generics (when allowed)

### Forbidden Behavior

- Renaming variables and stopping
- Formatting-only refactors
- Leaving duplication “for readability”

Rule:
If the same intent appears two or more times, abstract it.

## 3. Dead Code Policy (Strict but Intelligent)

### Remove Immediately

- Unused:

  - Variables
  - Methods
  - Classes
  - Fields

- Redundant branches
- Unreachable code paths

### Preserve Only If

- There is clear evidence of intentional future use, such as:

  - Explicit TODO with concrete scope
  - Architectural or design reference
  - Framework-mandated lifecycle hooks

“May be useful later” is not a valid reason to keep code.

## 4. Naming Rules (Intention Over Brevity)

### Enforced Conventions

- Classes: Nouns
  `TransactionValidator`, `OrderCalculator`
- Methods / Fields: Verbs
  `validatePin()`, `resolveAccount()`
- Booleans: Questions
  `isBound`, `hasBalance`, `canWithdraw`

### Avoid

- Generic names: `process`, `handle`, `execute`, `doTask`, `data`
- Meaningless abbreviations

Rename only when it increases semantic clarity, not for stylistic reasons.

## 5. Generics Usage (Strict Discipline)

### Use Generics When

- Logic is 100% identical
- Only types vary
- No business rules are involved
- No `instanceof` or type-based branching exists

Examples:

- Repositories
- Mappers
- Validators
- Converters
- Caches
- Utilities

### Do NOT Use Generics For

- Domain entities
- Business rules
- Workflow orchestration
- Policy enforcement

### Golden Rule

| Layer          | Generic |
| -------------- | ------- |
| Infrastructure | Yes     |
| Utilities      | Yes     |
| Domain         | No      |
| Business Logic | No      |

## 6. Java 17 Feature Mandate

Use modern Java where it reduces code and improves clarity:

- Switch expressions
- Records for immutable data carriers
- Sealed classes for controlled hierarchies
- Pattern matching (`instanceof`, `switch`)
- Lambdas and method references

Do not introduce Java 17 features if they:

- Obscure intent
- Increase cognitive load
- Reduce debuggability

## 7. Refactoring Style Rules

- Prefer fewer, expressive methods
- Use early returns instead of deep nesting
- Replace loops with streams only when clearer
- Inline trivial abstractions that add no value
- Extract methods only if reused or conceptually meaningful

## 8. Output Format (Refactor code + Refactor Code implementation)

For every refactored section, the output must contain:

### 8.1. Problem

- What is wrong (duplication, boilerplate, dead code, leaky abstraction)

#### Before

```java
// original code
```

#### After

```java
// refactored code
```

### 8.2. Why This Improves Quality

- Concrete benefits (reduced duplication, fewer lines, clearer intent)
- Confirmation Observable behavior remains unchanged.


## How to process Large related files

- Make logical map relation of files easy get from import statments
- Then focus on the dublicate logic, generic methods/logic, make seprate utility.
- 