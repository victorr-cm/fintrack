package fintrack.budget;

import fintrack.domain.Category;
import fintrack.domain.Money;

import java.time.YearMonth;

/** Where one category's budget stands for one month. Used by alerts and reports. */
public record BudgetSnapshot(Category category, YearMonth month, Money limit, Money spent, BudgetStatus status) {

    /** Money left before the limit; negative when over budget. */
    public Money remaining() {
        return limit.minus(spent);
    }

    /**
     * Whole-number percentage of the limit used. Rounded down, except when EXCEEDED, where it is rounded up: so the
     * number always agrees with the status (bug #22: 100.40 of 100 used to show "100%" next to EXCEEDED).
     */
    public long percentUsed() {
        long down = spent.percentOf(limit);
        boolean notWhole = Math.multiplyExact(spent.cents(), 100L) % limit.cents() != 0;
        return status == BudgetStatus.EXCEEDED && notWhole ? down + 1 : down;
    }
}
