package fintrack.categorisation;

import fintrack.domain.Category;
import fintrack.domain.Transaction;

import java.util.Objects;

/**
 * One link in the categorisation chain (Chain of Responsibility, ADR-004).
 *
 * <p>{@link #apply(Transaction)} is a template method: if this rule
 * {@link #matches(Transaction) matches} it answers with its category,
 * otherwise it passes the transaction to the next rule. The end of the
 * chain answers {@link Category#UNCATEGORISED}.
 */
public abstract class CategorisationRule {

    private final Category category;
    private CategorisationRule next;

    protected CategorisationRule(Category category) {
        this.category = Objects.requireNonNull(category, "category");
    }

    /** Links {@code next} after this rule and returns it, so calls can be chained. */
    public CategorisationRule linkWith(CategorisationRule next) {
        this.next = next;
        return next;
    }

    public final Category apply(Transaction transaction) {
        if (matches(transaction)) {
            return category;
        }
        return next == null ? Category.UNCATEGORISED : next.apply(transaction);
    }

    public Category category() {
        return category;
    }

    /** Rule type keyword used by {@link RuleFactory} and storage, e.g. {@code "keyword"}. */
    public abstract String type();

    /** Rule arguments (without the category) in the order {@link RuleFactory} expects them. */
    public abstract String[] arguments();

    protected abstract boolean matches(Transaction transaction);

    /** Human-readable form for the CLI, e.g. {@code keyword "tesco" -> Groceries}. */
    public abstract String describe();
}
