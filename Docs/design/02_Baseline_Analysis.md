# 02 · Baseline Analysis

**Purpose:** describe how the target user manages money *today*, without FinTrack, so that every
feature can be justified as an improvement over that baseline.

## 2.1 Current options
| Option | What it does well | Where it falls short for "Sam" |
|---|---|---|
| **Bank app** | Live balance, transaction list | Categories fixed by the bank and often wrong; no budgets across categories; history locked into one bank |
| **Spreadsheet** (Excel/Sheets) | Fully flexible, free | Every row categorised by hand; formulas break; no warnings; abandoned after a few weeks |
| **Budgeting apps** (e.g. YNAB, Emma) | Rich features, automatic sync | Mostly paid subscriptions; require linking bank log-in to a third party; heavy for a student |
| **Mint** (Intuit) | Was the popular free option | Shut down in 2024; users had to move their data elsewhere |
| **Nothing** | No effort | Overspending noticed only at the end of the month |

## 2.2 Baseline workflow (spreadsheet user)
1. Download the month's CSV from the bank (2 min).
2. Paste it into the sheet and fix the date/amount formats (5 min).
3. Type a category next to each of ~120 rows (15–25 min).
4. Update a SUMIF table and compare with targets by eye (5 min).
5. Find out about overspending **after** the month has ended.

≈ **30 minutes per month**, error-prone, and no early warning.

## 2.3 Gaps FinTrack closes
| Gap | FinTrack feature | Requirement |
|---|---|---|
| Manual categorising | Rules, first match wins, re-run any time | FR-04, FR-05 |
| Bank-specific CSV formats | Format auto-detection (Adapter) | FR-01 |
| No early warning | 80% / 100% budget alerts | FR-08 |
| Re-importing creates duplicates | Duplicate detection | FR-02 |
| Privacy concerns | Local files only, no network | NFR-02 |
| Rounding errors in sheets | Exact cents | NFR-03 |

## 2.4 Baseline measures we will compare against (demo + report)
| Measure | Baseline | FinTrack target |
|---|---|---|
| Time to categorise one month (~120 rows) | 15–25 min | < 1 min once rules exist |
| Overspend noticed | After month end | When the category reaches 80% |
| Duplicate rows after re-importing | All duplicated | 0 |
