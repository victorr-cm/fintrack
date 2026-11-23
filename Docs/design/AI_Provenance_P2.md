# AI provenance: Person 2 (implementation)

Evidence for the Implementation chapter ("clear documentation of AI-generated vs. human-refined code").
One section per issue. Tool: Claude Code (Claude Opus), used in the course workflow:
plan (human checks) → tests first (red) → build (green) → fresh-context AI review → human review → PR.

## #3 Importer (`fintrack.importer`, PR for branch `feat/3-importer`)

### What the AI generated

| File | AI-generated? | Human role |
|---|---|---|
| `importer/CsvParser.java`, `BankCsvFormat.java`, `GenericCsvFormat.java`, `DebitCreditCsvFormat.java`, `CsvImporter.java`, `Dates.java`, `RowError.java`, `ImportResult.java` | yes | Approved the plan and the test expectations before any code was written; decided D1-D3 below |
| `test/.../importer/CsvImporterTest.java`, `CsvParserTest.java` (TC-IMP-01..17) | yes | Checked the expected values against BR-1, BR-2, BR-9 and handover §4 before the build |
| `domain/Money.java` (`parse` validation), `MoneyTest.java` (TC-MON-09..11) | yes | Chose to fix the root cause in P1's class instead of patching the importer (D2) |
| `samples/nov_generic.csv` line 16 | yes | Chose to fix the sample (D1) |

### "AI said X, we changed it to Y because Z"

1. **Sample data contradicted the handover.** The handover (and an earlier AI audit of the branch) said
   `nov_generic.csv` line 16 has a bad date, so "16 parse, 15 import". Cross-checking the file during planning
   showed `2026-11-19,not-a-date,-5.00`: the date column is valid and the text is in the *description*, so every
   row parsed. **Decision (human, D1):** fix the sample to `not-a-date,Corner Shop,-5.00` so the demo shows a
   bad row and TC-IMP-01/04 match the documented numbers.

2. **`Money.parse` accepted scientific notation.** `BigDecimal` accepts `"1e2"` (= 100.00), `".5"` and `"5."`.
   Options: validate only in the importer, or fix `Money.parse`. **Decision (human, D2):** fix `Money.parse`
   because the CLI `add` command uses it too. The AI then proposed keeping a leading `+` valid because banks write
   credits as `+320.00`; accepted. Evidence: TC-MON-09, TC-MON-10, TC-IMP-15.

   ```java
   // before: new BigDecimal(text.trim()) accepted "1e2"
   private static final Pattern PLAIN_DECIMAL = Pattern.compile("[+-]?\\d+(\\.\\d+)?");
   if (!PLAIN_DECIMAL.matcher(text.trim()).matches()) {
       throw new IllegalArgumentException("Not a valid amount: " + text);
   }
   ```

3. **Invisible character in the source.** The AI meant to write the escape `'\uFEFF'` (Excel byte-order mark)
   but its file-writing tool stored the raw invisible character in `CsvImporter.java` and the test. It compiled
   and passed, so tests could not catch it; the fresh-context AI reviewer did. Replaced with the escape.

4. **Wrong error reason for huge amounts.** `99999999999999999999.00` was reported as "more than 2 decimal places"
   because one `catch` covered two different failures. Split into "more than 2 decimal places" and
   "Amount is too large" (TC-MON-11).

5. **Interface deviation from the handover.** `BankCsvFormat` gained `List<String> header()` (with a default
   `supports()`), so the "unknown format" error can list the supported headers without hard-coding them in the
   importer (NFR-08: a new bank = 1 class + 1 line). Approved by Victor; P1 to update the class diagram.

### Fresh-context AI review (W06 code-review → receiving-code-review)

11 findings, 0 blockers. Accepted 7: non-UTF-8 file gave a cryptic error; misleading `\n` round-trip test;
overflow message; 6 missing error-path tests; tests asserting counts but not reasons; raw BOM; document
`header()` as authoritative. Rejected 4 with reasons: the `ArithmeticException` catch is not dead
(`Long.MIN_VALUE` negation); lenient mid-field quotes are harmless; `1/1/2026` is a bad row by spec
(`dd/MM/yyyy`); the `samples/` path is fine because Maven and the IDE run from `Source/`.

