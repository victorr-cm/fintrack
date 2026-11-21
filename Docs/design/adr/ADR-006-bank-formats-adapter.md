# ADR-006: Bank CSV formats as Adapters, chosen by header
**Status:** Proposed (accepted once the co-deciders approve the handover PR) · **Date:** 2026-11-21 · **Deciders:** P1, P2

**Context.** Each bank exports a different CSV: column names, date format, one signed amount
column vs separate debit/credit columns.

**Decision.** Interface `BankCsvFormat { name(); supports(header); toTransaction(row); }`. Each
implementation adapts one bank layout to our `Transaction`. `CsvImporter` asks each registered
format whether it `supports` the header; the first one that does is used. Ships with
`GenericCsvFormat` and `DebitCreditCsvFormat`.

**Consequences.** + New bank = one class + one line in `App`. + Each format is tested alone with
sample rows. − Header detection fails for files without a header; we report a clear error.

**Alternatives.** Ask the user for a column mapping on every import (slow, error-prone).
