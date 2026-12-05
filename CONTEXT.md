# CONTEXT.md: FinTrack shared context

> Read this first, whether you are a team member or an AI assistant. It defines the words we use,
> the rules the code must follow, and who owns what. If code and this file disagree, raise an
> Issue. Do not silently change either.

## 1. What FinTrack is
A Java 17 command-line personal finance tracker: import bank CSVs, auto-categorise with
user rules, monthly budgets with early alerts, monthly reports. Local files only.
Seven starter rules are created only when no data files exist; an intentionally empty saved rule
list stays empty after restart.
Full brief: `Docs/design/01_Brief.md`.

## 2. Glossary (use these exact words in code, docs and UI)
| Term | Meaning | Code |
|---|---|---|
| **Transaction** | One money movement on a date, with a description, positive amount and type | `domain.Transaction` |
| **Type** | `INCOME` or `EXPENSE`; the direction of money | `domain.TransactionType` |
| **Money** | Exact amount in cents | `domain.Money` |
| **Category** | Label such as "Groceries"; case-insensitive; "Uncategorised" is reserved | `domain.Category` |
| **Rule** | Condition → category. Types: `keyword`, `amount` | `categorisation.CategorisationRule` |
| **Priority** | A rule's position in the list; 0 is tried first | `Categoriser.addRule(int, …)` |
| **Manual category** | Category chosen by the user; locked against rules | `Transaction.withManualCategory` |
| **Budget** | Monthly spending limit for one category | `BudgetTracker.setBudget` |
| **Status** | `OK` / `WARNING` / `EXCEEDED` for a budget in a month | `budget.BudgetStatus` |
| **Alert** | Notification that a status got worse | `budget.BudgetEvent` |
| **Bank format** | Layout of one bank's CSV (columns, signs) | `importer.BankCsvFormat` (P2) |
| **Statement** | A CSV file exported from a bank | input to `CsvImporter` (P2) |
| **Report** | Totals for one month | `report.MonthlyReport` (P3) |

Spelling: British (`categorise`, `Uncategorised`) everywhere.

## 3. Business rules (the code must enforce these)
- **BR-1** A transaction's amount is > 0. Direction comes only from its type.
- **BR-2** Money is exact cents. Inputs with more than 2 decimals are rejected, never rounded.
- **BR-3** Rules are tried in priority order; the first match wins; no match → `Uncategorised`.
- **BR-4** Rules never overwrite a manual category.
- **BR-5** A budget covers one calendar month and counts only `EXPENSE` transactions of that
  category. `OK` < 80% ≤ `WARNING` ≤ 100% < `EXCEEDED`.
- **BR-6** Alerts fire only when the status of a category in a month gets worse than its last evaluated
  status (one alert per escalation, OK → WARNING → EXCEEDED); an improvement is silent, and a later rise
  alerts again. The last evaluated status is saved, so a restart does not repeat the same alert. Changing or removing a
  budget resets its alert state.
- **BR-7** On import, a row equal to an existing transaction on date, type, amount and
  description (ignoring case) is a duplicate and is skipped.
- **BR-8** Category names are trimmed and compared ignoring case; the first spelling is displayed.
- **BR-9** A bad CSV row is skipped and reported with its line number; the rest is imported.
- **BR-10** Data is saved after every successful change. A failed command restores the prior state
  and publishes no alert.

## 4. Architecture in one picture
```
cli  ──►  service (FinanceService facade)  ──►  domain · categorisation · budget · report · command
                    │
                    └──►  importer (Adapter)   storage (Repository)
```
Dependencies point **right/down only**. `domain` depends on nothing. Only `cli` touches
`System.in/out`. Only `importer` and `storage` touch files. Details: `Docs/design/ARCHITECTURE.md`.

## 5. Ownership
| Package | Owner | Status |
|---|---|---|
| `domain` | P1 wrote it, P2 owns it from now on | Done, tested |
| `categorisation` | P1 | Done, tested |
| `budget` | P1 | Done, tested |
| `importer`, `storage`, `service`, `cli`, `App` | P2 | Done, tested |
| `report` (+ export) | P3 (implemented by P2, #6) | Done, tested |
| `command` (undo) + search/filter | P4 (implemented by P2, #7, #8) | Done, tested |

## 6. Conventions
- Java 17, Maven, JUnit 5. No runtime dependencies.
- Domain objects are immutable; "changes" return a copy (`withAutoCategory`).
- Invalid input → `IllegalArgumentException` with a message the CLI can show as-is.
- Undo restores the prior user-visible state, including budget order.
- No `System.out` outside `cli` (except `PrintingBudgetListener`, which takes a `PrintStream`).
- Never call `LocalDate.now()` in core code; pass the date or month in.
- Test names: `@DisplayName("TC-<AREA>-<NN> what it checks")`. Areas in `05_Requirements.md`.
- Workflow: Issue → branch `feat/<issue>-name` or `fix/<issue>-name` → PR → review by someone else.
- Every PR has an **AI provenance** section (see `Docs/HANDOVER_Person2.md` §7).
