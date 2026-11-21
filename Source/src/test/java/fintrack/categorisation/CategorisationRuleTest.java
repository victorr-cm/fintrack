package fintrack.categorisation;

import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.TransactionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static fintrack.TestData.expense;
import static fintrack.TestData.income;
import static org.junit.jupiter.api.Assertions.*;

class CategorisationRuleTest {

    private static final Category GROCERIES = Category.of("Groceries");
    private static final Category SALARY = Category.of("Salary");

    @ParameterizedTest(name = "\"{0}\" matches={1}")
    @CsvSource({"TESCO STORES 123, true", "tesco express, true", "Card payment Tesco, true", "Sainsbury's, false"})
    @DisplayName("TC-RUL-01 keyword rule matches anywhere, ignoring case")
    void keywordMatching(String description, boolean matches) {
        KeywordRule rule = new KeywordRule(" Tesco ", GROCERIES);
        Category expected = matches ? GROCERIES : Category.UNCATEGORISED;
        assertEquals(expected, rule.apply(expense("2026-11-01", description, "5")));
    }

    @Test
    @DisplayName("TC-RUL-02 keyword rule rejects a blank keyword")
    void blankKeyword() {
        assertThrows(IllegalArgumentException.class, () -> new KeywordRule("  ", GROCERIES));
    }

    // Boundary values around [1000.00, 5000.00]
    @ParameterizedTest(name = "{0} -> matches={1}")
    @CsvSource({"999.99, false", "1000.00, true", "1000.01, true", "4999.99, true", "5000.00, true", "5000.01, false"})
    @DisplayName("TC-RUL-03 amount rule boundaries are inclusive")
    void amountBoundaries(String amount, boolean matches) {
        AmountRangeRule rule = new AmountRangeRule(TransactionType.INCOME, Money.parse("1000"), Money.parse("5000"), SALARY);
        assertEquals(matches ? SALARY : Category.UNCATEGORISED, rule.apply(income("2026-11-25", "ACME LTD", amount)));
    }

    @Test
    @DisplayName("TC-RUL-04 amount rule ignores transactions of the other type")
    void amountTypeMustMatch() {
        AmountRangeRule rule = new AmountRangeRule(TransactionType.INCOME, Money.parse("1000"), Money.parse("5000"), SALARY);
        assertEquals(Category.UNCATEGORISED, rule.apply(expense("2026-11-25", "Laptop", "2000")));
    }

    @Test
    @DisplayName("TC-RUL-05 amount rule rejects min > max and negative min")
    void amountValidation() {
        assertThrows(IllegalArgumentException.class,
                () -> new AmountRangeRule(TransactionType.EXPENSE, Money.parse("10"), Money.parse("5"), GROCERIES));
        assertThrows(IllegalArgumentException.class,
                () -> new AmountRangeRule(TransactionType.EXPENSE, Money.parse("-1"), Money.parse("5"), GROCERIES));
    }

    @Test
    @DisplayName("TC-RUL-06 chain passes on until a rule matches, else Uncategorised")
    void chainOfResponsibility() {
        CategorisationRule first = new KeywordRule("tesco", GROCERIES);
        first.linkWith(new KeywordRule("netflix", Category.of("Subscriptions")))
             .linkWith(new KeywordRule("uber", Category.of("Transport")));
        assertEquals(Category.of("Transport"), first.apply(expense("2026-11-02", "UBER *TRIP", "9")));
        assertEquals(Category.UNCATEGORISED, first.apply(expense("2026-11-02", "Cinema", "9")));
    }

    @Test
    @DisplayName("TC-RUL-07 describe() is readable for the CLI")
    void describe() {
        assertEquals("keyword \"tesco\" -> Groceries", new KeywordRule("Tesco", GROCERIES).describe());
        assertEquals("amount INCOME 1000.00..5000.00 -> Salary",
                new AmountRangeRule(TransactionType.INCOME, Money.parse("1000"), Money.parse("5000"), SALARY).describe());
    }
}
