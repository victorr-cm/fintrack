package fintrack.budget;

import fintrack.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class BudgetStatusTest {

    // Boundary value analysis on a 200.00 limit: 80% = 160.00, 100% = 200.00
    @ParameterizedTest(name = "spent {0} of 200.00 -> {1}")
    @CsvSource({
            "0.00, OK", "159.99, OK",
            "160.00, WARNING", "160.01, WARNING", "199.99, WARNING", "200.00, WARNING",
            "200.01, EXCEEDED", "999.00, EXCEEDED"})
    @DisplayName("TC-BST-01 thresholds at exactly 80% and above 100% (BR-5)")
    void boundaries(String spent, BudgetStatus expected) {
        assertEquals(expected, BudgetStatus.of(Money.parse(spent), Money.parse("200")));
    }

    @Test
    @DisplayName("TC-BST-02 threshold is exact for limits not divisible by 5 (no rounding)")
    void exactArithmetic() {
        // 80% of 0.99 is 0.792: 0.79 is below it, 0.80 is above it
        assertEquals(BudgetStatus.OK, BudgetStatus.of(Money.parse("0.79"), Money.parse("0.99")));
        assertEquals(BudgetStatus.WARNING, BudgetStatus.of(Money.parse("0.80"), Money.parse("0.99")));
    }

    @Test
    @DisplayName("TC-BST-03 zero or negative limit is rejected")
    void badLimit() {
        assertThrows(IllegalArgumentException.class, () -> BudgetStatus.of(Money.ZERO, Money.ZERO));
        assertThrows(IllegalArgumentException.class, () -> BudgetStatus.of(Money.ZERO, Money.ofCents(-100)));
    }

    @Test
    @DisplayName("TC-BST-04 isWorseThan orders OK < WARNING < EXCEEDED")
    void ordering() {
        assertTrue(BudgetStatus.WARNING.isWorseThan(BudgetStatus.OK));
        assertTrue(BudgetStatus.EXCEEDED.isWorseThan(BudgetStatus.WARNING));
        assertFalse(BudgetStatus.OK.isWorseThan(BudgetStatus.WARNING));
        assertFalse(BudgetStatus.WARNING.isWorseThan(BudgetStatus.WARNING));
    }
}
