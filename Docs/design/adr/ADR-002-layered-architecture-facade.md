# ADR-002: Layered architecture with a FinanceService facade
**Status:** Proposed (accepted once the co-deciders approve the handover PR) · **Date:** 2026-11-21 · **Deciders:** P1, P2

**Context.** Five people code in parallel over a few days. If the CLI called the domain directly,
every feature would edit the same classes and cause merge conflicts.

**Decision.** Packages `cli → service → {domain modules, importer, storage}`, dependencies pointing down
only. `FinanceService` is the single entry point for the CLI (Facade). Each package has one owner.
Objects are wired in `App.main` (composition root) with constructor injection.

**Consequences.** + Parallel work, clear ownership, each module testable alone. + A GUI would
reuse the facade. − The facade can grow large, so it only coordinates; logic stays in the modules.

**Alternatives.** MVC with controllers per command (more classes, little gain in a CLI).
