# ADR-004: Categorisation rules as Chain of Responsibility, created by a Factory
**Status:** Accepted · **Date:** 2026-11-21 · **Deciders:** P1

**Context.** Users define ordered rules; the first match wins (BR-3). We expect new rule types
(regex, date-based) later. Rules come from two sources: CLI text and `rules.csv`.

**Decision.** `CategorisationRule` is an abstract handler with a `next` link. Its final
`apply()` is a Template Method: `matches()` ? own category : next.apply(), and the end of the chain is
`Uncategorised`. `Categoriser` keeps the ordered list and rebuilds links on change.
`RuleFactory.create(type, args...)` builds rules from text; `toSpec()` is its inverse for storage.

**Consequences.** + A new rule type is one subclass plus one `case` in the factory; the engine is
untouched (Open/Closed). + Priority is just list order. − Linked handlers mean a rule instance
must belong to only one `Categoriser`.

**Alternatives.** A long `if/else` in one method (rejected: grows with every type); a
`List<Predicate>` (works, but loses the named, describable rule objects the CLI needs).