### Known limitations

- A quoted field spanning several lines is not supported (files are read line by line; banks do not produce it).
- Thousands separators (`1,000.00`) and currency symbols are bad rows (BR-2 allows plain decimals only).

### Human review (Victor)

| What I checked or changed | Why |
|---|---|
| Chose to fix the sample file (D1) instead of changing the documented numbers | The demo must show a bad row being reported; the handover's numbers then become true |
| Chose to fix `Money.parse` at the root (D2) instead of validating only in the importer | The CLI `add` command uses the same method, so a local fix would leave `1e2` accepted there |
| Accepted multi-line quoted fields as a known limitation (D3) | Bank exports do not produce them; supporting them would complicate the line-based reader |
| Approved the plan, the TC-IMP test list and the `header()` interface change before the build | Plan before build (W04): tests come from the rules, not from the code |
| Reviewed the diff against 5 points: sign rule (BR-1) in `GenericCsvFormat`, no rounding (BR-2) in `Money.parse`, bad rows never stop the import and line numbers are physical (BR-9, NFR-05) in `CsvImporter`, exactly one of Debit/Credit in `DebitCreditCsvFormat`, test expectations TC-IMP-01/05/11 derived from the rules. No changes needed | Human check of the business rules before merging, since the PR is self-merged |

**Result observed:** `mvn clean verify` → 130 tests, 0 failures; `fintrack.importer` 100% line / 95.2% branch.

## #2 Storage (`fintrack.storage`, branch `feat/2-storage`)

### What the AI generated

| File | AI-generated? | Human role |
|---|---|---|
| `storage/TransactionRepository.java`, `InMemoryTransactionRepository.java`, `AppData.java`, `FileStore.java` | yes | Decided S1-S4 below before any code was written; approved the test list |
| `test/.../storage/InMemoryTransactionRepositoryTest.java`, `FileStoreTest.java` (TC-STO-01..13) | yes | Checked the BR-7 boundaries and the user-facing error texts before the build |

### Human decisions

- **S1 corrupt data file → refuse to load** (error names file, line and reason) instead of skipping rows like the
  importer. Reason: the bank CSV stays on disk, but the data file is the user's only copy, so a skipped row would be
  deleted for good at the next auto-save.
- **S2 write all three `.tmp` files, then move them**, instead of write+move one by one. A failure while writing leaves
  the old data intact; the remaining window (a crash between the three moves) is documented as a known limitation.
- **S3 id prefix is case-insensitive; an empty prefix is an error** ("Id prefix is empty"), not "ambiguous".
- **S4 file formats**: `type` as `INCOME`/`EXPENSE`, `manual` as `true`/`false`, a header row in all three files
  (ARCHITECTURE §4 left these open).

### "AI said X, we changed it to Y because Z"

1. **Header skipped without a check.** The first version of `FileStore.load` ignored line 1. A file whose header was
   lost would silently drop its first transaction, and the next auto-save would delete it, contradicting S1.
   Now the header must match exactly (a leading byte-order mark is tolerated). Evidence: TC-STO-10, TC-STO-12.
2. **Test expectation taken from the code.** The AI's first rule-order test compared `RuleFactory.toSpec` with
   itself on both sides, so it could not detect a wrong format. Replaced with literal expected rows and a test of
   the exact file text (TC-STO-04, TC-STO-12).
3. **Leftover temp files.** If a move failed (on Windows, e.g. the CSV open in Excel), the other `.tmp` files stayed
   behind. The cleanup now covers the moves too; TC-STO-13 shows a failed save keeps the previous files.

### Fresh-context AI review

9 findings, 0 blockers. Accepted 6 (header check, duplicate ids/budgets on load, tmp cleanup after a failed move,
file name on invalid UTF-8, self-referential test, missing error-path tests). Rejected 2 with reasons: line breaks in a
description cannot be produced (CLI and importer are line-based; documented in `CsvParser`); "`TESCO `" vs "`TESCO`"
is already handled because `Transaction` trims descriptions. Noted 1 for #4: the service must save `repo.findAll()`.

