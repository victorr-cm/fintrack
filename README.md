# FinTrack: Personal Finance Tracker

**Version 1.0.4** · CS3383 AI for Software Engineering, City University of Hong Kong (CityU), Group Project,
Semester A 2026/27

> **About this repository.** This is a portfolio copy of the original team repository, which stays private. The
> full commit history and all branches are kept, so every member's contribution is still visible. Teammates appear
> by role (P1, P3, P4) instead of by name, and personal data was removed from the whole history. The course
> deliverables that contain personal information (activity log, final report, presentation) are not included.
> Issue and pull-request numbers (`#N`) in commit messages and below refer to the original repository.

## Description

FinTrack is a Java 17 command-line application for students and young professionals who want to know where their
money goes without sharing bank log-ins with anyone.

- **Import bank statements (CSV).** Two bank layouts are detected automatically from the header. Duplicates are
  skipped, and bad rows are reported with their line number.
- **Automatic categorisation.** Keyword and amount rules are applied in priority order. A category you set by hand
  is never overwritten.
- **Monthly budgets with early alerts.** You are warned at 80% of a budget and again when it is exceeded, once per
  change in status.
- **Monthly report.** Income, expenses, net, totals per category and budget status, shown on screen or exported as
  text or CSV (opens in Excel).
- **Safe by design.** Amounts are exact to the cent, data is saved after every change with an atomic write, and the
  last changes can be undone.

All data stays in three CSV files on your computer. There is no network access.

## Team

Built by a team of four.

