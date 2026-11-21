# ADR-010: Immutable domain objects
**Status:** Accepted · **Date:** 2026-11-21 · **Deciders:** P1

**Context.** Transactions are shared between the repository, the categoriser, the budget tracker,
reports and undo history. If they were mutable, one module could change another's data unseen.

**Decision.** `Money`, `Category` and `Transaction` are final with final fields. Changes return copies
(`withAutoCategory`, `withManualCategory`), keeping the same `id`. Equality of `Transaction` is by `id`.

**Consequences.** + No aliasing bugs; + undo is trivial; + thread-safe. − The repository must
`replace` the stored object after a change (one method).
