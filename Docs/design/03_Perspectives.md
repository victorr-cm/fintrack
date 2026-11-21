# 03 · Stakeholder Perspectives

Each stakeholder looks at FinTrack differently. Their concerns became requirements; the last
column traces them.

| Stakeholder | Wants | Worries | Becomes |
|---|---|---|---|
| **End user ("Sam")** | Quick monthly overview; early warning; little typing | Losing data; wrong totals; confusing commands | FR-01…FR-09, NFR-03, NFR-05, NFR-07, BR-10 |
| **Privacy-conscious user** | Data never leaves the laptop | Bank credentials asked for | NFR-02 (no network, no log-in) |
| **Marker / teacher** | Clear UML, justified patterns, > 50 tests, > 10 bugs, AI provenance | Patterns used "because we had to" | Patterns tied to a concrete change scenario (Analysis & Design §4) |
| **Developers (team)** | Parallel work without conflicts; small classes | Merge conflicts in one big class; unclear ownership | Layered packages, one owner per package, Facade as the only integration point (ADR-002) |
| **Tester (Person 3)** | Pure, deterministic logic; no console in core classes | Hidden I/O, dates from `now()` | Core packages free of I/O; months passed in explicitly (`YearMonth`) |
| **Maintainer / future extender** | Add a bank format or rule type without rewriting | Long `if/else` chains | Adapter for formats, Factory + Chain for rules (ADR-004, ADR-006) |

## Conflicts and how they were resolved
| Conflict | Resolution |
|---|---|
| User wants rules to "just fix everything" vs user wants control | Rules never overwrite a category the user set by hand (BR-4) |
| Frequent alerts (safety) vs alert fatigue | Alert only when the status gets worse, once per category per month (BR-6) |
| Rich GUI (demo appeal) vs deadline | CLI only (ADR-001); the demo uses a scripted story and coloured output |
| Many bank formats vs time | 2 formats now; adding one is a single new class (ADR-006) |
