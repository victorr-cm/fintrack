package fintrack.categorisation;

import fintrack.domain.Category;
import fintrack.domain.Transaction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Owns the ordered rule list and runs transactions through it.
 *
 * <p>Rules are tried in priority order (index 0 first) and the first match wins
 * (BR-3). Transactions the user categorised by hand are never changed (BR-4).
 */
public final class Categoriser {

    private final List<CategorisationRule> rules = new ArrayList<>();
    private CategorisationRule head;

    /** Adds a rule with the lowest priority (tried last). */
    public void addRule(CategorisationRule rule) {
        rules.add(Objects.requireNonNull(rule, "rule"));
        rebuildChain();
    }

    /** Inserts a rule at {@code priority} (0 = tried first), shifting later rules down. */
    public void addRule(int priority, CategorisationRule rule) {
        if (priority < 0 || priority > rules.size()) {
            throw new IndexOutOfBoundsException("Priority must be 0.." + rules.size() + ": " + priority);
        }
        rules.add(priority, Objects.requireNonNull(rule, "rule"));
        rebuildChain();
    }

    /** Removes and returns the rule at {@code priority}. */
    public CategorisationRule removeRule(int priority) {
        if (priority < 0 || priority >= rules.size()) {
            throw new IndexOutOfBoundsException("No rule at priority " + priority);
        }
        CategorisationRule removed = rules.remove(priority);
        rebuildChain();
        return removed;
    }

    public List<CategorisationRule> rules() {
        return Collections.unmodifiableList(rules);
    }

    /** The category the rules would give, ignoring any category already on the transaction. */
    public Category suggest(Transaction transaction) {
        return head == null ? Category.UNCATEGORISED : head.apply(transaction);
    }

    /** Returns the transaction with its rule category, or unchanged if it was categorised by hand. */
    public Transaction categorise(Transaction transaction) {
        if (transaction.isManuallyCategorised()) {
            return transaction;
        }
        Category category = suggest(transaction);
        return category.equals(transaction.category()) ? transaction : transaction.withAutoCategory(category);
    }

    /** Categorises every transaction; order is preserved. */
    public List<Transaction> categoriseAll(List<Transaction> transactions) {
        List<Transaction> result = new ArrayList<>(transactions.size());
        for (Transaction t : transactions) {
            result.add(categorise(t));
        }
        return result;
    }

    private void rebuildChain() {
        head = rules.isEmpty() ? null : rules.get(0);
        for (int i = 0; i < rules.size(); i++) {
            rules.get(i).linkWith(i + 1 < rules.size() ? rules.get(i + 1) : null);
        }
    }
}
