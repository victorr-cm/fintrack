package fintrack;

import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;

import java.time.LocalDate;

/** Shared helpers for building test transactions. */
public final class TestData {

    private TestData() {
    }

    public static Transaction expense(String date, String description, String amount) {
        return Transaction.create(LocalDate.parse(date), description, Money.parse(amount), TransactionType.EXPENSE);
    }

    public static Transaction income(String date, String description, String amount) {
        return Transaction.create(LocalDate.parse(date), description, Money.parse(amount), TransactionType.INCOME);
    }
}
