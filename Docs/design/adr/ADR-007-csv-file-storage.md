# ADR-007: Local CSV files behind a Repository, auto-saved atomically
**Status:** Proposed (accepted once the co-deciders approve the handover PR) · **Date:** 2026-11-21 · **Deciders:** P1, P2

**Context.** Data must survive restarts (FR-11), stay local (NFR-02) and be inspectable for the
demo and debugging. No external libraries (ADR-009).

**Decision.** Three CSV files in `./fintrack-data/` (format in ARCHITECTURE §4). The service talks to
the `TransactionRepository` interface; `FileStore` loads at start-up and saves after every
successful change, writing to a `.tmp` file and then making an atomic move.

**Consequences.** + Readable in Excel; + a crash mid-write never corrupts data; + an in-memory
repository makes service tests fast. − Rewrites whole files on each save; fine for < 10k rows.

**Alternatives.** Java serialization (fragile, unreadable); JSON (needs a library or a hand-written
parser); SQLite (needs a driver dependency).
