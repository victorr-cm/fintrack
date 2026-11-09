# Finance Tracker

Version: 0.1.0 (in development)

CS3383 AI for Software Engineering, Group Project, Semester A 2026/27.

## Team

| Name | Role |
|---|---|
| _TBD_ | Project Manager |
| _TBD_ | _TBD_ |
| _TBD_ | _TBD_ |

## Description

A personal finance tracker. _(Scope to be defined in `Docs/requirements/`.)_

## Requirements

- Java 17 or later (JRE to run, JDK to build)

## Installation

No installation needed. The executable jar is provided in `Release/`.

## Usage

```
java -jar Release/finance-tracker.jar
```

_Usage example: TBD._

## Development

The Maven project lives in `Source/`. The Maven Wrapper downloads Maven automatically.

| Task | Windows (PowerShell) | Linux/macOS |
|---|---|---|
| Build + test + coverage | `cd Source; .\mvnw.cmd verify` | `cd Source && ./mvnw verify` |
| Coverage report | open `Source/target/site/jacoco/index.html` | same |
| Build the release jar | `.\mvnw.cmd package` then copy `target/finance-tracker.jar` to `Release/` | same |

See [AGENTS.md](AGENTS.md) for the team workflow and conventions.

## Version history

| Version | Date | Changes / bug fixes |
|---|---|---|
| 0.1.0 | _TBD_ | Initial version |
