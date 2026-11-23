package fintrack.report;

import fintrack.budget.BudgetSnapshot;
import fintrack.importer.CsvParser;

import java.util.List;

/**
 * CSV report for Excel (FR-10): one header and one row per figure, all with the same 7 columns,
 * so the file can be filtered or pivoted without editing.
 */
public final class CsvReportFormatter implements ReportFormatter {

    /** Excel only reads a CSV as UTF-8 (accents, £) when it starts with a byte-order mark. */
    static final char BOM = 0xFEFF;

    private static final List<String> HEADER =
            List.of("month", "section", "item", "amount", "limit", "percent", "status");

    @Override
    public String format(MonthlyReport r) {
        String month = r.month().toString();
        StringBuilder csv = new StringBuilder().append(BOM);
        row(csv, HEADER);
        row(csv, List.of(month, "summary", "income", r.income().toString(), "", "", ""));
        row(csv, List.of(month, "summary", "expenses", r.expenses().toString(), "", "", ""));
        row(csv, List.of(month, "summary", "net", r.net().toString(), "", "", ""));
        for (CategoryTotal c : r.expensesByCategory()) {
            row(csv, List.of(month, "expense", safe(c.category().name()), c.total().toString(), "", "", ""));
        }
        for (CategoryTotal c : r.incomeByCategory()) {
            row(csv, List.of(month, "income", safe(c.category().name()), c.total().toString(), "", "", ""));
        }
        for (BudgetSnapshot b : r.budgets()) {
            row(csv, List.of(month, "budget", safe(b.category().name()), b.spent().toString(), b.limit().toString(),
                    Long.toString(b.percentUsed()), b.status().name()));
        }
        return csv.toString();
    }

    /**
     * CSV injection guard: Excel runs a cell starting with = + - @ as a formula. Category names can come from
     * imported bank files, so such names get a leading apostrophe. Numbers are never passed through here.
     */
    private static String safe(String text) {
        return !text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0 ? "'" + text : text;
    }

    private static void row(StringBuilder csv, List<String> fields) {
        csv.append(CsvParser.formatLine(fields)).append('\n');
    }
}
