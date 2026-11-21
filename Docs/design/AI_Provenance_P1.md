# AI Provenance: Person 1 packages (`domain`, `categorisation`, `budget`) and design docs

**Tool:** Claude (Anthropic), used through Claude Code. **Human reviewer:** Person 1.
**Honesty note:** the first draft of the code, tests and design documents in these packages was
AI-generated from our brief and the course documents. The table below records the design
decisions and corrections made during drafting and review. Person 1 must add their own review
changes to the "Human review" section before the final report.

## Decisions and corrections made during drafting
| Area | First idea | Changed to | Why |
|---|---|---|---|
| `Money` | Store a `BigDecimal` | `long` cents + `BigDecimal` only for parsing | Exact, simple `equals` (ADR-003) |
| `Money.parse` | Round to 2 decimals | Reject > 2 decimals (`RoundingMode.UNNECESSARY`) | A silent rounding hides bad input (BR-2) |
| `Transaction` amount | Signed amount | Positive amount + `TransactionType` | Removes sign bugs (BR-1) |
| Budget threshold | `spent / limit >= 0.8` in `double` | `spent*100 >= limit*80` in `long` | No floating-point error at the exact boundary (TC-BST-02) |
| Alerts | Notify on every `evaluate` | Notify only on escalation, per month | Alert fatigue, found in the grill log Q7 (BR-6) |
| `PrintingBudgetListener` | Over-budget amount computed with a confusing double subtraction | `Money.ZERO.minus(remaining)` | Readability, caught in self-review before the first test run |
| Rules | `List<Predicate>` | Abstract handler chain + Template Method | Named, describable rules for the CLI (ADR-004) |

## Human review (Person 1 to complete)
| Date | File | What you checked / changed |
|---|---|---|
| | | |
