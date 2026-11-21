package fintrack.categorisation;

import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;

import java.util.Objects;

/**
 * Matches transactions of a given type whose amount lies in {@code [min, max]},
 * both ends inclusive. Example: income between 1000.00 and 5000.00 is "Salary".
 */
public final class AmountRangeRule extends CategorisationRule {

    private final TransactionType type;
    private final Money min;
    private final Money max;

    public AmountRangeRule(TransactionType type, Money min, Money max, Category category) {
        super(category);
        this.type = Objects.requireNonNull(type, "type");
        this.min = Objects.requireNonNull(min, "min");
        this.max = Objects.requireNonNull(max, "max");
        if (min.isNegative()) {
            throw new IllegalArgumentException("Minimum must not be negative: " + min);
        }
        if (min.isGreaterThan(max)) {
            throw new IllegalArgumentException("Minimum " + min + " is greater than maximum " + max);
        }
    }

    @Override
    protected boolean matches(Transaction transaction) {
        Money amount = transaction.amount();
        return transaction.type() == type
                && amount.compareTo(min) >= 0
                && amount.compareTo(max) <= 0;
    }

    @Override
    public String type() {
        return "amount";
    }

    @Override
    public String[] arguments() {
        return new String[] {type.name(), min.toString(), max.toString()};
    }

    @Override
    public String describe() {
        return "amount " + type + " " + min + ".." + max + " -> " + category();
    }
}
