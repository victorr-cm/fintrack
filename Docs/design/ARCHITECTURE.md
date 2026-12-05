# Architecture (Step 6, P1 + P2)

## 1. Style
A **layered, single-process console application** (ADR-001, ADR-002). The CLI talks to one
**facade**, `FinanceService`. The facade coordinates the domain modules and the two
infrastructure modules (importer, storage). Dependencies only point downwards.

```
┌──────────────────────────── cli ────────────────────────────┐   presentation   (P2)
│ App (composition root) · CommandLoop · Tokenizer · CliCommand│
└──────────────────────────────┬───────────────────────────────┘
                               ▼
┌────────────────────── service ──────────────────────────────┐   application    (P2)
│ FinanceService (Facade) · ImportSummary                      │
└──┬─────────┬──────────┬──────────┬──────────┬──────────┬────┘
   ▼         ▼          ▼          ▼          ▼          ▼
 command  categorisation budget   report    importer   storage
 (P4)     (P1 ✔)       (P1 ✔)    (P3)      (P2)       (P2)
   └─────────┴──────────┴──────────┴──────────┴──────────┘
                               ▼
                        domain (P1 ✔ → P2)
        Money · Category · Transaction · TransactionType
```

## 2. Package responsibilities and public API
| Package | Responsibility | Key types | Status |
|---|---|---|---|
| `domain` | Value objects + invariants (BR-1, 2, 8) | `Money`, `Category`, `Transaction`, `TransactionType` | ✔ |
| `categorisation` | Rules + engine (BR-3, 4) | `CategorisationRule`, `KeywordRule`, `AmountRangeRule`, `RuleFactory`, `Categoriser` | ✔ |
| `budget` | Limits, status, alerts (BR-5, 6) | `BudgetTracker`, `BudgetStatus`, `BudgetSnapshot`, `BudgetEvent`, `BudgetListener`, `PrintingBudgetListener` | ✔ |
| `importer` | CSV → `Transaction` (BR-9); `CsvParser` is also the shared CSV line reader/writer used by `storage` and `report` | `CsvParser`, `BankCsvFormat`, `GenericCsvFormat`, `DebitCreditCsvFormat`, `CsvImporter`, `ImportResult`, `RowError` | ✔ |
| `storage` | Persistence (BR-10), report export | `TransactionRepository`, `InMemoryTransactionRepository`, `FileStore`, `AppData`, `ReportFile` | ✔ |
| `service` | Use-case coordination, duplicates (BR-7) | `FinanceService`, `ImportSummary` | ✔ |
| `cli` | Parse input, print output | `App`, `CommandLoop`, `Tokenizer`, `CliCommand`, `Commands`, `Confirm` | ✔ |
| `report` | Monthly totals + formats | `ReportGenerator`, `MonthlyReport`, `CategoryTotal`, `ReportFormatter`, `TextReportFormatter`, `CsvReportFormatter` | ✔ |
| `command` | Undo, list filter | `UndoableCommand`, `CommandHistory`, `TransactionFilter` (the commands are small internal classes of `FinanceService`) | ✔ |

Exact signatures for P2's packages are in `Docs/HANDOVER_Person2.md` §4.

## 3. Runtime flow of a changing command
Every command that changes data follows the same path inside `FinanceService`:
1. validate input (domain constructors throw `IllegalArgumentException`),
2. categorise any new or changed transactions,
3. execute it as an `UndoableCommand`,
4. update the remembered budget status for each affected month,
5. `fileStore.save(...)`; if saving fails, the command and remembered statuses are undone in memory,
6. push it to `CommandHistory`, then publish the prepared budget alerts.
A failed command changes nothing in memory or on disk, and no alert is printed for a change that was not kept (BR-10).
`undo` uses the same save-or-revert step, then evaluates the same months. (Updated 2026-11-23: saving now comes before the alerts; see `Docs/design/AI_Provenance_P2.md`, decision F1.) Sequence diagrams: `uml/seq_import.png`,
`uml/seq_add_rule_recategorise.png`, `uml/seq_set_budget_alert.png`.

## 4. Data files (`./fintrack-data/`, override with `--data <dir>`)
| File | Columns (header row included) |
|---|---|
| `transactions.csv` | `id,date,type,amount,description,category,manual` |
| `rules.csv` | `type,arg1,…,category`, one rule per line in priority order (from `RuleFactory.toSpec`) |
| `budgets.csv` | `category,limit,statuses`; `statuses` records evaluated `month:status` pairs. The loader also accepts the legacy `category,limit` header. |

Values containing `,` `"` or a newline are quoted, with `"` escaped as `""`. Writes go to `*.tmp` and then
`Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)`.

## 5. Design patterns (summary; justification in the final report, §3.5)
| Pattern | Where | Change it makes cheap |
|---|---|---|
| Chain of Responsibility (+ Template Method) | `CategorisationRule.apply` | New rule type without touching the engine |
| Factory (static factory method) | `RuleFactory` | One place that turns text (CLI, file) into rules |
| Observer | `BudgetTracker` → `BudgetListener` | New alert channel (e.g. file log) without changing budgets |
| Adapter | `BankCsvFormat` implementations | New bank format = one class |
| Strategy | `ReportFormatter` | New export format = one class |
| Command | `UndoableCommand`, `CommandHistory` | Undo for any new operation |
| Facade | `FinanceService` | CLI (or a future GUI) knows one class |
| Repository | `TransactionRepository` | Swap file storage for a DB; in-memory for tests |
| Value Object / Immutability | `Money`, `Category`, `Transaction` | Safe sharing, trivial undo |

Not used on purpose: **Singleton**. Global state makes tests depend on each other. `App` builds
one instance of each service and passes it in (constructor dependency injection).

## 6. ADR index
| ADR | Decision | Status |
|---|---|---|
| [001](adr/ADR-001-console-application.md) | Console app, Java 17 | Accepted |
| [002](adr/ADR-002-layered-architecture-facade.md) | Layers + `FinanceService` facade | Accepted |
| [003](adr/ADR-003-money-as-cents.md) | Money as `long` cents | Accepted |
| [004](adr/ADR-004-rules-chain-and-factory.md) | Rules: Chain of Responsibility + Factory | Accepted |
| [005](adr/ADR-005-budget-alerts-observer.md) | Budget alerts: Observer, escalation-only | Accepted |
| [006](adr/ADR-006-bank-formats-adapter.md) | Bank formats: Adapter + header detection | Accepted |
| [007](adr/ADR-007-csv-file-storage.md) | Local CSV storage, auto-save, atomic write | Accepted |
| [008](adr/ADR-008-undo-command.md) | Undo with Command pattern | Accepted |
| [009](adr/ADR-009-build-maven-junit-jacoco.md) | Maven + JUnit 5 + JaCoCo, no runtime deps | Accepted |
| [010](adr/ADR-010-immutable-domain.md) | Immutable domain objects | Accepted |

## 7. UML diagrams
Sources are in `uml/*.puml`, rendered to PNG next to them.

### Use case diagram
![Use case diagram](uml/use_case.png)

### Full system class diagram
![Class overview](uml/class_overview.png)

### Core packages class diagram (domain, categorisation, budget)
![Core class diagram](uml/class_core.png)

### Sequence: UC-01 Import bank statement
![Import sequence](uml/seq_import.png)

### Sequence: UC-03 Add rule and recategorise
![Rule sequence](uml/seq_add_rule_recategorise.png)

### Sequence: UC-06 Expense crosses a budget threshold
![Budget alert sequence](uml/seq_set_budget_alert.png)
