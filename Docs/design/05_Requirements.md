# 05 · Requirements Specification

Priority uses MoSCoW: **M**ust, **S**hould, **C**ould. Every requirement has an owner and
acceptance criteria (AC) that become test cases.

## 5.1 Functional requirements
| ID | Requirement | Pri | Owner | Acceptance criteria |
|---|---|---|---|---|
| FR-01 | Import a bank statement CSV; detect its format from the header row | M | P2 | Both supported formats import correctly; unknown header → clear error, nothing imported |
| FR-02 | Show an import summary; skip duplicates and bad rows | M | P2 | Summary shows imported / duplicate / skipped counts; each skipped row lists line number + reason (BR-7, BR-9) |
| FR-03 | Add, edit and delete a transaction manually | M | P2 | Invalid date, amount ≤ 0 or > 2 decimals is rejected with a message (BR-1, BR-2) |
| FR-04 | Create, list and remove categorisation rules (keyword, amount range) with a priority | M | **P1 ✔** | Rule inserted at any priority; list shows priority and description; bad arguments rejected |
| FR-05 | Auto-categorise on import and on demand (`recategorise`) | M | **P1 ✔** | First matching rule wins (BR-3); manual categories untouched (BR-4) |
| FR-06 | Set a transaction's category by hand | M | P2 | Transaction becomes manual and keeps that category on later recategorise |
| FR-07 | Set, change, remove and list monthly budgets per category | M | **P1 ✔** | Limit must be > 0; list shows spent, remaining, % and status |
| FR-08 | Alert when a budget reaches 80% and when it is exceeded | M | **P1 ✔** | Exactly at 80.00% → WARNING; > 100% → EXCEEDED; alerts once per escalation (BR-5, BR-6) |
| FR-09 | Monthly report: total income, expenses, net, per-category totals, budget status | M | P3 | Totals equal the sum of the month's transactions to the cent |
| FR-10 | Export a monthly report as text or CSV | S | P3 | File opens in Excel; re-running overwrites only after the user confirms |
| FR-11 | Save all data automatically and load it at start-up | M | P2 | Restarting the app shows identical transactions, rules and budgets (BR-10) |
| FR-12 | List and search transactions by month, category and text | S | P4 | Filters combine with AND; no result → "No transactions found" |
| FR-13 | Undo the last change (add, delete, categorise, import) | C | P4 | `undo` restores the previous state; repeated `undo` walks back; nothing to undo → message |
| FR-14 | `help` lists every command with an example | M | P2 | Every command in §5.4 appears |

## 5.2 Non-functional requirements
| ID | Category | Requirement | Verified by |
|---|---|---|---|
| NFR-01 | Portability | Runs with `java -jar FinTrack.jar` on Java 17+ (Windows/macOS/Linux); `.bat` provided | Manual test on 2 OSes |
| NFR-02 | Privacy | No network access; all data in local files | Code review (no `java.net`) |
| NFR-03 | Accuracy | Money exact to the cent; no `float`/`double` for money | TC-MON-04, code review |
| NFR-04 | Performance | Import 1,000 rows in < 2 s | System test with generated file |
| NFR-05 | Robustness | No input crashes the app; errors shown as one line explaining what to do | Negative tests; Bug report |
| NFR-06 | Testability | ≥ 80% line coverage overall; > 50 tests | JaCoCo report |
| NFR-07 | Usability | A new user can import and see a report in < 5 min using `help` only | Hallway test with 1 non-team user |
| NFR-08 | Maintainability | New bank format or rule type = 1 new class + 1 line registration | ADR-004, ADR-006 |

## 5.3 Use cases
Diagram: `uml/use_case.png`. Actor: **User**. *File system* is a secondary actor for import/export.

### UC-01 Import bank statement
- **Pre:** App running; CSV file exists.
- **Main flow:** 1. User enters `import <file>`. 2. System reads the header and picks a bank format.
  3. System converts each row to a transaction. 4. System skips duplicates. 5. System
  auto-categorises new transactions (UC-03 rules). 6. System saves. 7. System shows the summary.
  8. System re-evaluates budgets for the affected months; *extension point:* **UC-06 Receive alert**.
- **Alternatives:** 2a. Unknown header → error, nothing imported. 3a. Bad row → skipped, reported.
  1a. File missing → error.
- **Post:** New transactions stored and categorised.

### UC-02 Manage transactions (add / edit / delete / categorise manually)
- **Main flow (add):** 1. `add 2026-11-03 expense 12.50 Tesco Express`. 2. System validates.
  3. System auto-categorises, saves, shows the new id. 4. Budgets re-evaluated → UC-06.
