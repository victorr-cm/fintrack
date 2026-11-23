package fintrack.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * An immutable amount of money in a single currency, stored as whole cents.
 *
 * <p>Floating point is never used for money (see ADR-003): {@code 0.1 + 0.2}
 * must equal exactly {@code 0.30}.
 */
public final class Money implements Comparable<Money> {

    public static final Money ZERO = new Money(0);

    /** Largest amount {@link #parse} accepts, either sign. Totals of up to ~900,000 such amounts still fit a long. */
    private static final BigDecimal MAX_ABS = new BigDecimal("1000000000.00");

    /** Optional sign, digits, optional decimal part. Scale is checked separately (BR-2). */
    private static final Pattern PLAIN_DECIMAL = Pattern.compile("[+-]?\\d+(\\.\\d+)?");

    private final long cents;

    private Money(long cents) {
        this.cents = cents;
    }

    public static Money ofCents(long cents) {
        return new Money(cents);
    }

    /**
     * Parses a decimal string such as {@code "12"}, {@code "12.5"} or {@code "-12.34"}.
     *
     * @throws IllegalArgumentException if the text is blank, not a number,
     *         or has more than two decimal places
     */
    public static Money parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Amount is empty");
        }
        if (!PLAIN_DECIMAL.matcher(text.trim()).matches()) {
            // BigDecimal alone would also accept "1e2", ".5" and "5." (TC-MON-09)
            throw new IllegalArgumentException("Not a valid amount: " + text);
        }
        BigDecimal value;
        try {
            value = new BigDecimal(text.trim()).setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Amount has more than 2 decimal places: " + text, e);
        }
        // Bug #20: without a cap, sums and percentages of stored amounts could overflow a long
        if (value.abs().compareTo(MAX_ABS) > 0) {
            throw new IllegalArgumentException("Amount is too large: " + text.trim() + " (maximum " + MAX_ABS + ")");
        }
        return new Money(value.movePointRight(2).longValueExact());
    }

    public long cents() {
        return cents;
    }

    public Money plus(Money other) {
        return new Money(Math.addExact(cents, other.cents));
    }

    public Money minus(Money other) {
        return new Money(Math.subtractExact(cents, other.cents));
    }

    public boolean isPositive() {
        return cents > 0;
    }

    public boolean isNegative() {
        return cents < 0;
    }

    public boolean isGreaterThan(Money other) {
        return cents > other.cents;
    }

    /** Whole-number percentage of {@code whole} this amount represents, rounded down. */
    public long percentOf(Money whole) {
        if (!whole.isPositive()) {
            throw new IllegalArgumentException("Percentage base must be positive: " + whole);
        }
        return Math.multiplyExact(cents, 100L) / whole.cents;
    }

    @Override
    public int compareTo(Money other) {
        return Long.compare(cents, other.cents);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Money m && m.cents == cents;
    }

    @Override
    public int hashCode() {
        return Objects.hash(cents);
    }

    /** Plain two-decimal form, e.g. {@code "-12.30"}; used for display and storage. */
    @Override
    public String toString() {
        return BigDecimal.valueOf(cents, 2).toPlainString();
    }
}
