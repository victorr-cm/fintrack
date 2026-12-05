# NFR-07 hallway test: protocol and result sheet

**Requirement (NFR-07, Usability):** a new user can import a statement and see a report in **under 5 minutes**
using `help` only. Verified by a hallway test with **one person outside the team** (issue #48).

## 1. Preparation (team member, 2 minutes)
- A laptop with Java 17 or later and a **fresh copy** of the `Release/` folder (no `fintrack-data/` inside).
- A terminal open **inside** `Release/`. Do not run any FinTrack command beforehand.
- A stopwatch. This sheet, to write on.
- The tester must not be a team member and must not have seen FinTrack before.

## 2. What to say to the tester (read exactly this, then stay silent)
> "This folder contains a personal finance program. Please start it, load the bank statement in the `samples`
> folder called `nov_generic.csv`, and show me the report for that month. You may only use the program's
> `help` command; I can't answer questions. Think aloud while you work. Start it with `sh fintrack.sh`
> (Windows: double-click `FinTrack.bat`)."

Start the stopwatch when you finish speaking. **Stop it** when the screen shows the report with
`Income 1820.00`, `Expenses 894.52`, `Net 925.48`. Stop the test at 10 minutes if they are still stuck.

## 3. Do not help
Do not point, hint or answer. If the tester asks a question, say "please use what the program tells you", and
write the question down: it is a finding.

## 4. Result sheet (fill in during the test)
| Field | Result |
|---|---|
| Date and place | |
| Tester (first name or initials only; not a team member) | |
| Tester background (e.g. 2nd-year business student, uses Excel) | |
| OS and Java version | |
| Time to the correct November report (mm:ss) | |
| NFR-07 met (< 5:00)? | yes / no |
| Commands typed, in order (copy from the screen) | |
| Where they got stuck, and for how long | |
| Questions they asked / what they said aloud | |
| Errors seen (copy the exact text) | |

**After the test:** log every real problem as a GitHub issue with the bug-report template, add the result
to the Test Report (section 5.1.1), and close #48 with a link to the result.

## 5. Preparation already done: simulated walkthrough (5 Dec 2026)
This is **not** the hallway test and is not evidence for NFR-07: it was done by a team member (P1, with an AI
assistant) acting as a first-time user, to remove problems before a real tester sees the program.

- Starting point: fresh `Release/` folder of 1.0.2, only `help`.
- Shortest path found: `help` → `import samples/nov_generic.csv` → `report` (4 commands including `exit`).
- Finding: `report` without a month showed an **all-zero report for the current month** (December), so a new
  user could think the import had failed. Logged as **#75** and fixed in 1.0.3 (PR #76, TC-BUG-32): the report
  now ends with `No transactions in 2026-12. Your latest month with transactions is 2026-11: try report 2026-11`.
- Minor observation (no change): typing `import nov_generic.csv` without `samples/` gives
  `Error: File not found: nov_generic.csv`; the `help` example shows the right path.
- Re-run on 1.0.3: `help` → `import samples/nov_generic.csv` → `report` → `report 2026-11` reaches the correct
  report.
