# Handover: Person 1 (Requirements & Design) → Person 2 (Implementation)

**From:** Person 1 · **To:** Person 2 · **Date:** Sat 21 Nov 2026
**Read time:** 15 min. Read §0–§3 now, use §4 while you code.

---

## 0. TL;DR
- Requirements, UML, architecture and 10 ADRs are **done**. The design is fixed; you don't need to redesign anything.
- I have also **built and tested the foundation you code against**: `domain`, `categorisation`, `budget`.
  That's 40 test methods / 76 runs, all green, with 98% line and 92% branch coverage. These packages compile now, so you can use them straight away.
- **Your job:** build `storage` → `importer` → `service` → `cli` → `App` → release, in that order (§4).
  Every class and method signature is listed below, so you can start typing.
- **Deadline:** feature freeze is **Mon 23 Nov**. We're behind the original plan, so §6 gives a compressed 3-day plan.

## 1. What exists and where
```
Group_##_Project/
├── CONTEXT.md                      ← glossary + business rules BR-1..BR-10. READ THIS FIRST
├── .github/pull_request_template.md← every PR fills in "AI provenance"
├── Docs/
│   ├── HANDOVER_Person2.md         ← this file
│   └── design/
│       ├── 01_Brief.md  02_Baseline_Analysis.md  03_Perspectives.md  04_Grill_Log.md
│       ├── 05_Requirements.md      ← FR/NFR, use cases, CLI command contract (§5.4), traceability
│       ├── ARCHITECTURE.md         ← layers, package API, data file formats (§4)
│       ├── adr/ADR-001 … ADR-010
│       └── uml/*.puml              ← use case, 2 class, 3 sequence diagrams
└── Source/                         ← Maven project (open THIS folder in the IDE)
    ├── pom.xml                     ← JUnit 5 + JaCoCo + jar manifest (Main-Class fintrack.App)
    ├── samples/                    ← 2 demo CSVs (one per bank format, includes a bad row + duplicate)
    └── src/main/java/fintrack/
        ├── domain/          ✔ Money, Category, Transaction, TransactionType
        ├── categorisation/  ✔ CategorisationRule, KeywordRule, AmountRangeRule, RuleFactory, Categoriser
        └── budget/          ✔ BudgetTracker, BudgetStatus, BudgetSnapshot, BudgetEvent, BudgetListener, PrintingBudgetListener
```

