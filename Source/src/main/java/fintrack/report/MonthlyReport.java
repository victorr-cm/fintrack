package fintrack.report;

import fintrack.budget.BudgetSnapshot;
import fintrack.domain.Money;

import java.time.YearMonth;
import java.util.List;

/** FR-09: everything one month's report shows. Category lists are sorted by total, largest first. */
public record MonthlyReport(YearMonth month, Money income, Money expenses, Money net,
                            List<CategoryTotal> expensesByCategory, List<CategoryTotal> incomeByCategory,
                            List<BudgetSnapshot> budgets) {

    public MonthlyReport {
        expensesByCategory = List.copyOf(expensesByCategory);
        incomeByCategory = List.copyOf(incomeByCategory);
        budgets = List.copyOf(budgets);
    }
}
