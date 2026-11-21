package fintrack.storage;

import fintrack.categorisation.CategorisationRule;
import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything FinTrack persists: transactions, rules in priority order, and monthly budgets. */
public record AppData(List<Transaction> transactions, List<CategorisationRule> rules, Map<Category, Money> budgets) {

    public AppData {
        transactions = List.copyOf(transactions);
        rules = List.copyOf(rules);
        budgets = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(budgets));
    }

    /** First run: nothing saved yet. */
    public static AppData empty() {
        return new AppData(List.of(), List.of(), Map.of());
    }
}
