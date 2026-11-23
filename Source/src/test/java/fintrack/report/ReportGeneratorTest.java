package fintrack.report;

import fintrack.budget.BudgetSnapshot;
import fintrack.budget.BudgetStatus;
import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportGeneratorTest {

    private static final YearMonth NOV = YearMonth.of(2026, 11);
    private final ReportGenerator generator = new ReportGenerator();

    private static Transaction tx(String date, TransactionType type, String amount, String category) {
        return Transaction.restore(date + amount + category, LocalDate.parse(date), "x", Money.parse(amount), type,
                Category.of(category), false);
    }

    private static Transaction expense(String date, String amount, String category) {
        return tx(date, TransactionType.EXPENSE, amount, category);
    }

    private static Transaction income(String date, String amount, String category) {
        return tx(date, TransactionType.INCOME, amount, category);
    }

    private static List<String> names(List<CategoryTotal> totals) {
        return totals.stream().map(c -> c.category().name() + " " + c.total()).toList();
    }

    @Test
    @DisplayName("TC-REP-01 income, expenses and net equal the month's transactions to the cent (FR-09)")
    void totals() {
        MonthlyReport r = generator.generate(NOV, List.of(
                income("2026-11-01", "1500.00", "Salary"),
                income("2026-11-15", "320.00", "Uncategorised"),
                expense("2026-11-01", "650.00", "Rent"),
                expense("2026-11-02", "23.45", "Groceries"),
                expense("2026-11-03", "8.90", "Transport")), List.of());

        assertEquals(NOV, r.month());
        assertEquals(Money.parse("1820.00"), r.income());
        assertEquals(Money.parse("682.35"), r.expenses());
        assertEquals(Money.parse("1137.65"), r.net());
    }

    @Test
    @DisplayName("TC-REP-02 category totals are sorted largest first (ties by name) and add up to the totals")
    void categoryTotals() {
        MonthlyReport r = generator.generate(NOV, List.of(
                expense("2026-11-02", "23.45", "Groceries"),
                expense("2026-11-05", "10.00", "Transport"),
                expense("2026-11-07", "14.10", "groceries"),   // same category, other spelling (BR-8)
                expense("2026-11-09", "10.00", "Books"),
                income("2026-11-01", "1500.00", "Salary"),
                income("2026-11-15", "320.00", "Uncategorised")), List.of());

        assertEquals(List.of("Groceries 37.55", "Books 10.00", "Transport 10.00"), names(r.expensesByCategory()));
        assertEquals(List.of("Salary 1500.00", "Uncategorised 320.00"), names(r.incomeByCategory()));
        Money sum = r.expensesByCategory().stream().map(CategoryTotal::total).reduce(Money.ZERO, Money::plus);
        assertEquals(r.expenses(), sum);
    }

    @Test
    @DisplayName("TC-REP-03 transactions of other months are not counted; an empty month gives zeros")
    void onlyTheMonth() {
        List<Transaction> all = List.of(
                expense("2026-10-31", "99.99", "Groceries"),
                expense("2026-11-01", "5.00", "Groceries"),
                expense("2026-11-30", "6.00", "Groceries"),
                income("2026-12-01", "5.00", "Salary"));

        MonthlyReport nov = generator.generate(NOV, all, List.of());
        MonthlyReport sep = generator.generate(YearMonth.of(2026, 9), all, List.of());

        assertEquals(Money.parse("11.00"), nov.expenses());
        assertEquals(Money.ZERO, nov.income());
        assertEquals(Money.ZERO, sep.income());
        assertEquals(Money.ZERO, sep.expenses());
        assertEquals(Money.ZERO, sep.net());
        assertTrue(sep.expensesByCategory().isEmpty());
        assertTrue(sep.incomeByCategory().isEmpty());
    }

    @Test
    @DisplayName("TC-REP-04 net is negative when expenses exceed income; budgets are passed through")
    void negativeNetAndBudgets() {
        BudgetSnapshot groceries = new BudgetSnapshot(Category.of("Groceries"), NOV, Money.parse("20.00"),
                Money.parse("25.50"), BudgetStatus.EXCEEDED);

        MonthlyReport r = generator.generate(NOV, List.of(
                income("2026-11-01", "10.00", "Gifts"),
                expense("2026-11-02", "25.50", "Groceries")), List.of(groceries));

        assertEquals(Money.parse("-15.50"), r.net());
        assertEquals(List.of(groceries), r.budgets());
    }
}
