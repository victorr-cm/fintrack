# ADR-008: Undo with the Command pattern
**Status:** Proposed (accepted once the co-deciders approve the handover PR) · **Date:** 2026-11-21 · **Deciders:** P1, P2, P4

**Context.** FR-13 needs undo for add, edit, delete, categorise and import.

**Decision.** `UndoableCommand { execute(); undo(); description(); }`. `FinanceService.run(cmd)`
executes it, pushes it onto `CommandHistory` (a stack, max 50), then categorises, evaluates and saves.
`undo()` pops and reverses. Because transactions are immutable (ADR-010), a command keeps the old
object and puts it back.

**Update 2026-11-23 (P2, implementation).** As built, `run` saves before it pushes and evaluates, and undoes the command if saving fails (BR-10). `CommandHistory` exposes `push`/`pop`/`size`, and `FinanceService.undo()` does the save-or-revert. Status stays Proposed until P4 confirms.

**Consequences.** + Each operation is a small, testable class. + Undo of an import = remove the
imported ids. − History is lost on exit (stated in `help`).

**Alternatives.** Snapshot the whole data set before each change (Memento): simpler, but costs memory and is
less instructive for the course.
