# ADR-003: Represent money as long cents
**Status:** Accepted · **Date:** 2026-11-21 · **Deciders:** P1

**Context.** `double` cannot represent 0.10 exactly; `0.1 + 0.2 != 0.3`. Finance totals must match to the cent.

**Decision.** `Money` is an immutable value object around a `long` count of cents. Parsing uses
`BigDecimal` with `RoundingMode.UNNECESSARY`, so more than 2 decimals is an error, not a silent
rounding. Arithmetic uses `Math.addExact` etc., so overflow throws instead of wrapping.

**Consequences.** + Exact, fast, simple equality. + Threshold maths (80%) is exact integer
arithmetic. − Single currency only (out of scope anyway).

**Alternatives.** `BigDecimal` everywhere (correct but verbose, scale bugs in `equals`); `double` (wrong).
