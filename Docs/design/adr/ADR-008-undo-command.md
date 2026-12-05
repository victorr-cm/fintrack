# ADR-008: Undo with the Command pattern
**Status:** Accepted (implemented in PR #17; P4's fix #58 builds on it, PR #61) · **Date:** 2026-11-21 · **Deciders:** P1, P2, P4

**Context.** FR-13 needs undo for add, edit, delete, categorise and import.

**Decision.** `UndoableCommand { execute(); undo(); description(); }`. `FinanceService.run(cmd)`
executes it, pushes it onto `CommandHistory` (a stack, max 50), then categorises, evaluates and saves.
`undo()` pops and reverses. Because transactions are immutable (ADR-010), a command keeps the old
object and puts it back.

**Update 2026-11-23 (P2, implementation).** As built, `run` saves before it pushes and evaluates, and undoes the command if saving fails (BR-10). `CommandHistory` exposes `push`/`pop`/`size`, and `FinanceService.undo()` does the save-or-revert. **Update 2026-11-27 (P4, bug #59).** The remembered budget status is updated before saving (so it is saved too) and the alerts are published only after the save and the push; a failed save also restores the remembered statuses.
**Update 2026-12-05 (P1).** Status changed to Accepted: the decision is implemented and was used by every later change.

**Consequences.** + Each operation is a small, testable class. + Undo of an import = remove the
imported ids. − History is lost on exit (stated in `help`).

**Alternatives.** Snapshot the whole data set before each change (Memento): simpler, but costs memory and is
less instructive for the course.
