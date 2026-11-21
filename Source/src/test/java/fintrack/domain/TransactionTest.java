package fintrack.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static fintrack.TestData.expense;
import static org.junit.jupiter.api.Assertions.*;

class TransactionTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 3);

    @Test
    @DisplayName("TC-TXN-01 new transaction is uncategorised, not manual, with an id")
    void createDefaults() {
        Transaction t = expense("2026-11-03", " Tesco Express ", "12.50");
        assertEquals(Category.UNCATEGORISED, t.category());
        assertFalse(t.isManuallyCategorised());
        assertFalse(t.id().isBlank());
        assertEquals("Tesco Express", t.description());
        assertEquals(YearMonth.of(2026, 11), t.month());
        assertTrue(t.isExpense());
    }

    @Test
    @DisplayName("TC-TXN-02 zero or negative amount is rejected (BR-1)")
    void amountMustBePositive() {
        assertThrows(IllegalArgumentException.class,
                () -> Transaction.create(DAY, "x", Money.ZERO, TransactionType.EXPENSE));
        assertThrows(IllegalArgumentException.class,
                () -> Transaction.create(DAY, "x", Money.ofCents(-1), TransactionType.EXPENSE));
    }

    @Test
    @DisplayName("TC-TXN-03 blank description and null fields are rejected")
    void requiredFields() {
        assertThrows(IllegalArgumentException.class,
                () -> Transaction.create(DAY, "  ", Money.ofCents(1), TransactionType.EXPENSE));
        assertThrows(NullPointerException.class,
                () -> Transaction.create(null, "x", Money.ofCents(1), TransactionType.EXPENSE));
    }

    @Test
    @DisplayName("TC-TXN-04 with... methods copy, keep the id and set the manual flag")
    void copies() {
        Transaction t = expense("2026-11-03", "Tesco", "1");
        Transaction auto = t.withAutoCategory(Category.of("Groceries"));
        Transaction manual = auto.withManualCategory(Category.of("Gifts"));
        assertEquals(Category.UNCATEGORISED, t.category());
        assertFalse(auto.isManuallyCategorised());
        assertTrue(manual.isManuallyCategorised());
        assertEquals(t, manual);
        assertEquals(t.id(), manual.id());
    }

    @Test
    @DisplayName("TC-TXN-05 restore rebuilds every stored field")
    void restore() {
        Transaction t = Transaction.restore("id-1", DAY, "Rent", Money.parse("700"),
                TransactionType.EXPENSE, Category.of("Housing"), true);
        assertEquals("id-1", t.id());
        assertEquals(Category.of("Housing"), t.category());
        assertTrue(t.isManuallyCategorised());
        assertTrue(t.toString().contains("Rent"));
    }
}