### Human review (Victor)

| What I checked or changed | Why |
|---|---|
| Reviewed the diff against 5 points: the BR-7 duplicate fields in `containsDuplicateOf`, the user-facing id-prefix errors, S1 (corrupt file refused with file + line) and S2 (all `.tmp` written before any move, cleanup on failure) in `FileStore`, and the on-disk format in TC-STO-12. No changes needed | Human check of the business rules and of my own decisions before merging, since the PR is self-merged |

**Result observed:** `mvn clean verify` → 160 tests, 0 failures; `fintrack.storage` 96.0% line / 92.2% branch.

## #4 FinanceService (`fintrack.service`, `fintrack.command`, branch `feat/4-service`)

### What the AI generated

| File | AI-generated? | Human role |
|---|---|---|
| `service/FinanceService.java`, `ImportSummary.java` | yes | Decided F1-F5 below before any code was written; approved the test list |
| `command/UndoableCommand.java` (interface from ADR-008), `CommandHistory.java` (push-only stub for P4's #7) | yes | Chose to leave the real undo to P4 (F2) |
| `test/.../service/FinanceServiceTest.java` (TC-SVC-01..12) | yes | Checked the import counts and the 117.60 / 84% alert by hand against the sample before the build |

### Human decisions

- **F1 save before alerting, roll back on a failed save.** ARCHITECTURE §3 evaluated budgets (printing alerts)
  before saving, so an alert could appear for a change that then failed to save, and memory and disk would
  disagree. Chosen pipeline: execute → save → (failure: undo in memory, rethrow) → history → evaluate. P1 to
  update `seq_set_budget_alert`.
- **F2 undo stays with P4.** P2 adds only the `UndoableCommand` interface and a push-only `CommandHistory`, which
  the rollback needs anyway; the real history, `undo()` and the CLI command remain issue #7.
- **F3 `setBudget(category, limit, currentMonth)`**: the month comes from the CLI, the only layer that may read the
  clock, instead of injecting a clock.
- **F4 rule priorities stay 0-based** (CONTEXT.md: "0 is tried first"); out-of-range values become a clear
  `IllegalArgumentException` instead of P1's `IndexOutOfBoundsException`.
- **F5 mutating methods declare `throws IOException`** because any save can fail.

### "AI said X, we changed it to Y because Z"

1. **A rollback test that could not fail.** The AI's first TC-SVC-11 started from empty data, so "no alert fired"
   was true whatever the code did, and it covered 4 of 11 kinds of change. Rewritten: a budget at 70% first, then
   every kind of change while saving is blocked, asserting the full state is unchanged and no alert fired.
   Verified by **mutation**: removing `command.undo()` makes the test fail; restored afterwards.
2. **Lost error on a failed rollback.** If `undo()` itself threw during the rollback, the original save error was
   replaced. Now the undo failure is attached with `addSuppressed` and the save error is rethrown.
3. **Misleading comment.** The comment said every `execute()` "throws before changing anything"; batches (import,
   recategorise) are only safe because ids are fresh and inputs are validated first. The comment now says so and
   why undoing after a failed `execute()` would be unsafe.

### Fresh-context AI review

11 findings, 0 blockers. Accepted 3 (lost error in rollback, misleading comment, weak rollback test + missing
rollback coverage). Rejected 4 with reasons: a throwing listener (the only listener prints; the CLI catches
everything as a last resort, #5); undoing a budget change resets alert status (that is BR-6: "changing a budget
resets it"); `null` arguments (the CLI never passes null). Noted 2 for P4's #7: undoing a delete re-adds the row
after its same-date ties (cosmetic order change); undo must go through the same save-or-revert step.

### Human review (Victor)

| What I checked or changed | Why |
|---|---|
| Reviewed the diff against 5 points: the `run` pipeline (F1: alerts only after a successful save, undo on failure), duplicate detection in `importStatement` (stored rows and earlier rows of the same file, BR-7), `editTransaction` keeping the id and the manual flag (BR-4) and evaluating old and new month, the F3/F4 signatures and errors in `setBudget`/`addRule`, and the rollback test TC-SVC-11. No changes needed | Human check of the integration point and of my own decisions before merging, since the PR is self-merged |

**Result observed:** `mvn clean verify` → 189 tests, 0 failures; `fintrack.service` 95.0% line / 90.0% branch;
`fintrack.command` 100% line.

## #5 CLI + App (`fintrack.cli`, `fintrack.App`, branch `feat/5-cli`)

### What the AI generated

| File | AI-generated? | Human role |
|---|---|---|
| `cli/Tokenizer.java`, `CliCommand.java`, `CommandLoop.java`, `Commands.java`, `App.java` | yes | Decided C1-C4 below and approved every output line of the demo before any code was written |
| `test/.../AppTest.java` (system tests, W08 style), `cli/TokenizerTest.java` (TC-CLI-01..12) | yes | Checked the demo numbers (149.40 / 83%) and the user-facing error messages before the build |

### Human decisions

- **C1 first run = nothing saved at all** → 7 starter rules (goal G1). Checking for `rules.csv` would make the cli
  layer touch files. Known limitation: deleting every rule, transaction and budget brings the starter rules back.
- **C2 commands of other issues answer "Not available yet: … issue #N"** (`report`, `export`, `undo`, list filters),
  so `help` is complete from the start and each issue only replaces its own command.
- **C3 output formats** approved line by line (they are the demo and the README example).
- **C4 `App.run(args, in, charset, out, today)`** separate from `main`, so system tests drive the real application
  with a script and a fixed date; only `App.main` reads the clock.

### "AI said X, we changed it to Y because Z"

1. **Starter rules in the undo history.** The AI's first `App` added the starter rules through `service.addRule`,
   which pushes each one onto `CommandHistory`. Invisible today, but once undo (#7) works, a new user's first `undo`
   would silently delete a starter rule. Now they are seeded into the `Categoriser` before the service exists and
   saved once.
2. **A test that checked less than it said.** TC-CLI-05 used `|` as the CSV delimiter, which also split the expected
   text `<income|expense>`, so the assertion silently compared only `...<income`. Changed the delimiter to `;`
   (comment in the test explains why).
3. **Wrong input encoding on Windows.** Input was decoded as UTF-8, but a Windows console sends its own code page,
   so typed accents would be garbled. `main` now reads with the console's charset.
4. **Silent wrong folder.** `--dta x` (a typo) was ignored and data went to `./fintrack-data`. Unknown options are now
   refused with exit code 2.
5. **Over-long usage errors.** `rule remove 0 1` printed all four `rule` usage lines; now only the typed sub-command.

### Verified in the real application

The packaged `FinTrack.jar` was run with a scripted session (budget, two imports, budget list, list, a bad command,
exit): exit code 0, the `[WARNING]` alert printed once, and the second import (98%, still WARNING) printed **no**
second alert, which shows BR-6 working end to end.

### Fresh-context AI review

15 findings, 0 blockers. Accepted 9 (the five above, `--priority` given twice, `Error: null` fallback, help test
checking only first lines, missing tests for App's error paths). Rejected 5 with reasons: one-method command
registration (issues #6-#8 will be done one after another, so no parallel merge conflicts); listener location and
non-breaking spaces (out of scope); duplicate TC ids in display names (intentional groups); a help note about
`budget set` evaluating only the current month (that is UC-04). Noted 1 (C1 limitation).

### Human review (Victor)

| What I checked or changed | Why |
|---|---|
| Reviewed against 5 points: ran the packaged jar with the demo session, tried to break it with bad input (each gave one `Error:` line and the app kept running), the three levels of `catch` in `CommandLoop` (NFR-05), starter rules seeded before the service exists (C1 + review finding 1), and the demo numbers in TC-CLI-03. No changes needed | This is the part shown in the demo, so it was checked in the real application, not only in the tests |

**Result observed:** `mvn clean verify` → 230 tests, 0 failures; `fintrack.cli` 93.4% line / 85.7% branch;
`fintrack` (App) 91.1% line; whole project 96.3% line / 90.4% branch.

## #6 Report + export (`fintrack.report`, `storage.ReportFile`, branch `feat/6-report`)

Issue #6 was assigned to P3; Victor (P2) implemented it because no work had started by the feature freeze.

### What the AI generated

| File | AI-generated? | Human role |
|---|---|---|
| `report/ReportGenerator`, `MonthlyReport`, `CategoryTotal`, `ReportFormatter`, `TextReportFormatter`, `CsvReportFormatter`; `storage/ReportFile`; `cli/Confirm`; `report`/`export` commands | yes | Decided R1-R3 below; approved the report layout and the hand-computed sample totals before the build |
| Tests TC-REP-01..07, TC-SVC-13, TC-CLI-13 | yes | Checked 1820.00 / 894.52 / 925.48 against the sample file before the build |

### Human decisions

- **R1** FR-10 "overwrites only after the user confirms" → an interactive `Overwrite? (y/N)` question (default no).
- **R2** writing the export file goes in `storage.ReportFile` (only importer/storage touch files).
- **R3** category totals sorted largest first, ties by name.

### "AI said X, we changed it to Y because Z"

1. **CSV injection.** The first CSV formatter wrote category names as they are. Names come from imported bank
   files, and Excel runs a cell starting with `=`, `+`, `-` or `@` as a formula. Names are now prefixed with `'`;
   numbers are untouched (TC-REP-06).
2. **Excel and UTF-8.** Without a byte-order mark Excel misreads accented names; the CSV now starts with one.
3. **Overwrite race.** The first version checked "exists" and then moved with `REPLACE_EXISTING`, so a file created
   in between would be replaced without confirmation. Without permission to overwrite, the move now fails instead.
4. **Temp file collision.** `report.csv.tmp` could be a real user file; a unique temp name is used now (TC-REP-07).

### Fresh-context AI review

7 findings, 0 blockers. Accepted 6 (the four above, exporting to a folder, a direct test of answering "n").
Rejected 1 with reason: tie-break and BR-8 merging are already covered by TC-REP-02. Also rejected the "month cell
shown as a date in Excel" part of finding 2 (cosmetic; the value is correct).

### Human review (Victor)

| What I checked or changed | Why |
|---|---|
| Reviewed against 4 points: month filtering and income/expense separation in `ReportGenerator`, the CSV injection guard (names only, never numbers), overwrite only after a 'y' in `ReportFile` and the `export` command, and ran `report`/`export` in the real application. No changes needed | Human check before merging, since the PR is self-merged |

**Result observed:** `mvn test` → 243 tests, 0 failures; `fintrack.report` + `ReportFile` 98.8% line / 94.4% branch.

## #7 Undo (`fintrack.command`, `FinanceService.undo`, branch `feat/7-undo`)

Issue #7 was assigned to P4; Victor (P2) implemented it because no work had started by the feature freeze.

### What the AI generated

| File | AI-generated? | Human role |
|---|---|---|
| `command/CommandHistory` (stack, max 50, `pop`), `FinanceService.canUndo/undo`, `undo` command | yes | Decided U1 and U3; reversed U2 after the review (below) |
| Tests TC-UND-01..08, TC-CLI-14 | yes | Approved before the build |

### Human decisions

- **U1** `CommandHistory` exposes `push/pop/size`; the undo-with-save logic lives in `FinanceService.undo()`, because
  it must save and revert like every other change (F1). Class diagram: `CommandHistory.undo()` becomes `pop()`.
- **U3** the commands stay as the service's internal commands (not in the diagram) instead of ten new classes.
- **U2 reversed.** First decision: undo prints no budget alert. The fresh review showed this breaks BR-6: add 120 on a
  budget of 100 (EXCEEDED alert), undo, add 120 again → no alert, while the same sequence with `delete` does alert.
  Victor reversed U2: undo now evaluates the months the change touched, like any other change.

### "AI said X, we changed it to Y because Z"

1. **Undo and BR-6** (above). Fix: each change in the history remembers its months (`Recorded`), and undo evaluates
   them. Evidence: TC-UND-08; **mutation check**: removing that evaluation makes TC-UND-08 fail.
2. **A failed undo lost the command.** If `undo()` threw, the popped command disappeared from the history; it is now
   pushed back. If a failed save cannot be redone either, it is not offered again (state unknown).

### Fresh-context AI review

5 findings, 0 blockers. Accepted 4 (BR-6 after undo, lost command on a failed undo, retry test after a failed save,
`undo extra` usage test). Known limitations: undoing `budget remove` with two or more budgets, or undoing a delete,
changes the display order (budgets / same-date transactions); values are restored exactly.

### Human review (Victor)

| What I checked or changed | Why |
|---|---|
| Reviewed against 4 points: the `undo()` flow (pop, undo, save, redo on a failed save, then evaluate), `Recorded` keeping the months of each change, the 50 limit in `CommandHistory`, and tried undo in the real application. Reversed decision U2 after the review showed it broke BR-6 | Human check before merging, since the PR is self-merged |

**Result observed:** `mvn test` → 254 tests, 0 failures; `fintrack.command` 100% line; `fintrack.service` 96.4% line / 93.2% branch.

## #8 List filters (`command.TransactionFilter`, `FinanceService.find`, branch `feat/8-filter`)

Issue #8 was assigned to P4; Victor (P2) implemented it because no work had started by the feature freeze.

### What the AI generated

| File | AI-generated? | Human role |
|---|---|---|
| `command/TransactionFilter`, `FinanceService.find`, `list` filter parsing | yes | Decided L1-L2 below; approved the test list |
| Tests TC-FLT-01..07 (TC-FLT-05 is an MC/DC set for the three-condition AND) | yes | Approved before the build |

### Human decisions

- **L1** filter keywords in any order, each at most once; unknown or repeated keyword → one clear error.
- **L2** `search` matches text inside the description only, ignoring case.

### "AI said X, we changed it to Y because Z"

1. **A keyword taken as a value.** The first parser read the arguments strictly in pairs, so `list search month 2026-11`
   took `month` as the search text and then failed on `2026-11` with a misleading message. A keyword in a value
   position now gives "search needs a value".

### Fresh-context AI review

6 findings, 0 blockers. Accepted 4 (keyword as a value, tests for filtering with no data, upper-case keywords and a
padded search text). Rejected 2: perfect case folding for `ß`/`İ` (acceptable), a brittle-looking CLI test (works;
single filters are covered at service level).

### Human review (Victor)

| What I checked or changed | Why |
|---|---|
| Reviewed against 3 points: the AND of the three conditions in `TransactionFilter.matches`, the keyword parsing and its errors in `Commands.filter`, the MC/DC test set TC-FLT-05; and tried the filters in the real application. No changes needed | Human check before merging, since the PR is self-merged |

**Result observed:** `mvn test` → 284 tests, 0 failures; `TransactionFilter` 100% line.

## Bug fixes (W07 flow: Issue → `fix/` branch → failing regression test → fix → PR)

The bugs were found by an exploratory session on the packaged jar (AI-driven scripts, results checked by Victor) and
logged with the course Bug report template (#19-#23).

### #19 Export could overwrite the app's own data file (major)

- **Regression tests first:** TC-BUG-19 in `FinanceServiceTest` and `AppTest`; both failed before the fix.
- **"AI said X, we changed it to Y because Z":** the AI's first fix refused *any* file inside the data folder. That
  broke an existing, correct test (TC-CLI-13 exports `nov.csv` next to the data), so it changed more behaviour than
  the bug required. Narrowed to the three data files only (W07: smallest fix), via `FileStore.isDataFile`.
- The check runs before the overwrite question, so the user is never asked to confirm something that will be refused.
- Result: `mvn test` → 286 tests, 0 failures; steps from the bug report replayed on the jar: refused, data intact.

### #20 Very large amounts overflowed (normal)

- **Root cause:** no upper limit on amounts, so sums (`plus`) and percentages (`multiplyExact`) could overflow a long;
  the error appeared after the save, so the user was told a saved change had failed (BR-10) and `report` stayed broken.
- **Fix at the single entry point:** `Money.parse` (P1's class) rejects amounts above 1,000,000,000.00 in either sign,
  with "Amount is too large: … (maximum 1000000000.00)". Every user and file amount goes through it.
- **Regression tests first:** TC-BUG-20 in `MoneyTest` (boundary: exactly the maximum accepted, one cent more
  rejected, both signs) and `AppTest` (the bug's steps); they failed before the fix.
- **Weak test caught by the AI itself (not by a human):** its first version of the "accepted" branch only checked
  "not null" and could not fail; it noticed this after the red run and tightened it to the exact cents of the maximum.
- Result: `mvn test` → 292 tests, 0 failures; bug steps replayed on the jar: rejected, report works.
- Human review: Victor was asked to check the 1,000,000,000.00 cap and merged the PR (accepting it).

### #21 BR-8: other spellings displayed instead of the first one (minor) and #27 flaky test (minor)

- **Fix:** `FinanceService.knownSpelling` returns the spelling already in use (budgets, then rules, then
  transactions). It is applied to manual categories, new rules (rebuilt through `RuleFactory` with the known
  spelling) and budgets; the CLI prints the known spelling. Known limitation: data saved before this fix keeps
  its mixed spellings.
- **Regression tests first:** TC-BUG-21 in `FinanceServiceTest` and `AppTest` (the steps of the issue); both failed
  before the fix.
- **An old test encoded the bug.** `otherCommands` expected "Budget for groceries removed" (the typed spelling). Under
  BR-8 the expectation was wrong, not the code (W04: decide which is wrong against the requirement); updated to
  "Groceries".
- **Flaky test found while running the suite (#27):** TC-CLI-08 asserted the output does not contain "7. ", which
  the random temp folder name can contain. Now it checks only at the start of a line.
- **AI mistake caught by the AI itself:** in the #27 issue text it first wrote a commit id it had not checked; it
  verified with `git rev-parse` and corrected it.
- Result: `mvn test` → 294 tests, 0 failures; issue steps replayed on the jar: only "Food" is shown.
- Human review: Victor was asked to review `knownSpelling`/`withKnownSpelling` and merged the PR.

### #22 Budget percentage rounded down: 100.40 of 100 showed "100% EXCEEDED" (minor)

- **Fix:** `BudgetSnapshot.percentUsed` (P1's class) rounds down, except when EXCEEDED, where it rounds up. The number
  now always agrees with the status: OK < 80, WARNING 80-100, EXCEEDED ≥ 101 (so 100.40 shows 101%). One decimal
  place was rejected because 100.04 would still show "100.0%" next to EXCEEDED.
- **Regression test first:** TC-BUG-22 in the new `BudgetSnapshotTest`, boundaries 79.99 / 80.00 / 99.99 / 100.00 /
  100.01 / 100.40 / 150.00; the two cases just above 100 failed before the fix.
- **AI mistake caught by the AI itself before running:** its first remainder check was off by a factor of 100 (the
  150.00 boundary case would also have caught it); rewritten as `spent × 100 mod limit ≠ 0`.
- Result: `mvn test` → 301 tests, 0 failures; issue steps replayed on the jar: "101% … EXCEEDED".
- Human review: Victor was asked to decide whether "round up only when exceeded" is acceptable and merged the PR.

### #23 Importing a folder gave an unclear error (minor)

- **Fix:** `CsvImporter.read` checks for a folder first: "samples is a folder; give the path of a CSV file".
  Smallest fix (W07): other unclear `IOException` messages were left unchanged.
- **Regression tests first:** TC-BUG-23 in `CsvImporterTest` and a new TC-CLI-05 row; both failed before the fix.
- Result: `mvn test` → 303 tests, 0 failures; issue steps replayed on the jar.
