package fintrack.categorisation;

import fintrack.domain.Category;
import fintrack.domain.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static fintrack.TestData.expense;
import static org.junit.jupiter.api.Assertions.*;

class CategoriserTest {

    private static final Category GROCERIES = Category.of("Groceries");
    private static final Category FUEL = Category.of("Fuel");

    private Categoriser categoriser;

    @BeforeEach
    void setUp() {
        categoriser = new Categoriser();
    }

    @Test
    @DisplayName("TC-CTG-01 no rules: everything is Uncategorised")
    void noRules() {
        assertEquals(Category.UNCATEGORISED, categoriser.categorise(expense("2026-11-01", "Tesco", "5")).category());
    }

    @Test
    @DisplayName("TC-CTG-02 first matching rule wins (BR-3)")
    void priorityOrder() {
        categoriser.addRule(new KeywordRule("tesco", GROCERIES));
        categoriser.addRule(new KeywordRule("petrol", FUEL));
        // "TESCO PETROL" matches both; the higher-priority rule decides.
        assertEquals(GROCERIES, categoriser.suggest(expense("2026-11-01", "TESCO PETROL", "40")));
        categoriser.addRule(0, new KeywordRule("petrol", FUEL));
        assertEquals(FUEL, categoriser.suggest(expense("2026-11-01", "TESCO PETROL", "40")));
    }

    // MC/DC for categorise(): outcome changes iff (not manual) AND (suggestion differs from current)
    @Test
    @DisplayName("TC-CTG-03 MC/DC: manual category is never overwritten (BR-4)")
    void manualIsKept() {
        categoriser.addRule(new KeywordRule("tesco", GROCERIES));
        Transaction manual = expense("2026-11-01", "Tesco", "5").withManualCategory(Category.of("Gifts"));
        assertSame(manual, categoriser.categorise(manual));
    }

    @Test
    @DisplayName("TC-CTG-04 MC/DC: auto transaction gets the new category")
    void autoIsUpdated() {
        categoriser.addRule(new KeywordRule("tesco", GROCERIES));
        Transaction result = categoriser.categorise(expense("2026-11-01", "Tesco", "5"));
        assertEquals(GROCERIES, result.category());
        assertFalse(result.isManuallyCategorised());
    }

    @Test
    @DisplayName("TC-CTG-05 MC/DC: unchanged category returns the same instance")
    void unchangedIsSameInstance() {
        categoriser.addRule(new KeywordRule("tesco", GROCERIES));
        Transaction already = expense("2026-11-01", "Tesco", "5").withAutoCategory(GROCERIES);
        assertSame(already, categoriser.categorise(already));
    }

    @Test
    @DisplayName("TC-CTG-06 removing a rule re-links the chain")
    void removeRule() {
        categoriser.addRule(new KeywordRule("tesco", GROCERIES));
        categoriser.addRule(new KeywordRule("shell", FUEL));
        CategorisationRule removed = categoriser.removeRule(0);
        assertEquals(GROCERIES, removed.category());
        assertEquals(1, categoriser.rules().size());
        assertEquals(Category.UNCATEGORISED, categoriser.suggest(expense("2026-11-01", "Tesco", "5")));
        assertEquals(FUEL, categoriser.suggest(expense("2026-11-01", "Shell", "5")));
    }

    @Test
    @DisplayName("TC-CTG-07 removing the only rule leaves an empty chain")
    void removeLastRule() {
        categoriser.addRule(new KeywordRule("tesco", GROCERIES));
        categoriser.removeRule(0);
        assertEquals(Category.UNCATEGORISED, categoriser.suggest(expense("2026-11-01", "Tesco", "5")));
    }

    @Test
    @DisplayName("TC-CTG-08 invalid priorities are rejected")
    void badPriority() {
        assertThrows(IndexOutOfBoundsException.class, () -> categoriser.removeRule(0));
        assertThrows(IndexOutOfBoundsException.class, () -> categoriser.addRule(1, new KeywordRule("x", FUEL)));
        assertThrows(IndexOutOfBoundsException.class, () -> categoriser.addRule(-1, new KeywordRule("x", FUEL)));
    }

    @Test
    @DisplayName("TC-CTG-09 categoriseAll keeps order and the rule list is read-only")
    void categoriseAll() {
        categoriser.addRule(new KeywordRule("tesco", GROCERIES));
        List<Transaction> result = categoriser.categoriseAll(List.of(
                expense("2026-11-01", "Tesco", "5"), expense("2026-11-02", "Cinema", "9")));
        assertEquals(List.of(GROCERIES, Category.UNCATEGORISED), result.stream().map(Transaction::category).toList());
        assertThrows(UnsupportedOperationException.class, () -> categoriser.rules().clear());
    }
}
