# FinTrack: Personal Finance Tracker

Version: 0.1.0 (in development) · CS3383 Group Project, Semester A 2026/27

A Java 17 command-line app that imports bank statements (CSV), categorises transactions with
user-defined rules, tracks monthly budgets with alerts at 80% and 100%, and produces monthly reports.
All data stays on your computer.

## Team
| Name | Role |
|---|---|
| P1 | Requirements & Design (Person 1) |
| _TBD_ | Implementation (Person 2) |
| _TBD_ | Testing (Person 3) |
| _TBD_ | Plan, Bugs & Presentation (Person 4) |

## Requirements
Java 17 or later. Maven 3.9+ (or the Maven bundled with IntelliJ) to build.

## Build and test
```
cd Source
mvn verify            # compile, run all tests, coverage report in target/site/jacoco/index.html
mvn package           # builds target/FinTrack.jar
```

## Usage
_To be completed with the CLI release (see `Docs/HANDOVER_Person2.md`)._

## Documentation
- Shared context and business rules: [CONTEXT.md](CONTEXT.md)
- Requirements, architecture, ADRs, UML: [Docs/design/](Docs/design/) (PDF copies in [Docs/pdf/](Docs/pdf/))
- Handover for implementation: [Docs/HANDOVER_Person2.md](Docs/HANDOVER_Person2.md)

## Version history
| Version | Date | Changes / bug fixes |
|---|---|---|
| 0.1.0 | 2026-11-21 | Requirements, design, UML; domain, categorisation and budget modules with tests |
