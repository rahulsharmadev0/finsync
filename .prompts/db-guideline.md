# Database Schema Design Guideline

Your goal is to design a future-proof, backward-compatible database schema that can evolve safely over years without breaking dependent backend services.

## 📌 Core Objectives (Non-Negotiable)

Design the database schema such that it:

- Supports backward compatibility
- Allows safe schema evolution
- Minimizes backend coupling
- Avoids breaking changes
- Scales for production-grade commercial applications
- Works well with CI/CD and zero-downtime deployments

## Mandatory Design Principles

### 1. Schema Ownership & Isolation & Backward Compatibility (Top Priority)

- Assume multiple backend versions will run simultaneously.
- Never introduce a change that forces immediate backend updates.
- Prefer additive changes over destructive ones.
- Treat tables as private internal structures
- Expose stable interfaces via:

  - Views (for reads)
  - Controlled write paths (procedures )

Rules

- Backend must depend on views, not raw tables
- Views are API contracts
- Tables can change internally without breaking consumers

---

### 2. Choose the Right Data Types (Future-Proofing)

When selecting data types

- Prefer explicit and strict types
- Avoid overly generic types unless justified

#### Guidelines:

- `UUID` Version 7 (V7) includes a timestamp component, making it lexicographically sortable and efficient for indexing.
  If humans or clients can see the ID → UUID
  If only the database sees the ID → Auto-Increment
  `Auto-increment is perfect Eg. audit_logs,batch_jobs,email_outbox,retry_queue ...etc`.

- Use `timestamptz` instead of `timestamp`
- Use enums cautiously (when having a fixed type of values)
- Avoid premature JSON blobs unless schema is truly dynamic
- Avoid storing binary data (BLOBs) in the database.
  Exceptions:
  - Small binary data (typically < 100 KB), and
  - High security, transactional consistency, or regulatory requirements mandate that the binary data must remain within the database transaction.
  - eg. Digital signatures, Signed transaction receipt (small PDF) ...etc.

### 3. Soft Deletes (With Caution)

Soft deletes are allowed, but only with discipline.

Rules

- Use `deleted_at` instead of boolean flags
- Never overload `status` for deletion
- Index `deleted_at` when frequently queried
- Ensure all queries explicitly handle non-deleted records

Warnings

- Soft deletes increase query complexity
- They must not silently break unique constraints
- Archival strategies should be documented

> Clearly state why soft delete is required and how cleanup/archival works.

---

### 4. Nullability & Defaults (Design for Old Code)

- New columns must be:

  - Nullable or
  - Have safe defaults

Rules

- ❌ Never add NOT NULL columns without defaults
- ❌ Never assume backend will immediately populate new fields
- ✅ Backward compatibility > data purity

---

### 5. Indexing Strategy (Evolvable, Not Over-Optimized)

- Index based on real access patterns
- Avoid speculative indexing
- Revisit indexes after schema expansion

Rules

- Every index must have a documented query use-case
- Avoid indexes that depend on short-lived columns

---

### 8️⃣ Constraints & Integrity (DB as Guardian, Not Brain)

Use constraints for:

- Data integrity
- Referential safety
- Uniqueness

Avoid constraints for:

- Business policies
- Conditional workflows
- Feature rules

> Constraints should protect data, not encode business logic.

---

### 9️⃣ Migration Strategy (Schema Is Code)

For every schema change, provide:

- Migration version
- Forward migration steps
- Rollback or mitigation strategy
- Data backfill plan (if required)

Rules

- Migrations must be:

  - Idempotent
  - Ordered
  - Tested in CI

- No manual production changes

## 🧪 Validation Checklist (AI Must Answer)

Before finalizing the schema, answer:

1. What happens if old backend code runs against this schema?
2. Can this schema change be deployed without downtime?
3. Can a column/table be safely removed later?
4. Are reads insulated from table changes?
5. Can data be migrated incrementally?

If any answer is unclear → redesign.

---

## 🧠 Output Expectations

When responding, always provide:

- Schema DDL
- Explanation per table
- Evolution strategy
- Backward compatibility notes
- Future change examples

---

## Final Rule (Hard Stop)

> If a schema change requires immediate backend refactoring,
> the schema design is considered failed.
