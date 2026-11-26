package fintrack.budget;

import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Holds monthly budget limits per category and tells listeners when spending
 * gets worse (Observer subject, ADR-005).
 *
 * <p>Call {@link #evaluate} after any change to the transactions. Only
 * expenses in the given month count (BR-5). Listeners hear only about
 * escalations (OK to WARNING, WARNING to EXCEEDED, OK to EXCEEDED), each once
 * per category per month (BR-6), so the user is not alerted on every command.
 */
public final class BudgetTracker {

    private final Map<Category, Money> limits = new LinkedHashMap<>();
    private final Map<YearMonth, Map<Category, BudgetStatus>> lastStatus = new HashMap<>();
    private final List<BudgetListener> listeners = new ArrayList<>();

    /** Sets or replaces the monthly limit for a category. */
    public void setBudget(Category category, Money monthlyLimit) {
        Objects.requireNonNull(category, "category");
        if (monthlyLimit == null || !monthlyLimit.isPositive()) {
            throw new IllegalArgumentException("Budget limit must be positive: " + monthlyLimit);
        }
        limits.put(category, monthlyLimit);
        forgetStatus(category);
    }

    /** @return true if a budget existed and was removed */
    public boolean removeBudget(Category category) {
        forgetStatus(category);
        return limits.remove(category) != null;
    }

    /** Restores a removed budget at its original display position. */
    public void restoreBudget(Category category, Money monthlyLimit, int position) {
        if (position < 0 || position > limits.size()) {
            throw new IllegalArgumentException("Budget position must be 0.." + limits.size() + ": " + position);
        }
        setBudget(category, monthlyLimit);
        Map<Category, Money> reordered = new LinkedHashMap<>();
        int index = 0;
        for (Map.Entry<Category, Money> entry : limits.entrySet()) {
            if (entry.getKey().equals(category)) {
                continue;
            }
            if (index++ == position) {
                reordered.put(category, monthlyLimit);
            }
            reordered.put(entry.getKey(), entry.getValue());
        }
        reordered.putIfAbsent(category, monthlyLimit);
        limits.clear();
        limits.putAll(reordered);
    }

    /** Limits in the order they were first set. */
    public Map<Category, Money> budgets() {
        return Collections.unmodifiableMap(limits);
    }

    public void addListener(BudgetListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public void removeListener(BudgetListener listener) {
        listeners.remove(listener);
    }

    /** Restores the last status that was already evaluated and, if worse, reported. */
    public void restoreStatus(YearMonth month, Category category, BudgetStatus status) {
        Objects.requireNonNull(month, "month");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(status, "status");
        if (!limits.containsKey(category)) {
            throw new IllegalArgumentException("No budget for " + category);
        }
        lastStatus.computeIfAbsent(month, ignored -> new HashMap<>()).put(category, status);
    }

    /** Last evaluated status per month and category, for persistence across restarts. */
    public Map<YearMonth, Map<Category, BudgetStatus>> statusHistory() {
        Map<YearMonth, Map<Category, BudgetStatus>> copy = new LinkedHashMap<>();
        lastStatus.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> copy.put(entry.getKey(), Map.copyOf(entry.getValue())));
        return Collections.unmodifiableMap(copy);
    }

    /** Replaces the remembered statuses, used to roll back a failed save. */
    public void restoreStatusHistory(Map<YearMonth, Map<Category, BudgetStatus>> statuses) {
        lastStatus.clear();
        statuses.forEach((month, byCategory) ->
                byCategory.forEach((category, status) -> restoreStatus(month, category, status)));
    }

    /** Current position of every budget for {@code month}, without notifying anyone. */
    public List<BudgetSnapshot> snapshot(YearMonth month, Collection<Transaction> transactions) {
        Map<Category, Money> spent = spentPerCategory(month, transactions);
        List<BudgetSnapshot> result = new ArrayList<>();
        for (Map.Entry<Category, Money> e : limits.entrySet()) {
            Money s = spent.getOrDefault(e.getKey(), Money.ZERO);
            result.add(new BudgetSnapshot(e.getKey(), month, e.getValue(), s, BudgetStatus.of(s, e.getValue())));
        }
        return result;
    }

    /** Recomputes every budget for {@code month} and notifies listeners of escalations. */
    public List<BudgetSnapshot> evaluate(YearMonth month, Collection<Transaction> transactions) {
        Evaluation evaluation = evaluateSilently(month, transactions);
        publish(evaluation.events());
        return evaluation.snapshots();
    }

    /** Updates remembered status without notifying; the service publishes only after a successful save. */
    public List<BudgetEvent> prepareEvents(YearMonth month, Collection<Transaction> transactions) {
        return evaluateSilently(month, transactions).events();
    }

    public void publish(Collection<BudgetEvent> events) {
        events.forEach(this::notifyListeners);
    }

    private Evaluation evaluateSilently(YearMonth month, Collection<Transaction> transactions) {
        List<BudgetSnapshot> snapshots = snapshot(month, transactions);
        Map<Category, BudgetStatus> previousByCategory = lastStatus.computeIfAbsent(month, m -> new HashMap<>());
        List<BudgetEvent> events = new ArrayList<>();
        for (BudgetSnapshot s : snapshots) {
            BudgetStatus previous = previousByCategory.getOrDefault(s.category(), BudgetStatus.OK);
            previousByCategory.put(s.category(), s.status());
            if (s.status().isWorseThan(previous)) {
                events.add(new BudgetEvent(previous, s));
            }
        }
        return new Evaluation(List.copyOf(snapshots), List.copyOf(events));
    }

    private Map<Category, Money> spentPerCategory(YearMonth month, Collection<Transaction> transactions) {
        Map<Category, Money> spent = new HashMap<>();
        for (Transaction t : transactions) {
            if (t.isExpense() && t.month().equals(month)) {
                spent.merge(t.category(), t.amount(), Money::plus);
            }
        }
        return spent;
    }

    private void notifyListeners(BudgetEvent event) {
        for (BudgetListener listener : List.copyOf(listeners)) {
            listener.onBudgetEvent(event);
        }
    }

    private void forgetStatus(Category category) {
        for (Map<Category, BudgetStatus> byCategory : lastStatus.values()) {
            byCategory.remove(category);
        }
    }

    private record Evaluation(List<BudgetSnapshot> snapshots, List<BudgetEvent> events) {
    }
}
