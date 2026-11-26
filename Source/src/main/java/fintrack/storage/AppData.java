package fintrack.storage;

import fintrack.budget.BudgetStatus;
import fintrack.categorisation.CategorisationRule;
import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;

import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything FinTrack persists: transactions, ordered rules, monthly budgets, and evaluated alert statuses. */
public record AppData(List<Transaction> transactions, List<CategorisationRule> rules, Map<Category, Money> budgets,
                      Map<YearMonth, Map<Category, BudgetStatus>> budgetStatuses) {

    public AppData {
        transactions = List.copyOf(transactions);
        rules = List.copyOf(rules);
        budgets = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(budgets));
        Map<YearMonth, Map<Category, BudgetStatus>> statuses = new LinkedHashMap<>();
        budgetStatuses.forEach((month, values) -> statuses.put(month,
                java.util.Collections.unmodifiableMap(new LinkedHashMap<>(values))));
        budgetStatuses = java.util.Collections.unmodifiableMap(statuses);
    }

    public AppData(List<Transaction> transactions, List<CategorisationRule> rules, Map<Category, Money> budgets) {
        this(transactions, rules, budgets, Map.of());
    }

    /** First run: nothing saved yet. */
    public static AppData empty() {
        return new AppData(List.of(), List.of(), Map.of(), Map.of());
    }
}
