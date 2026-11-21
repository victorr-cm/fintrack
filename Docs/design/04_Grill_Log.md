# 04 · Grill-with-Docs Log

We grilled the draft design with hard questions, checking each answer against the course
documents (`Group_Project_Details.pptx`, `Final_Report_Marking_Scheme.docx`,
`Presentation_Marking_Scheme.docx`) and the brief. Every answer is a decision that changed or
confirmed the design.

| # | Question | Answer / Decision | Source checked | Affects |
|---|---|---|---|---|
| Q1 | Does the course require a GUI? | No. It requires Java source, JUnit tests and an executable (`.jar`/`.bat`). CLI chosen. | Project Details, slide 5 | ADR-001 |
| Q2 | How are amounts stored without rounding errors? | `long` cents inside `Money`; parsing rejects > 2 decimals. | Brief G4 | ADR-003, BR-2 |
| Q3 | Can an amount be negative? | Not on a `Transaction`: amount > 0, direction comes from `INCOME`/`EXPENSE`. Removes a whole class of sign bugs. | — | BR-1 |
| Q4 | What if two rules match? | The one with higher priority (earlier in the list) wins. Users can insert a rule at any position. | — | BR-3 |
| Q5 | A rule says "Tesco → Groceries" but I bought a gift at Tesco and fixed it by hand. Re-running rules undoes my fix? | No. Manual categories are locked against rules. | Perspectives (user control) | BR-4, `Transaction.manuallyCategorised` |
| Q6 | Is exactly 80% a warning? Is exactly 100% "exceeded"? | 80.00% → WARNING; 100.00% → still WARNING; > 100% → EXCEEDED. Exact integer maths, no rounding. | — | BR-5, TC-BST-01 |
| Q7 | Will I get an alert after every command once I'm over budget? | No. Only when the status gets worse, once per category per month. | Perspectives (alert fatigue) | BR-6, ADR-005 |
| Q8 | Do refunds/income in "Food" reduce the Food budget? | No; budgets count expenses only. Keeps the rule simple and explainable. Refunds can be entered as a reduced expense later (out of scope). | — | BR-5 |
| Q9 | Is a budget for "this month" or "last 30 days"? | Calendar month (`YearMonth`), which matches bank statements and the report. | — | BR-5 |
| Q10 | I import the same statement twice. | Rows equal on date, type, amount and description (ignoring case) are skipped as duplicates and counted in the import summary. | Baseline 2.4 | FR-02, BR-7 |
| Q11 | One malformed row in a 500-row file? | Skip the row, report line number and reason, import the rest. Only an unreadable file or unknown format stops the import. | NFR-05 | BR-9 |
| Q12 | Where is data saved, and when? | Local CSV files in `./fintrack-data/`, written after every successful change via temp file + atomic move. No external libraries. | NFR-02 | ADR-007, BR-10 |
| Q13 | How do 5 people code in parallel without conflicts? | Package per feature with one owner; the `FinanceService` facade is the only class the CLI talks to. | Perspectives (developers) | ADR-002 |
| Q14 | Are patterns justified or decorative? | Each pattern is tied to a change scenario it makes cheap (Analysis & Design §4). Singleton deliberately **not** used (hurts testing). | Marking: "Design principles/patterns" | Design report |
| Q15 | How is "AI-generated vs human-refined" shown? | Every PR description has an *AI provenance* section; Person 2 collects them into the Implementation chapter. | Marking: Implementation (16–20) | Handover §7 |
| Q16 | How do tests trace to requirements? | Test `@DisplayName` starts with an ID (`TC-BST-01`); `05_Requirements.md` maps FR → TC. | Marking: Test cases (> 50) | Traceability matrix |
| Q17 | What is the minimum for the demo on Fri 27? | Story: import → auto-categorise → budget warning → report → undo. All "Must" FRs. | Presentation scheme ("Demo, story line") | Release plan |
