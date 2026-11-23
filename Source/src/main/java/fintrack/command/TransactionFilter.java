package fintrack.command;

import fintrack.domain.Category;
import fintrack.domain.Transaction;

import java.time.YearMonth;
import java.util.Locale;
import java.util.Objects;

/**
 * FR-12 / UC-09: which transactions {@code list} shows. Immutable: each method returns a new filter, and the
 * conditions combine with AND. A condition that is not set (null) matches everything. Placed in {@code command}
 * as in the class diagram.
 */
public final class TransactionFilter {

    private static final TransactionFilter ALL = new TransactionFilter(null, null, null);

    private final YearMonth month;
    private final Category category;
    private final String search; // lower case

    private TransactionFilter(YearMonth month, Category category, String search) {
        this.month = month;
        this.category = category;
        this.search = search;
    }

    public static TransactionFilter all() {
        return ALL;
    }

    public TransactionFilter month(YearMonth month) {
        return new TransactionFilter(Objects.requireNonNull(month, "month"), category, search);
    }

    /** Category equality ignores case (BR-8). */
    public TransactionFilter category(Category category) {
        return new TransactionFilter(month, Objects.requireNonNull(category, "category"), search);
    }

    /** Text anywhere in the description, ignoring case (decision L2: the description only). */
    public TransactionFilter search(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Search text is empty");
        }
        return new TransactionFilter(month, category, text.trim().toLowerCase(Locale.ROOT));
    }

    public boolean matches(Transaction t) {
        return (month == null || t.month().equals(month))
                && (category == null || t.category().equals(category))
                && (search == null || t.description().toLowerCase(Locale.ROOT).contains(search));
    }
}
