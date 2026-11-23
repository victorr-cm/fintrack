package fintrack.budget;

import fintrack.domain.Category;
import fintrack.domain.Money;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.DisplayName;

import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.*;

class BudgetSnapshotTest {

    @ParameterizedTest(name = "{0} of 100.00 -> {1}% {2}")
    @CsvSource({
            "79.99,  79,  OK",
            "80.00,  80,  WARNING",
            "99.99,  99,  WARNING",
            "100.00, 100, WARNING",
            "100.01, 101, EXCEEDED",
            "100.40, 101, EXCEEDED",
            "150.00, 150, EXCEEDED"})
    @DisplayName("TC-BUG-22 regression: the shown percentage always agrees with the status (never 100% for EXCEEDED)")
    void percentAgreesWithStatus(String spent, long percent, BudgetStatus status) {
        Money limit = Money.parse("100.00");
        Money used = Money.parse(spent);
        BudgetSnapshot s = new BudgetSnapshot(Category.of("Groceries"), YearMonth.of(2026, 11), limit, used,
                BudgetStatus.of(used, limit));

        assertEquals(status, s.status());
        assertEquals(percent, s.percentUsed());
    }
}