## 2. Get it running (10 minutes)
1. Copy everything above into our GitHub repo root (if it isn't there yet) and push on a branch `feat/p1-design-foundation`. Open a PR and I'll review it.
2. IntelliJ: **File → Open → `Source/pom.xml` → Open as Project**. Use JDK 17 or newer.
3. Run `mvn verify` (or Maven panel → Lifecycle → verify). Expected: **`Tests run: 76, Failures: 0`, BUILD SUCCESS**.
4. Coverage: open `Source/target/site/jacoco/index.html`.
5. UML: install the **PlantUML Integration** plugin to preview `Docs/design/uml/*.puml`. Export each one as PNG into the same folder; the report needs them.

## 3. Rules you must not break
These are all in `CONTEXT.md`. The ones that affect your code most:

| Rule | What it means for you |
|---|---|
| **BR-1** amount > 0 | The importer turns a negative CSV amount into `EXPENSE` + positive `Money` |
| **BR-2** exact cents | Always `Money.parse(text)`. **Never** `double`. A 3-decimal amount is a bad row, not something to round |
| **BR-4** manual is locked | `setCategory` uses `withManualCategory`; recategorise uses `Categoriser.categorise` (it already respects this) |
| **BR-6** alerts | Just call `budgetTracker.evaluate(month, all)` after every change. It works out when to alert by itself |
| **BR-7** duplicates | Same date + type + amount + description (ignore case) → skip. **You** implement this (repository) |
| **BR-9** bad rows | Skip the row, record `RowError(line, reason)`, keep going |
| **BR-10** atomic save | Save after every successful change; a failed command saves nothing |
| Layering | Only `cli` prints or reads the console. Only `importer`/`storage` touch files. Nothing calls `LocalDate.now()` except `cli` |
| Domain is immutable | After changing a transaction, `repo.replace(newCopy)` |

The domain is yours from now on. If you need to change a P1 class, go ahead, but open a PR and tag me so I can update the diagrams.

## 4. Build order with exact signatures
Package names are fixed (they're in the diagrams). The test IDs give you about 30 tests, which gets the team past the 50-test target together with mine.

### Step A: `fintrack.storage` (≈ 2 h)
```java
public interface TransactionRepository {
    void add(Transaction t);                          // IllegalArgumentException if the id already exists
    void replace(Transaction t);                      // same id; IllegalArgumentException if unknown
    Optional<Transaction> remove(String id);
    Optional<Transaction> findById(String id);
    Transaction findByIdPrefix(String prefix);        // exactly one match, else IllegalArgumentException
                                                      // ("No transaction 3f2a" / "Ambiguous id 3f: 2 matches")
    List<Transaction> findAll();                      // sorted by date, then by order added
    boolean containsDuplicateOf(Transaction t);       // BR-7
}
public final class InMemoryTransactionRepository implements TransactionRepository { /* LinkedHashMap<String, Transaction> */ }

public record AppData(List<Transaction> transactions, List<CategorisationRule> rules, Map<Category, Money> budgets) {}

public final class FileStore {
    public FileStore(Path directory);
    public AppData load() throws IOException;         // missing directory or files → empty AppData (first run)
    public void save(AppData data) throws IOException; // write *.tmp, then Files.move(ATOMIC_MOVE, REPLACE_EXISTING)
}
```
- File formats: `ARCHITECTURE.md` §4. Rules round-trip with `RuleFactory.toSpec(rule)` and
  `RuleFactory.create(spec[0], rest)`; that part is already tested (TC-FAC-05).
- Rebuild a stored transaction with `Transaction.restore(...)` and **not** `create`, which would make a new id.
- Use `CsvParser` from Step B for reading lines, and write a small `CsvParser.formatLine(List<String>)` for quoting.
- **Tests (`@TempDir`):** TC-STO-01 save → load round-trip equals · 02 first run, no files → empty ·
  03 description with comma/quote survives · 04 rule order preserved · 05 duplicate detection ignores case ·
  06 `findByIdPrefix` none/one/ambiguous · 07 `findAll` sorted by date.

### Step B: `fintrack.importer` (≈ 3 h)
```java
public final class CsvParser {
    public static List<String> parseLine(String line);     // RFC 4180: quotes, "" inside quotes, empty fields
    public static String formatLine(List<String> fields);  // quotes only when needed
}
public interface BankCsvFormat {
    String name();
    boolean supports(List<String> header);                 // compare trimmed, ignoring case
    Transaction toTransaction(List<String> row);           // IllegalArgumentException("bad date '...'") for a bad row
}
public final class GenericCsvFormat implements BankCsvFormat      // header: Date,Description,Amount
                                                                  // date yyyy-MM-dd; amount < 0 → EXPENSE, > 0 → INCOME, 0 → bad row
public final class DebitCreditCsvFormat implements BankCsvFormat  // header: Date,Details,Debit,Credit
                                                                  // date dd/MM/yyyy; exactly one of Debit/Credit filled
public record RowError(int lineNumber, String reason) {}
public record ImportResult(String formatName, List<Transaction> transactions, List<RowError> errors) {}
public final class CsvImporter {
    public CsvImporter(List<BankCsvFormat> formats);
    public ImportResult read(Path file) throws IOException; // unknown header → IllegalArgumentException
                                                            // listing the supported headers; blank lines skipped
}
```
- Samples to test with: `Source/samples/nov_generic.csv` (17 data rows: a bad date on line 16, and line 18 duplicates line 4, so 16 parse and 15 import)
  and `nov_debit_credit.csv`.
- **Tests:** TC-IMP-01 generic happy path · 02 debit/credit happy path · 03 quoted comma in description ·
  04 bad date → RowError with the right line number · 05 3-decimal amount → bad row · 06 both/neither debit and credit filled ·
  07 unknown header → exception · 08 empty file / header only · 09 `CsvParser` escaped quotes · 10 1,000-row file < 2 s (NFR-04).

### Step C: `fintrack.service.FinanceService` (≈ 3 h). This is the integration point.
```java
public final class FinanceService {
    public FinanceService(TransactionRepository repo, Categoriser categoriser, BudgetTracker budgets,
                          CsvImporter importer, FileStore store, CommandHistory history);

    public ImportSummary importStatement(Path file) throws IOException;
    public Transaction addTransaction(LocalDate date, TransactionType type, Money amount, String description);
    public Transaction editTransaction(String idPrefix, String field, String value); // date|amount|description|type
    public Transaction deleteTransaction(String idPrefix);
    public Transaction setCategory(String idPrefix, Category category);              // withManualCategory
    public void addRule(CategorisationRule rule, Integer priorityOrNull);
    public CategorisationRule removeRule(int priority);
    public List<CategorisationRule> rules();
    public int recategoriseAll();                                                    // returns how many changed
    public void setBudget(Category category, Money limit);
    public boolean removeBudget(Category category);
    public List<BudgetSnapshot> budgetStatus(YearMonth month);                       // budgets.snapshot(...)
    public List<Transaction> transactions();
    public void addBudgetListener(BudgetListener l);
    public String undo();                                                            // P4 fills CommandHistory
    // P3 adds: MonthlyReport report(YearMonth)  ·  P4 adds: List<Transaction> find(TransactionFilter)
}
public record ImportSummary(String formatName, int imported, int duplicates, List<RowError> errors) {}
```
Every method that changes data follows the same five steps (`ARCHITECTURE.md` §3). Put them in one private helper:
```java
private void afterChange(Set<YearMonth> affectedMonths) {
    for (YearMonth m : affectedMonths) budgets.evaluate(m, repo.findAll()); // alerts fire here
    save();                                                                 // FileStore.save(new AppData(...))
}
```
- **Import order:** read → for each row: skip if `repo.containsDuplicateOf(t)` (also check duplicates *within* the
  file) → `categoriser.categorise(t)` → `repo.add` → `afterChange(months of the new rows)`.
- **Undo hook (agree this with P4 on Sun):** mutations go through `run(UndoableCommand cmd)`, which calls
  `cmd.execute(); history.push(cmd); afterChange(...)`. Until P4 merges, write `run` to just call `execute()` and add a
  trivial `CommandHistory` stub. The interface is `UndoableCommand { void execute(); void undo(); String description(); }`.
- **Tests (`InMemoryTransactionRepository` + `FileStore` in `@TempDir`):** TC-SVC-01 import sample → 15 imported,
  1 duplicate, 1 error · 02 imported rows are auto-categorised · 03 budget alert fires during import (recording listener) ·
  04 manual category survives `recategoriseAll` · 05 failed add saves nothing · 06 data reloads after "restart"
  (new service on the same dir) · 07 ambiguous id prefix gives a clear error.

### Step D: `fintrack.cli` + `fintrack.App` (≈ 3 h)
```java
public final class Tokenizer { public static List<String> split(String line); }  // "a b" → one token
public interface CliCommand { String name(); String usage(); void run(List<String> args) throws Exception; }
public final class CommandLoop {
    public CommandLoop(BufferedReader in, PrintStream out, Map<String, CliCommand> commands);
    public void run();  // prompt "fintrack> ", catch IllegalArgumentException/IOException → print "Error: <msg>"
}
public final class App { public static void main(String[] args); }               // composition root
```
- Commands and syntax: **`05_Requirements.md` §5.4 is the contract.** `help` is generated from each `usage()`.
- `rule add ...` → `RuleFactory.create(type, args...)` (handle `--priority n` first) → `service.addRule`.
- `App.main` wiring:
  ```java
  Path dir = Path.of(argValue(args, "--data", "fintrack-data"));
  FileStore store = new FileStore(dir); AppData data = store.load();
  Categoriser cat = new Categoriser(); data.rules().forEach(cat::addRule);
  BudgetTracker budgets = new BudgetTracker(); data.budgets().forEach(budgets::setBudget);
  budgets.addListener(new PrintingBudgetListener(System.out));
  TransactionRepository repo = new InMemoryTransactionRepository(); data.transactions().forEach(repo::add);
  CsvImporter importer = new CsvImporter(List.of(new GenericCsvFormat(), new DebitCreditCsvFormat()));
  FinanceService service = new FinanceService(repo, cat, budgets, importer, store, new CommandHistory());
  new CommandLoop(new BufferedReader(new InputStreamReader(System.in)), System.out, Commands.all(service)).run();
  ```
- **First run:** if no rules file exists, add starter rules (tesco/sainsbury → Groceries, uber/train → Transport,
  netflix/spotify → Subscriptions, `amount INCOME 1000 5000 Salary`). This makes the demo hit goal G1.
- **Tests:** TC-CLI-01 tokenizer quotes · 02 unknown command → help hint · 03 scripted session via
  `ByteArrayInputStream` (import → report) prints the expected lines · 04 `exit` ends the loop.

### Step E: Release + README (≈ 1 h, Tue 24)
- `mvn package` → `Source/target/FinTrack.jar` → copy it to `Release/FinTrack.jar`.
- `Release/FinTrack.bat`: `@echo off` + `java -jar "%~dp0FinTrack.jar" %*` + `pause`. Also add `Release/fintrack.sh` for Mac users.
- Copy `Source/samples/*.csv` to `Release/samples/`.
- `README.md` (repo root) **must** include: name + version, team members **with roles**, description, requirements (Java 17+),
  install, usage with an example session, and a version history (v0.1 R1 prototype, v0.2 R2, v1.0 final) plus the bugs fixed in each version.

## 5. Interfaces P3 and P4 plug into (so you can stub them)
| Who | They deliver | You provide |
|---|---|---|
| P3 | `report.ReportGenerator.generate(YearMonth, List<Transaction>, List<BudgetSnapshot>) → MonthlyReport`; `ReportFormatter` (text/csv) | `service.report(month)` + `report` and `export` CLI commands |
| P4 | `command.UndoableCommand`, `CommandHistory`, `Add/Delete/SetCategory/ImportCommand`; `TransactionFilter` | the `run(cmd)` hook; `undo` and `list` CLI commands |
| P1 (me) | Diagram updates, review of every PR touching `domain`/`categorisation`/`budget`, report chapters | Tag me on PRs |

## 6. Compressed plan to the freeze
| When | You | Everyone |
|---|---|---|
| **Sat 21 (today)** | Merge my PR. Steps A + B | Create the Issues in §8 and self-assign |
| **Sun 22** | Step C (service) and integrate P3/P4 stubs. Evening: Step D | P3/P4 open their PRs |
| **Mon 23: FREEZE** | Finish CLI, full demo run, fix blockers only | P3 runs JaCoCo; P4 logs bugs found in the demo run |
| Tue 24 | Release jar/bat + README | Bug fixes only (`fix/` branches with a regression test) |
| Wed 25–Thu 26 | Write the Implementation chapter (§7) | Rehearse the demo |
| Fri 27 | Present Implementation + demo | |

## 7. Evidence for the Implementation chapter (20 marks: "clear documentation of AI-generated vs human-refined code")
1. Every PR fills in the **AI provenance** table (template in `.github/`). Reject PRs without it.
2. Keep at least 3 concrete **"AI said X, we changed it to Y because Z"** examples with a code snippet of each.
   Good places to find them:
   - P1's packages were drafted with Claude and then reviewed. The change log is in `Docs/design/AI_Provenance_P1.md`, and that's your first set of entries.
   - CSV parsing: AI tools often split on `,`, which breaks `"Pret A Manger, Station Rd"`. Show your fix and TC-IMP-03.
   - Money: if any tool suggests `double`, show the replacement with `Money` (ADR-003).
3. Chapter outline: 1 Overview and how it maps to requirements (use the §5.5 matrix) · 2 Package walkthrough ·
   3 Key algorithms (import pipeline, duplicate check, atomic save) · 4 AI vs human table (all PRs) ·
   5 Known limitations.

## 8. Issues to create now (Issue → branch → PR)
| # | Title | Owner | Branch |
|---|---|---|---|
| 1 | Domain, categorisation, budget + design docs | P1 | `feat/1-p1-foundation` |
| 2 | Storage: repository + FileStore | P2 | `feat/2-storage` |
| 3 | Importer: CsvParser + 2 bank formats | P2 | `feat/3-importer` |
| 4 | FinanceService facade | P2 | `feat/4-service` |
| 5 | CLI + App + help | P2 | `feat/5-cli` |
| 6 | Monthly report + text/CSV export | P3 | `feat/6-report` |
| 7 | Undo (Command) | P4 | `feat/7-undo` |
| 8 | List/search filter | P4 | `feat/8-filter` |
| 9 | Release jar/bat/README | P2 | `feat/9-release` |

## 9. Definition of done (per PR)
- [ ] Matches the signatures here, or the change is agreed with me and the diagrams are updated
- [ ] Tests with `TC-` ids; `mvn verify` green; coverage of the new package ≥ 80%
- [ ] No `double` for money, no `System.out` outside `cli`, no `LocalDate.now()` outside `cli`
- [ ] AI provenance filled in; reviewed by someone else
- [ ] ActivityLog hours logged

## 10. Open questions (answer by Sun noon, or the default stands)
| Question | Default if nobody objects |
|---|---|
| Data folder location | `./fintrack-data` next to where the jar is run |
| Starter rules on first run? | Yes, the list in §4 Step D |
| Coloured output (ANSI) in the demo? | Only alerts in yellow/red, and only if the Windows terminal supports it; otherwise plain text |

Questions: message me any time. I'm reviewing PRs Sat–Mon.
