package fintrack.report;

import fintrack.budget.BudgetSnapshot;
import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Computes a month's totals from the transactions (FR-09). No I/O, no clock. */
public final class ReportGenerator {

    public MonthlyReport generate(YearMonth month, List<Transaction> transactions, List<BudgetSnapshot> budgets) {
        Money income = Money.ZERO;
        Money expenses = Money.ZERO;
        // Category.equals ignores case (BR-8), so "groceries" adds to the first spelling seen
        Map<Category, Money> byExpenseCategory = new LinkedHashMap<>();
        Map<Category, Money> byIncomeCategory = new LinkedHashMap<>();
        for (Transaction t : transactions) {
            if (!t.month().equals(month)) {
                continue;
            }
            if (t.isExpense()) {
                expenses = expenses.plus(t.amount());
                byExpenseCategory.merge(t.category(), t.amount(), Money::plus);
            } else {
                income = income.plus(t.amount());
                byIncomeCategory.merge(t.category(), t.amount(), Money::plus);
            }
        }
        return new MonthlyReport(month, income, expenses, income.minus(expenses),
                sorted(byExpenseCategory), sorted(byIncomeCategory), budgets);
    }

    /** Largest total first; equal totals by name, so the order is always the same. */
    private static List<CategoryTotal> sorted(Map<Category, Money> totals) {
        List<CategoryTotal> result = new ArrayList<>();
        totals.forEach((category, total) -> result.add(new CategoryTotal(category, total)));
        result.sort(Comparator.comparing(CategoryTotal::total).reversed()
                .thenComparing(c -> c.category().name().toLowerCase(Locale.ROOT)));
        return result;
    }
}
