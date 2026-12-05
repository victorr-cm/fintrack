# AI Provenance: Person 1 packages (`domain`, `categorisation`, `budget`) and design docs

**Tool:** Claude (Anthropic), used through Claude Code. **Human reviewer:** Person 1.
**Honesty note:** the first draft of the code, tests and design documents in these packages was
AI-generated from our brief and the course documents. The table below records the design
decisions and corrections made during drafting and review. The "Human review" section below records
what Person 1 checked and changed, and the corrections the team made to these classes later.

## Decisions and corrections made during drafting
| Area | First idea | Changed to | Why |
|---|---|---|---|
| `Money` | Store a `BigDecimal` | `long` cents + `BigDecimal` only for parsing | Exact, simple `equals` (ADR-003) |
| `Money.parse` | Round to 2 decimals | Reject > 2 decimals (`RoundingMode.UNNECESSARY`) | A silent rounding hides bad input (BR-2) |
| `Transaction` amount | Signed amount | Positive amount + `TransactionType` | Removes sign bugs (BR-1) |
| Budget threshold | `spent / limit >= 0.8` in `double` | `spent*100 >= limit*80` in `long` | No floating-point error at the exact boundary (TC-BST-02) |
| Alerts | Notify on every `evaluate` | Notify only on escalation, per month | Alert fatigue, found in the grill log Q7 (BR-6) |
| `PrintingBudgetListener` | Over-budget amount computed with a confusing double subtraction | `Money.ZERO.minus(remaining)` | Readability, caught in self-review before the first test run |
| Rules | `List<Predicate>` | Abstract handler chain + Template Method | Named, describable rules for the CLI (ADR-004) |

## Human review (Person 1)
What I checked or changed myself after the AI drafts, with the evidence for each entry.