| Member | Role |
|---|---|
| P1 | Requirements & Design (requirements, UML, ADRs; domain, categorisation, budget) |
| Victor Carilla ([victorr-cm](https://github.com/victorr-cm)) | Implementation (importer, storage, service, CLI, report, undo, filters, release) |
| P3 | Testing (test strategy, coverage, Test Report) |
| P4 | Plan, Bugs & Presentation (project plan, bug report, slides) |

## Requirements

- **To run:** Java 17 or later (for example [Eclipse Temurin](https://adoptium.net)). Check with `java -version`.
- **To build from source (optional):** Maven 3.9 or later.

## Installation

1. Copy the `Release/` folder anywhere on your computer. It contains `FinTrack.jar`, the launchers
   `FinTrack.bat` (Windows) and `fintrack.sh` (macOS / Linux), and two sample statements in `samples/`.
2. Start FinTrack:
   - **Windows:** double-click `FinTrack.bat`, or in a terminal inside `Release/` run `.\FinTrack.bat`.
   - **macOS / Linux:** in a terminal inside `Release/` run `sh fintrack.sh`.
   - **Any system:** `java -jar FinTrack.jar` from inside `Release/`.
3. On the first run, FinTrack creates `fintrack-data/` next to the jar and adds 7 starter rules (Tesco and
   Sainsbury's → Groceries, Uber and train → Transport, Netflix and Spotify → Subscriptions, income of 1000-5000 →
   Salary). To keep the data somewhere else, start it with `--data <folder>`.

## Usage

Type `help` to see every command with an example, or `help <command>` (e.g. `help import`) for one command. The main ones:

| Command | What it does |
|---|---|
| `import <file.csv>` | Import a bank statement |
| `add <yyyy-mm-dd> <income\|expense> <amount> <description>` | Add a transaction by hand |
| `list [month <yyyy-mm>] [category <name>] [search <text>]` | List transactions, newest first |
| `categorise <id> <category>` | Set a category by hand (rules will not change it) |
| `edit <id> <date\|amount\|description\|type> <value>` / `delete <id>` | Change or remove a transaction |
| `rule add keyword <text> <category>` / `rule list` / `recategorise` | Manage categorisation rules |
| `budget set <category> <amount>` / `budget list [<yyyy-mm>]` | Monthly budgets |
| `report [<yyyy-mm>]` / `export <yyyy-mm> <file> [text\|csv]` | Monthly report |
| `undo` / `exit` | Undo the last change / quit |

`<id>` is any unique start of the id shown by `list`. Put text with spaces in double quotes, for example
`rule add keyword "pret a manger" "Eating Out"`.

### Example session

```
FinTrack 1.0.4 - data in fintrack-data. Type 'help' for commands.
First run: added 7 starter rules (see 'rule list').
fintrack> budget set Groceries 180
Budget for Groceries set to 180.00 per month
fintrack> import samples/nov_generic.csv
[WARNING] Groceries (2026-11): 83% of 180.00 used (30.60 left)
Imported 15 transactions (Generic format), skipped 1 duplicate, 1 bad row:
  line 16: bad date 'not-a-date'
fintrack> budget list 2026-11
Budgets for 2026-11:
Groceries      limit 180.00  spent 149.40  left 30.60  83%  WARNING
fintrack> report 2026-11
Report 2026-11
Income        1820.00
Expenses       894.52
Net            925.48
...
fintrack> export 2026-11 november.csv csv
Report for 2026-11 exported to november.csv
fintrack> exit
Bye.
```

## Building from source

```
cd Source
mvn verify      # compile and run all 321 tests; coverage report in target/site/jacoco/index.html
mvn package     # builds target/FinTrack.jar
```

## Documentation

- Business rules and glossary: [CONTEXT.md](CONTEXT.md)
- Requirements, architecture, ADRs and UML: [Docs/design/](Docs/design/)
- AI-generated vs human-refined work: [Docs/design/AI_Provenance_P1.md](Docs/design/AI_Provenance_P1.md) (requirements, design,
  domain, categorisation, budget) and [Docs/design/AI_Provenance_P2.md](Docs/design/AI_Provenance_P2.md) (implementation)
- Usability (NFR-07): hallway-test protocol, result sheet and the simulated usability evaluation: [Docs/NFR-07_Hallway_Test.md](Docs/NFR-07_Hallway_Test.md)

## Version history

Versions 0.x were internal milestones on `main`, identified by their pull requests. 1.0.0 is the first release.

| Version | Date | Changes | Bugs fixed |
|---|---|---|---|
| 1.0.4 | 2026-12-05 | `help <command>` shows the help of one command; found in a simulated usability evaluation (see `Docs/NFR-07_Hallway_Test.md`); 321 tests, 0 failures | #78 `help import` gave a usage error (a regression from the fix for #67) |
| 1.0.3 | 2026-12-05 | Usability fix found in a first-time-user walkthrough (preparation for the NFR-07 hallway test); 320 tests, 0 failures | #75 a report for a month without data gave no hint where the data was (it now names the latest month with transactions) |
| 1.0.2 | 2026-12-05 | Bug-fix release after a final break-it test of 1.0.1; design documents and UML synchronised with the code; 318 tests, 0 failures | #67 commands without arguments ignored extra words (`recategorise extra` changed data); #68 `--data` pointing to a file gave an unclear error; #69 undo messages showed the internal 36-character id and "1 transactions" |
| 1.0.1 | 2026-12-05 | Bug-fix release: rebuilt `Release/FinTrack.jar` with every fix merged after 1.0.0; 312 tests, 0 failures | #51 `categorise <id> Uncategorised` locked a transaction as manual; #55 a category or text equal to a filter keyword (`month`, `category`, `search`) could not be listed; #57 deleting every rule was undone by a restart; #58 undoing a budget removal changed the budget order; #59 a restart repeated a WARNING for the same budget status |
| 1.0.0 | 2026-11-23 | First release: `Release/` folder with jar, launchers and samples; design documents updated to the as-built system (#31) | #19 export could overwrite the data file (major); #20 very large amounts overflowed; #21 other spellings of a category were displayed (BR-8); #22 budget percentage showed 100% when exceeded; #23 unclear error when importing a folder; #27 flaky test |
| 0.3.0 | 2026-11-23 | Monthly report and text/CSV export (#16), undo (#17), list filters (#18) | Problems found in code review were fixed before merging (see the provenance log) |
| 0.2.0 | 2026-11-21 | Importer (#12), storage (#13), FinanceService (#14), CLI and App (#15): first runnable version | Problems found in code review were fixed before merging (see the provenance log) |
| 0.1.0 | 2026-11-21 | Requirements, design, UML, ADRs; domain, categorisation and budget with tests (#10) | — |
