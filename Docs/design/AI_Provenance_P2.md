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