- **Alternatives:** 2a. Invalid date/amount → error, nothing saved.
- **Categorise manually:** `categorise <id> Gifts` → transaction locked to "Gifts" (BR-4).

### UC-03 Manage categorisation rules
- **Main flow:** 1. `rule add keyword tesco Groceries`. 2. System builds the rule (RuleFactory),
  inserts it at the bottom (or `--priority n`), saves. 3. User runs `recategorise`. 4. System
  re-applies rules to all non-manual transactions and shows how many changed.
- **Alternatives:** 2a. Unknown rule type or wrong argument count → error with usage.

### UC-04 Manage budgets
- **Main flow:** 1. `budget set Groceries 200`. 2. System validates (> 0), saves, evaluates the
  current month → UC-06. 3. `budget list 2026-11` shows limit, spent, remaining, %, status.

### UC-05 View monthly report
- **Main flow:** 1. `report 2026-11`. 2. System shows income, expenses, net, per-category totals
  and budget status. *Extension point:* **UC-07 Export report**.

### UC-06 Receive budget alert («extend» of UC-01, UC-02 and UC-04)
- **Trigger:** A change makes a category's status worse.
- **Main flow:** System prints e.g. `[WARNING] Groceries (2026-11): 85% of 200.00 used (30.00 left)`.

### UC-07 Export report
- `export 2026-11 report.csv csv`. File system writes the file; system confirms the path.

### UC-08 Undo last change
- `undo` → system reverses the last change and saves; nothing to undo → message.

### UC-09 Search transactions
- `list month 2026-11 category Groceries search tesco` → matching rows, newest first.

## 5.4 Command reference (CLI contract)
```
import <file.csv>
add <yyyy-mm-dd> <income|expense> <amount> <description...>
edit <id> <field> <value>            field = date | amount | description | type
delete <id>
categorise <id> <category>
list [month <yyyy-mm>] [category <name>] [search <text>]
rule add keyword <text> <category> [--priority <n>]
rule add amount <income|expense> <min> <max> <category> [--priority <n>]
rule list | rule remove <n> | recategorise
budget set <category> <amount> | budget remove <category> | budget list [<yyyy-mm>]
report [<yyyy-mm>] | export <yyyy-mm> <file> [text|csv]
undo | help [<command>] | exit
```
Arguments with spaces use double quotes: `rule add keyword "pret a manger" "Eating Out"`.
`<id>` may be any unique prefix of the id (the list shows the first 8 characters).

## 5.5 Traceability matrix (requirement → design → tests)
| Req | Design element | Tests |
|---|---|---|
| BR-1, BR-2, NFR-03 | `Money`, `Transaction` | TC-MON-01…11, TC-TXN-01…05, TC-BUG-20 |
| BR-8 | `Category` | TC-CAT-01…03, TC-BUG-21 |
| FR-04 | `CategorisationRule`, `KeywordRule`, `AmountRangeRule`, `RuleFactory` | TC-RUL-01…07, TC-FAC-01…05 |
| FR-05, BR-3, BR-4 | `Categoriser` | TC-CTG-01…09, TC-SVC-02, 04, TC-BUG-24 |
| FR-07 | `BudgetTracker` | TC-BTR-01, 07, 08, 09, TC-SVC-10 |
| FR-08, BR-5, BR-6 | `BudgetStatus`, `BudgetTracker`, `BudgetListener` | TC-BST-01…04, TC-BTR-02…06, 10, TC-SVC-03, TC-BUG-22, TC-BUG-28 |
| FR-01, FR-02, BR-7, BR-9 | `CsvImporter`, `BankCsvFormat`, `TransactionRepository` | TC-IMP-01…17, TC-STO-05, TC-SVC-01, TC-BUG-23 |
| FR-03, FR-06, FR-11, FR-14 | `FinanceService`, `FileStore`, `cli` | TC-SVC-01…13, TC-STO-01…14, TC-CLI-01…14 (no TC-CLI-10), TC-BUG-26, 29, 30, 33 |
| FR-09, FR-10 | `ReportGenerator`, `ReportFormatter` | TC-REP-01…07, TC-SVC-13, TC-CLI-13, TC-BUG-19, 32 |
| FR-12, FR-13 | `TransactionFilter`, `CommandHistory` | TC-FLT-01…07, TC-UND-01…08, TC-CLI-14, TC-BUG-25, 27, 31 |
| G1, NFR-04 | `Categoriser` with starter rules; `CsvImporter` | TC-G1-01, 02; TC-IMP-10 |

**Count at release 1.0.4:** 321 tests (192 test methods, 150 TC ids), all passing; 96.8% line, 90.1% branch coverage (JaCoCo).
