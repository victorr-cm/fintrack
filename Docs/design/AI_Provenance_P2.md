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
