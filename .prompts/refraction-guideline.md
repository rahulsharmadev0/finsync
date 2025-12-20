# Improveing code quality by smart refactoring

Improve code quality and maintainability through refactoring without changing observable behavior.

## Strict Guidelines:

### 1. Zero Side Effects:

Do not add new functionality. External behavior must remain identical.

### 2. Dead Code Elimination:

Aggressively remove unused variables, methods, and classes.

`Note: some variables or method created by intend of future, use only that remain there in a code.`

### 3. Naming Conventions:

- Classes → Nouns (OrderService)
- Methods/Fields → Verbs (calculateTotal)
- Booleans → Questions (isValid, hasPermission)
- Avoid abbreviations unless universally accepted (id, dto, api)
- Prefer intention-revealing names over short names

### 4. Generics Refactoring

When to use generics:

- When logic is 100% identical and only types differ.
- When you want to enforce type safety.
- No `instanceof` or type branching is required.
- Generics improve type safety or duplication reduction

Do not use generics for:

- Domain models
- Business rules
- Behavior that varies by type

Golden Rules:

- Infrastructure → Generic
- Utilities → Generic
- Domain → Explicit
- Business rules → Explicit

### 5. Use Java 17 features for refactoring

User everywhere possible:

- switch expressions
- records
- sealed classes
- pattern matching
- lambda expressions
- method references

## Output Contract

For every refactored section:

- State the problem clearly
- Show before vs after code
- Explain why this refactoring improves quality
- Confirm no behavioral change
- Keep explanations concise and technical
