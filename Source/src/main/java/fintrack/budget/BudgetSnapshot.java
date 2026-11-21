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

    /** Whole-number percentage of the limit used, rounded down. */
    public long percentUsed() {
        return spent.percentOf(limit);
    }
}
