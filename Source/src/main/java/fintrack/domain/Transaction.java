package fintrack.domain;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * One money movement in or out of the user's account. Immutable: the
 * {@code with...} methods return a modified copy.
 *
 * <p>Invariants: the amount is strictly positive (direction comes from
 * {@link #type()}), and the description is never blank.
 */
public final class Transaction {

    private final String id;
    private final LocalDate date;
    private final String description;
    private final Money amount;
    private final TransactionType type;
    private final Category category;
    private final boolean manuallyCategorised;

    private Transaction(String id, LocalDate date, String description, Money amount,
                        TransactionType type, Category category, boolean manuallyCategorised) {
        this.id = Objects.requireNonNull(id, "id");
        this.date = Objects.requireNonNull(date, "date");
        this.amount = Objects.requireNonNull(amount, "amount");
        this.type = Objects.requireNonNull(type, "type");
        this.category = Objects.requireNonNull(category, "category");
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Description is empty");
        }
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("Amount must be positive: " + amount);
        }
        this.description = description.trim();
        this.manuallyCategorised = manuallyCategorised;
    }

    /** A new, uncategorised transaction with a freshly generated id. */
    public static Transaction create(LocalDate date, String description, Money amount, TransactionType type) {
        return new Transaction(UUID.randomUUID().toString(), date, description, amount, type,
                Category.UNCATEGORISED, false);
    }

    /** Rebuilds a transaction exactly as stored, e.g. when loading from disk. */
    public static Transaction restore(String id, LocalDate date, String description, Money amount,
                                      TransactionType type, Category category, boolean manuallyCategorised) {
        return new Transaction(id, date, description, amount, type, category, manuallyCategorised);
    }

    /** Category set by a rule; does not lock the transaction against later re-categorisation. */
    public Transaction withAutoCategory(Category newCategory) {
        return new Transaction(id, date, description, amount, type, newCategory, false);
    }

    /** Category chosen by the user; rules will never overwrite it (BR-4 in CONTEXT.md). */
    public Transaction withManualCategory(Category newCategory) {
        return new Transaction(id, date, description, amount, type, newCategory, true);
    }

    public String id() { return id; }
    public LocalDate date() { return date; }
    public YearMonth month() { return YearMonth.from(date); }
    public String description() { return description; }
    public Money amount() { return amount; }
    public TransactionType type() { return type; }
    public Category category() { return category; }
    public boolean isManuallyCategorised() { return manuallyCategorised; }
    public boolean isExpense() { return type == TransactionType.EXPENSE; }

    /** Transactions are identified by id only. */
    @Override
    public boolean equals(Object o) {
        return o instanceof Transaction t && t.id.equals(id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return date + " " + type + " " + amount + " " + description + " [" + category + "]";
    }
}
