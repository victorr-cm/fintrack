package fintrack.command;

import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.*;

class TransactionFilterTest {

    private static final YearMonth NOV = YearMonth.of(2026, 11);

    private static Transaction tx(String date, String description, String category) {
        return Transaction.restore("id", LocalDate.parse(date), description, Money.parse("1.00"),
                TransactionType.EXPENSE, Category.of(category), false);
    }

    @Test
    @DisplayName("TC-FLT-01 the empty filter matches everything")
    void allMatchesEverything() {
        assertTrue(TransactionFilter.all().matches(tx("2020-01-01", "anything", "Uncategorised")));
    }

    @ParameterizedTest(name = "{0} in 2026-11 -> {1}")
    @CsvSource({"2026-10-31, false", "2026-11-01, true", "2026-11-30, true", "2026-12-01, false"})
    @DisplayName("TC-FLT-02 month: boundaries just outside and at the first and last day")
    void monthBoundaries(String date, boolean expected) {
        assertEquals(expected, TransactionFilter.all().month(NOV).matches(tx(date, "Shop", "Groceries")));
    }

    @ParameterizedTest(name = "category {0} vs Groceries -> {1}")
    @CsvSource({"Groceries, true", "groceries, true", "' GROCERIES ', true", "Grocery, false", "Uncategorised, false"})
    @DisplayName("TC-FLT-03 category matches the whole name, ignoring case and spaces (BR-8)")
    void category(String filter, boolean expected) {
        assertEquals(expected,
                TransactionFilter.all().category(Category.of(filter)).matches(tx("2026-11-02", "Shop", "Groceries")));
    }

    @ParameterizedTest(name = "search [{0}] in [{1}] -> {2}")
    @CsvSource({
            "tesco,   TESCO STORES 2231,         true",
            "Express, TESCO EXPRESS,             true",
            "pret a,  'Pret A Manger, Station Rd', true",
            "aldi,    TESCO STORES 2231,         false",
            "'  tesco  ', TESCO STORES 2231,     true",
            "Groceries, Shop,                    false"})
    @DisplayName("TC-FLT-04 search finds text inside the description, ignoring case, and only the description")
    void search(String text, String description, boolean expected) {
        assertEquals(expected,
                TransactionFilter.all().search(text).matches(tx("2026-11-02", description, "Groceries")));
    }

    @Test
    @DisplayName("TC-FLT-04 an empty search text is rejected")
    void emptySearch() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> TransactionFilter.all().search("  "));
        assertEquals("Search text is empty", e.getMessage());
    }

    // MC/DC for (month AND category AND search): each condition alone flips the result
    @ParameterizedTest(name = "month={0} category={1} search={2} -> {3}")
    @CsvSource({
            "2026-11-05, Groceries, TESCO STORES, true",
            "2026-10-05, Groceries, TESCO STORES, false",
            "2026-11-05, Transport, TESCO STORES, false",
            "2026-11-05, Groceries, ALDI,         false"})
    @DisplayName("TC-FLT-05 filters combine with AND (FR-12); MC/DC: each condition alone can exclude")
    void combinedWithAnd(String date, String category, String description, boolean expected) {
        TransactionFilter filter = TransactionFilter.all().month(NOV).category(Category.of("Groceries")).search("tesco");

        assertEquals(expected, filter.matches(tx(date, description, category)));
    }

    @Test
    @DisplayName("TC-FLT-05 a filter is immutable: adding a condition returns a new filter")
    void immutable() {
        TransactionFilter all = TransactionFilter.all();
        TransactionFilter nov = all.month(NOV);

        Transaction october = tx("2026-10-05", "Shop", "Groceries");
        assertTrue(all.matches(october));
        assertFalse(nov.matches(october));
    }
}
