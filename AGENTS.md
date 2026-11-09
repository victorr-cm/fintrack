# AGENTS.md: Finance Tracker (CS3383 group project)

Team rules for any coding agent (OpenCode, Claude Code, Codex) and for humans.
Before any task, read this file, `CONTEXT.md` (if it exists), the relevant requirements and the ADRs.
Keep this file short and true. If a rule here no longer matches the repo, fix it in a PR.

## Project

Personal finance tracker in Java 17. Scope, architecture, UI and storage are **not decided yet**.
Do not assume them: they are decided by following the methodology below.

## Methodology (course W03 order)

Do one step at a time. Each step ends in a small PR.

1. **Brief**: `Docs/requirements/requirement.md`, written by the team. Never edit it with AI.
2. **Baseline analysis**: `Docs/requirements/baseline-analysis.md` with actors, functional and quality
   requirements, assumptions and open questions. Label every inferred claim as a proposal.
3. **Perspectives**: simulate each user role (subagents) and collect candidate needs.
4. **Clarify**: use the `grill-with-docs` skill → `Docs/requirements/final-requirements.md` + `CONTEXT.md`.
   Answers to its questions are team decisions.
5. **UML**: use-case → class → sequence diagrams in `Docs/uml/` (`uml` skill).
6. **Design**: compare options in `Docs/design/`. Record architecture and pattern decisions as ADRs in
   `Docs/adr/NNNN-title.md` (context, alternatives, decision, rationale, consequences). Only for
   decisions that are hard to reverse and the result of a real trade-off.
7. **Plan and implement**: break requirements into GitHub issues, then implement (workflow below).

## Layout

```
Source/                      Maven project (all code and tests)
  src/main/java/com/financetracker/
  src/test/java/...          JUnit 5 tests, same package as the class under test
Release/                     executable jar for submission
Docs/requirements/           requirements (Markdown)
Docs/design/                 design analysis (Markdown)
Docs/adr/                    architecture decision records (note: capital D in Docs)
Docs/uml/                    PlantUML diagrams (*.puml)
CONTEXT.md                   domain glossary (created by grill-with-docs)
ActivityLog.xlsx             course activity log (edited by everyone, via PR)
```

## Commands

Run from `Source/`. In the lab, shell commands use PowerShell 7 syntax.

- Build, test and coverage: `.\mvnw.cmd verify` (Linux/macOS: `./mvnw verify`)
- Tests only: `.\mvnw.cmd test`
- Coverage report: `Source/target/site/jacoco/index.html`
- Package: `.\mvnw.cmd package` produces `Source/target/finance-tracker.jar`

## Architecture

Not decided yet. It is decided in methodology step 6 and recorded in `Docs/adr/`.
Once decided, its rules go here.

## Code and test conventions

- JUnit 5. Test class `XxxTest`. Descriptive camelCase test names, e.g. `expenseAboveBudgetTriggersAlert`.
- Test boundary values (below, at, above each limit) and invalid input.
- Mind the coverage criteria: statement, branch, condition/decision, MC/DC, loop.
- Coverage records execution. Assertions check correctness. Every test needs a meaningful assertion.
- Bug fixes start with a failing regression test.

## Git workflow

- Never commit to `main` directly. Branch from an updated `main`: `type/short-name`
  (`feature/`, `fix/`, `test/`, `refactor/`, `docs/`).
- Commit messages: short, imperative (`Add budget alert rule`).
- One PR per change, base `main`. Fill the PR template, including the actual test result and AI involvement.
  Link the issue with `Closes #N`.
- At least 1 teammate reviews: checks out the branch, runs all tests, leaves specific line comments.
- Merge only when CI is green and the PR is approved. Use "Create a merge commit". Never force-push.
- After merging: pull `main` and run all tests again.
- `ActivityLog.xlsx` is binary and git cannot merge it: pull `main` right before editing it, change only your
  own rows, and merge that PR quickly.

## How we work with AI (from the course tutorials)

1. **Plan before build.** Ask for analysis or a plan first (Plan Mode, no edits). A human checks it
   against the requirements before any code changes (Build Mode).
2. **Requirements** (W03): label every statement Confirmed / Assumption / Open question. Clarify with the
   `grill-with-docs` skill. Draw UML with the `uml` skill in `Docs/uml/`. Record design decisions.
3. **Testing** (W04, W05, W08): ask for a prioritized test plan, then check what it misses (boundaries,
   invalid input, loops). Run tests **before** fixing code. When a test fails, decide whether the code or
   the expectation is wrong, and justify it against the requirement.
4. **Bugs** (W07): reproduce → GitHub Issue with the Bug report template → `fix/` branch → failing
   regression test → fix → rerun all tests + JaCoCo → PR.
5. **Refactoring/review** (W06): keep behaviour, public methods and tests unchanged. Run regression tests before and after.
6. **Always report what actually happened**: commands run, test counts, coverage. Never claim a result
   that was not observed.
7. Treat AI output as a junior developer's work: review every diff before committing.
8. Record in each PR what the AI generated and what a human changed or verified (needed for the report).

## Boundaries

- Never commit `opencode.json`, API keys, passwords or student IDs.
- Do not send personal or sensitive data to AI tools.
- Do not add dependencies without team agreement in a PR.
- Do not edit files outside the task's scope.
