package fintrack.categorisation;

import fintrack.domain.Category;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RuleFactoryTest {

    @Test
    @DisplayName("TC-FAC-01 creates a keyword rule, type is case-insensitive")
    void keyword() {
        CategorisationRule rule = RuleFactory.create("KEYWORD", "tesco", "Groceries");
        assertInstanceOf(KeywordRule.class, rule);
        assertEquals(Category.of("Groceries"), rule.category());
    }

    @Test
    @DisplayName("TC-FAC-02 creates an amount rule")
    void amount() {
        CategorisationRule rule = RuleFactory.create("amount", "income", "1000", "5000", "Salary");
        assertInstanceOf(AmountRangeRule.class, rule);
    }

    @Test
    @DisplayName("TC-FAC-03 rejects unknown type, missing type and wrong argument count")
    void invalid() {
        assertThrows(IllegalArgumentException.class, () -> RuleFactory.create("regex", "x", "y"));
        assertThrows(IllegalArgumentException.class, () -> RuleFactory.create(null, "x", "y"));
        assertThrows(IllegalArgumentException.class, () -> RuleFactory.create("keyword", "tesco"));
        assertThrows(IllegalArgumentException.class, () -> RuleFactory.create("amount", "income", "1", "Salary"));
    }

    @Test
    @DisplayName("TC-FAC-04 rejects a bad transaction type in an amount rule")
    void badType() {
        assertThrows(IllegalArgumentException.class, () -> RuleFactory.create("amount", "refund", "1", "2", "X"));
    }

    @Test
    @DisplayName("TC-FAC-05 toSpec round-trips through create (used by storage)")
    void roundTrip() {
        CategorisationRule original = RuleFactory.create("amount", "EXPENSE", "0.01", "9.99", "Snacks");
        String[] spec = RuleFactory.toSpec(original);
        assertArrayEquals(new String[] {"amount", "EXPENSE", "0.01", "9.99", "Snacks"}, spec);
        String[] args = java.util.Arrays.copyOfRange(spec, 1, spec.length);
        assertEquals(original.describe(), RuleFactory.create(spec[0], args).describe());
    }
}
