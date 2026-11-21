# ADR-005: Budget alerts with Observer; alert on escalation only
**Status:** Accepted · **Date:** 2026-11-21 · **Deciders:** P1

**Context.** Several actions change spending (import, add, edit, categorise, undo). Alerts must
appear after any of them without each command knowing about alerts. Repeated alerts annoy users.

**Decision.** `BudgetTracker` is the subject; `BudgetListener` is the observer. The service
calls `evaluate(month, transactions)` after each change. The tracker remembers the last status per
(month, category) and notifies only when the status gets worse (BR-6). `PrintingBudgetListener`
prints to a `PrintStream`; tests use a lambda that records events.

**Consequences.** + Commands stay unaware of alerts. + New channels (log file, sound) are a new
listener. + Pure logic, easy to test. − Alert state is in memory, so after a restart an already
exceeded budget alerts once more. We accept this; it reminds the user.

**Alternatives.** Check budgets inside every command (duplicated code); alert on every evaluation (noisy).
