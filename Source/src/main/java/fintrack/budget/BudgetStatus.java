package fintrack.budget;

import fintrack.domain.Money;

/** How much of a monthly budget has been used (BR-5 in CONTEXT.md). */
public enum BudgetStatus {
    /** Under 80% of the limit. */
    OK,
    /** From 80% up to and including 100% of the limit. */
    WARNING,
    /** Strictly more than the limit. */
    EXCEEDED;

    /** Percentage of the limit at which a budget moves from OK to WARNING. */
    public static final int WARNING_PERCENT = 80;

    /**
     * Classifies spending against a limit using exact cent arithmetic, so
     * 79.99% is OK, exactly 80.00% is WARNING and 100.01% is EXCEEDED.
     */
    public static BudgetStatus of(Money spent, Money limit) {
        if (!limit.isPositive()) {
            throw new IllegalArgumentException("Budget limit must be positive: " + limit);
        }
        if (spent.isGreaterThan(limit)) {
            return EXCEEDED;
        }
        if (Math.multiplyExact(spent.cents(), 100L) >= Math.multiplyExact(limit.cents(), WARNING_PERCENT)) {
            return WARNING;
        }
        return OK;
    }

    /** True if moving from {@code previous} to this status is a step towards overspending. */
    public boolean isWorseThan(BudgetStatus previous) {
        return ordinal() > previous.ordinal();
    }
}
