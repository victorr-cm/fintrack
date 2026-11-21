package fintrack.budget;

import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static fintrack.TestData.expense;
import static fintrack.TestData.income;
import static org.junit.jupiter.api.Assertions.*;

class BudgetTrackerTest {

    private static final Category FOOD = Category.of("Food");
    private static final YearMonth NOV = YearMonth.of(2026, 11);

    private BudgetTracker tracker;
    private final List<BudgetEvent> events = new ArrayList<>();
    private final List<Transaction> txns = new ArrayList<>();

    @BeforeEach
    void setUp() {
        tracker = new BudgetTracker();
        tracker.addListener(events::add);
        tracker.setBudget(FOOD, Money.parse("100"));
    }

    private void spend(String date, String amount) {
        txns.add(expense(date, "food", amount).withAutoCategory(FOOD));
    }

    @Test
    @DisplayName("TC-BTR-01 only expenses in the same month and category count (BR-5)")
    void whatCounts() {
        spend("2026-11-05", "30");
        spend("2026-10-31", "50");                                     // other month
        txns.add(income("2026-11-05", "refund", "40").withAutoCategory(FOOD)); // income
        txns.add(expense("2026-11-05", "bus", "20").withAutoCategory(Category.of("Transport")));
        BudgetSnapshot s = tracker.snapshot(NOV, txns).get(0);
        assertEquals(Money.parse("30"), s.spent());
        assertEquals(Money.parse("70"), s.remaining());
        assertEquals(30, s.percentUsed());
        assertEquals(BudgetStatus.OK, s.status());
    }

    @Test
    @DisplayName("TC-BTR-02 crossing 80% fires one WARNING event")
    void warningFiresOnce() {
        spend("2026-11-01", "50");
        tracker.evaluate(NOV, txns);
        assertTrue(events.isEmpty());
        spend("2026-11-02", "30");
        tracker.evaluate(NOV, txns);
        tracker.evaluate(NOV, txns);                                   // no change: no repeat (BR-6)
        assertEquals(1, events.size());
        assertEquals(BudgetStatus.OK, events.get(0).previous());
        assertEquals(BudgetStatus.WARNING, events.get(0).current());
    }

    @Test
    @DisplayName("TC-BTR-03 escalation WARNING -> EXCEEDED fires a second event")
    void escalation() {
        spend("2026-11-01", "85");
        tracker.evaluate(NOV, txns);
        spend("2026-11-02", "20");
        tracker.evaluate(NOV, txns);
        assertEquals(List.of(BudgetStatus.WARNING, BudgetStatus.EXCEEDED),
                events.stream().map(BudgetEvent::current).toList());
    }

    @Test
    @DisplayName("TC-BTR-04 jumping straight from OK to EXCEEDED fires one event")
    void jumpToExceeded() {
        spend("2026-11-01", "150");
        tracker.evaluate(NOV, txns);
        assertEquals(1, events.size());
        assertEquals(BudgetStatus.OK, events.get(0).previous());
        assertEquals(BudgetStatus.EXCEEDED, events.get(0).current());
    }

    @Test
    @DisplayName("TC-BTR-05 improving is silent, and a later rise alerts again")
    void deEscalationIsSilent() {
        spend("2026-11-01", "90");
        tracker.evaluate(NOV, txns);
        txns.clear();                                                   // e.g. user deleted it
        tracker.evaluate(NOV, txns);
        assertEquals(1, events.size());
        spend("2026-11-03", "95");
        tracker.evaluate(NOV, txns);
        assertEquals(2, events.size());
    }

    @Test
    @DisplayName("TC-BTR-06 each month is tracked separately")
    void monthsAreSeparate() {
        spend("2026-10-10", "90");
        spend("2026-11-10", "90");
        tracker.evaluate(YearMonth.of(2026, 10), txns);
        tracker.evaluate(NOV, txns);
        assertEquals(2, events.size());
    }

    @Test
    @DisplayName("TC-BTR-07 changing a limit resets alert state; removing stops tracking")
    void changeAndRemove() {
        spend("2026-11-01", "90");
        tracker.evaluate(NOV, txns);
        tracker.setBudget(FOOD, Money.parse("95"));
        tracker.evaluate(NOV, txns);
        assertEquals(2, events.size());
        assertTrue(tracker.removeBudget(FOOD));
        assertFalse(tracker.removeBudget(FOOD));
        assertTrue(tracker.evaluate(NOV, txns).isEmpty());
    }

    @Test
    @DisplayName("TC-BTR-08 zero, negative or null limit is rejected")
    void badLimit() {
        assertThrows(IllegalArgumentException.class, () -> tracker.setBudget(FOOD, Money.ZERO));
        assertThrows(IllegalArgumentException.class, () -> tracker.setBudget(FOOD, Money.ofCents(-1)));
        assertThrows(IllegalArgumentException.class, () -> tracker.setBudget(FOOD, null));
    }

    @Test
    @DisplayName("TC-BTR-09 removed listeners are not notified; budgets view is read-only")
    void removeListener() {
        BudgetListener extra = e -> fail("should not be called");
        tracker.addListener(extra);
        tracker.removeListener(extra);
        spend("2026-11-01", "90");
        tracker.evaluate(NOV, txns);
        assertEquals(1, events.size());
        assertThrows(UnsupportedOperationException.class, () -> tracker.budgets().clear());
    }

    @Test
    @DisplayName("TC-BTR-10 console listener prints warning and over-budget messages")
    void printingListener() {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        tracker.addListener(new PrintingBudgetListener(new PrintStream(buffer, true)));
        spend("2026-11-01", "85");
        tracker.evaluate(NOV, txns);
        spend("2026-11-02", "40");
        tracker.evaluate(NOV, txns);
        String out = buffer.toString();
        assertTrue(out.contains("[WARNING] Food (2026-11): 85% of 100.00 used (15.00 left)"), out);
        assertTrue(out.contains("[EXCEEDED] Food (2026-11): 125% of 100.00 used (over by 25.00)"), out);
    }
}
