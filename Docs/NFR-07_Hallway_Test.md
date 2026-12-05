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

## 5. Simulated usability evaluation (5 Dec 2026)
> **This was simulated.** No person outside the team took part. P1, with an AI assistant, played three
> first-time users and typed their commands into the **real** application (fresh `Release/` folder, only
> `help` and the program's own messages). Times are **estimates** (about 20-40 s per command to read, think
> and type), not measurements. It is preparation for the hallway test above and **does not verify NFR-07**;
> issue #48 stays open until a real non-team user has done the test.

### 5.1 Personas and sessions
| Persona (simulated) | Commands typed, in order | Errors met | Estimated time | Reached the correct report? |
|---|---|---|---|---|
| A. Student who uses spreadsheets; follows the `help` examples | `help` → `import samples/nov_generic.csv` → `report` → `report 2026-11` | none (on 1.0.2 the empty `report` looked like a failed import: #75) | about 2 min | yes |
| B. Non-technical user; types in plain words | `open my bank file` → `help` → `import nov_generic.csv` → `import samples/nov_generic.csv` → `report november` → `report 2026-11` | 3, each a one-line message that said what to do next | about 3-4 min | yes |
| C. Experienced command-line user; asks for help per command | `help import` → `--help` → `import "samples/nov_generic.csv"` → `import samples/nov_generic.csv` (duplicates reported) → `list month 2026-11 category Groceries` → `report 2026-11` | 2: on 1.0.3 `help import` gave `Error: Usage: help` (#78); `--help` gave the hint to type `help` | about 2-3 min | yes |

All three simulated users reached `Income 1820.00 / Expenses 894.52 / Net 925.48` within the estimated
5 minutes.

### 5.2 Findings
| # | Finding | Action |
|---|---|---|
| 1 | After importing November, `report` (no month) showed an all-zero report for the current month | Bug **#75**, fixed in 1.0.3 (PR #76, TC-BUG-32): the report names the latest month with data |
| 2 | `help import` gave `Error: Usage: help` (a regression from the #67 fix) | Bug **#78**, fixed in 1.0.4 (PR #79, TC-BUG-33): `help <command>` shows that command |
| 3 | `import nov_generic.csv` (without `samples/`) gives `Error: File not found: nov_generic.csv` | No change: the `help` example shows the correct path and persona B recovered in one step |
| 4 | `report november` gives `Error: bad month 'november' (use yyyy-mm)` | No change: the message gives the format and persona B recovered in one step |

### 5.3 Heuristic check of the interface (Nielsen's 10 heuristics, simulated reviewer)
| Heuristic | Observation |
|---|---|
| Visibility of system status | Import summary with counts and bad lines; alerts printed when a budget status gets worse |
| Match with the real world | Months must be typed as `yyyy-mm`; the error says so |
| User control and freedom | `undo` reverses the last changes; `exit` saves nothing extra because every change is saved |
| Consistency | Every command rejects extra words the same way (#67); ids are always 8 characters (#69) |
| Error prevention | Amounts with 3 decimals are refused; export refuses the data files and asks before overwriting |
| Recognition rather than recall | `help` gives an example for every command; `help <command>` for one (#78) |
| Flexibility | Any unique id prefix; rule priorities; filters in any order |
| Minimalist design | One line per result or error |
| Recovering from errors | Each error is one line that says what to do (NFR-05) |
| Help and documentation | `help`, the README with an example session |
