# ADR-001: Console application in Java 17
**Status:** Proposed (accepted once the co-deciders approve the handover PR) · **Date:** 2026-11-21 · **Deciders:** P1, P2

**Context.** The course requires Java source, JUnit tests and a runnable `.jar`/`.bat`. We have
about one week of build time. GUI code is slow to write and hard to unit test.

**Decision.** A command-line app (`java -jar FinTrack.jar`) targeting Java 17 (LTS, records,
`instanceof` patterns). All logic sits below the `cli` package, so a GUI could be added later.

**Consequences.** + Fast to build, fully testable, easy to demo with a script. − Less visual
impact, which we offset in the demo with clear output and alerts. − Users must learn commands, so `help` is a Must (FR-14).

**Alternatives.** JavaFX GUI (rejected: time, testing); Swing (dated, same problems).