| Date | File | What I checked / changed | Why |
|---|---|---|---|
| 2026-11-21 | `Docs/design/04_Grill_Log.md`, `CONTEXT.md` | Grilled every draft decision with 17 questions checked against the course documents before any code was written. Several answers changed the design: exactly 100% stays WARNING (Q6), alerts only on escalation (Q7), budgets count expenses only (Q8), calendar month not "last 30 days" (Q9) | The AI's first drafts left these edge cases open; each one is now a business rule (BR-5, BR-6) with a boundary test (TC-BST-01, TC-BTR-02..05) |
| 2026-11-21 | `domain`, `categorisation`, `budget` and their tests | Read every class against BR-1..BR-6 and ran `mvn verify` myself: 76 runs, 0 failures, 98.3% line / 92.4% branch. Kept the test names in the agreed `TC-<AREA>-<NN>` form so the report can trace them | The packages are the base every other member codes against; they had to be green before the handover |
| 2026-11-21 | `Docs/design/uml/*.puml` → `*.png` | Rendered all six PlantUML diagrams to PNG, compared each one with the code, and embedded them in the report and `ARCHITECTURE.md`. Fixed a message label in `seq_add_rule_recategorise.puml` that showed escaped quotes (`\"tesco\"`) instead of the text the CLI prints | The diagrams must show what the user really sees (commit d4f13f3) |
| 2026-11-21 | `Docs/design/build_report.py`, `md_to_pdf.py` | Removed the AI-written document-generation scripts from the repository | They were tools for producing the documents, not part of the product; the repository holds deliverables only (commit bfac79c) |
| 2026-11-21 | repository layout | Replaced the old `com.financetracker` skeleton with the `fintrack` layout from the class diagram; agreed with the team to drop `AGENTS.md`, the CI workflow and the Maven wrapper | One build path (`mvn verify` in `Source/`) that every member uses (commit 6965c72, PR #10) |
| 2026-12-05 | report ch. 1 and 3, `Docs/design/uml` | Checked the as-built diagrams (PR #31) against the 1.0.1 code and replaced Figures 2 and 6 in the report; rewrote §3.4 to the as-built pipeline (execute → save, undo on failure → history → evaluate); replaced the placeholder test ids in the traceability matrix with the real ones; re-ran `mvn clean verify` (312 tests, 0 failures) for the final numbers | Issue #39: the design chapters must describe the system that was released |
| 2026-12-05 | released 1.0.1 (jar), all CLI commands | Break-it tested the release (bad dates and amounts, quoting, Unicode, BOM/CRLF files, corrupt data files, export over data files, undo chains, restarts) and logged three real bugs with the W07 template: #67 extra words accepted by commands without arguments, #68 unclear error for `--data <file>`, #69 undo messages with the full id. Each was fixed on a `fix/` branch with a regression test that failed first (TC-BUG-29..31, PRs #70-#72) | Issue #37 asked for more real bugs; the fixes keep NFR-05 ("one clear error") true for every command |
| 2026-12-05 | `Docs/design` (UML, ADRs, CONTEXT.md, 05_Requirements.md) | Compared every design document with the code: updated `class_core`, `class_overview`, `seq_import` and `seq_set_budget_alert` to the as-built budget pipeline (prepare → save → push → publish, bug #59), set ADR-008/009 to Accepted, made BR-6 match TC-BTR-05 (a later rise alerts again), replaced the placeholder test ids in §5.5 | The report, the design documents and the code must tell the same story |
| 2026-12-05 | release 1.0.2, `report` command, `Docs/NFR-07_Hallway_Test.md` | Did a simulated first-time-user walkthrough (only `help`, fresh `Release/` folder) to prepare the NFR-07 hallway test. Found #75: after importing the November sample, `report` showed an all-zero report for the current month with no hint. Fixed in 1.0.3 with a hint to the latest month (TC-BUG-32 failed first, PR #76). Wrote the hallway-test protocol; the walkthrough is labelled as preparation, not as NFR-07 evidence | A new user's first report must not look like a failed import; NFR-07 needs a real non-team tester, which a team member cannot replace |
| 2026-12-05 | `help` command, `Docs/NFR-07_Hallway_Test.md` §5 | Ran a **simulated** usability evaluation (three first-time-user personas typing into the real application; no non-team person took part, times estimated) and a heuristic check. Found #78: my own fix for #67 had turned `help import` into a usage error. Fixed in 1.0.4 with `help <command>` (TC-BUG-33 failed first, PR #79) and updated the CLI contract. The evaluation is reported as simulated and NFR-07 stays unverified until the real hallway test | A fix can introduce a new problem; the AI's first #67 fix was accepted without checking how users ask for help |

## AI said X, it was changed to Y because Z (P1 code, found after the handover)
The P1 packages were AI-drafted, so later reviews and bug hunts by the team also found mistakes in them. They are
recorded here so that the provenance of these classes is complete.

| Class | AI draft (X) | Changed to (Y) | Why (Z) | Evidence |
|---|---|---|---|---|
| `Money.parse` | Parsed with `new BigDecimal(text)`, which also accepts `1e2`, `.5` and `5.` | Accepts only plain decimals (`[+-]?\d+(\.\d+)?`) | A bank file with `1e2` would have been imported as 100.00 without warning; fixed at the root because the `add` command uses the same method (P2, decision D2) | TC-MON-09..11, commit ac36232 |
| `Money.parse` | No upper limit on amounts | Rejects amounts above 1,000,000,000.00 | Sums and percentages could overflow a `long` after the data was already saved (bug #20) | TC-BUG-20, PR #26 |
| `BudgetSnapshot.percentUsed` | Always rounded down | Rounds up only when EXCEEDED | 100.40 of 100 showed "100% EXCEEDED"; the number now always agrees with the status (bug #22) | TC-BUG-22, PR #29 |
| `BudgetTracker` | Last notified status kept in memory only | Status history saved with the data and restored at start-up | A restart forgot that a WARNING had been shown and repeated it, breaking BR-6 (bug #59) | TC-BUG-28, PR #62 |
| `BudgetTracker` budget order | Re-adding a budget appended it at the end | Undo restores the original position | Undoing `budget remove` changed the list order (bug #58) | TC-BUG-27, PR #61 |
| `Categoriser` errors | `IndexOutOfBoundsException` for a bad priority | The service turns it into a clear `IllegalArgumentException` | The CLI shows exception messages as-is; a raw index error is not a user message (P2, decision F4) | TC-SVC-09 |
