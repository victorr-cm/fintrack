# 01 · Project Brief: FinTrack

**Owner:** Person 1 (Requirements & Design) · **Status:** Agreed · **Version:** 1.0

## Problem
Students and young professionals often can't say where their money went last month. Their bank
app shows a long list of transactions with little structure. Spreadsheets work, but categorising
100+ rows a month by hand is slow, so most people give up after a few weeks. Overspending is
only noticed after it has already happened.

## Product
**FinTrack** is a Java command-line application that:
1. **imports** bank statements (CSV) and manual entries,
2. **categorises** transactions automatically using rules the user defines,
3. **tracks monthly budgets** per category and **warns before** the user overspends,
4. produces a **monthly report** that can be exported.

All data stays on the user's computer. No accounts, no network.

## Target user
"Sam", a university student who pays rent, groceries, transport and subscriptions from one
bank account, has a monthly allowance or part-time income, and wants to save a fixed amount each month.

## Goals (measurable)
| # | Goal | Measure |
|---|---|---|
| G1 | Turn a raw statement into a categorised month | ≥ 80% of a typical month's transactions categorised automatically once 10 rules exist |
| G2 | Warn *before* overspending | Alert raised the moment a category reaches 80% of its budget |
| G3 | Fast | Import of 1,000 rows < 2 s |
| G4 | Trustworthy numbers | Money is exact to the cent (no floating point), shown by tests |
| G5 | Quality for the course | > 50 JUnit tests, ≥ 80% line coverage, > 10 bugs tracked |

## Scope
**In:** CSV import (2 bank formats), manual add/edit/delete, keyword and amount rules, manual
re-categorisation, monthly budgets + alerts, monthly report, export to text/CSV, auto-save, undo, search.

**Out (stated so nobody builds it):** GUI, online bank connections, multiple currencies,
multiple users or log-in, investments, recurring-payment forecasting, mobile app.

## Constraints
- Java 17+, JUnit 5, JaCoCo; delivered as a runnable `.jar` plus a `.bat` file.
- Team of 5; feature freeze **Mon 23 Nov**, presentation **Fri 27 Nov**.
- Deliverable structure fixed by the course: `Docs/`, `Release/`, `Source/`, `README.md`, `ActivityLog.xlsx`.
- Must document which code was AI-generated and which was human-refined.

## Success = A+ against the marking scheme
| Marking item | How FinTrack hits "Excellent" |
|---|---|
| Summary & Requirements (10) | This brief + numbered FR/NFR with acceptance criteria (`05_Requirements.md`) |
| Analysis & Design (20) | Use-case, class and 3 sequence diagrams, 7 patterns each justified, 10 ADRs |
| Implementation (20) | All "Must" requirements done; AI vs human provenance log from PRs |
| Test cases (20) | > 50 tests traced to requirement IDs; boundary + MC/DC; coverage report |
| Bug report (10) | > 10 GitHub Issues, each with a regression test |
