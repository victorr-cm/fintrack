# ADR-009: Maven + JUnit 5 + JaCoCo; no runtime dependencies
**Status:** Accepted (every build, test count and coverage figure in the report comes from `mvn clean verify`; updated by P1 on 2026-12-05) · **Date:** 2026-11-21 · **Deciders:** P1, P3

**Context.** We need repeatable builds, a test runner and a coverage report for the Test Report,
and a jar that runs anywhere.

**Decision.** `Source/pom.xml`: JUnit Jupiter 5.11 (test scope), Surefire, JaCoCo 0.8.12, jar
manifest `Main-Class: fintrack.App`. `mvn verify` runs the tests and writes
`target/site/jacoco/index.html`. There are no runtime dependencies, so `FinTrack.jar` runs on its own.

**Consequences.** + IntelliJ/Eclipse/VS Code import it directly; + same coverage for everyone.
− Team members without Maven use the IDE's bundled Maven.
