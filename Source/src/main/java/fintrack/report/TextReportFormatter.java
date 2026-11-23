package fintrack.report;

import fintrack.budget.BudgetSnapshot;

import java.util.List;

/** Human-readable report, shown by {@code report} and exported as {@code text}. */
public final class TextReportFormatter implements ReportFormatter {

    @Override
    public String format(MonthlyReport r) {
        StringBuilder text = new StringBuilder();
        text.append("Report ").append(r.month()).append('\n');
        text.append(String.format("%-10s %10s%n", "Income", r.income()));
        text.append(String.format("%-10s %10s%n", "Expenses", r.expenses()));
        text.append(String.format("%-10s %10s%n", "Net", r.net()));
        section(text, "Expenses by category", r.expensesByCategory());
        section(text, "Income by category", r.incomeByCategory());
        text.append('\n').append("Budgets").append('\n');
        if (r.budgets().isEmpty()) {
            text.append("  (none)\n");
        }
        for (BudgetSnapshot b : r.budgets()) {
            text.append(String.format("  %-16s %10s of %s  %d%%  %s%n",
                    b.category(), b.spent(), b.limit(), b.percentUsed(), b.status()));
        }
        return text.toString().replace("\r\n", "\n"); // %n would give \r\n on Windows; keep one line ending
    }

    private static void section(StringBuilder text, String title, List<CategoryTotal> totals) {
        text.append('\n').append(title).append('\n');
        if (totals.isEmpty()) {
            text.append("  (none)\n");
        }
        for (CategoryTotal c : totals) {
            text.append(String.format("  %-16s %10s%n", c.category(), c.total()));
        }
    }
}
