package fintrack.report;

import fintrack.domain.Category;
import fintrack.domain.Money;

/** Total of one category's transactions of one type in a month. */
public record CategoryTotal(Category category, Money total) {
}
