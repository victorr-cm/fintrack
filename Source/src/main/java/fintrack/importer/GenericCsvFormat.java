package fintrack.importer;

import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Header {@code Date,Description,Amount}; ISO dates ({@code yyyy-MM-dd}).
 * A negative amount is an expense, a positive one income, zero is a bad row (BR-1).
 */
public final class GenericCsvFormat implements BankCsvFormat {

    private static final List<String> HEADER = List.of("Date", "Description", "Amount");

    @Override
    public String name() {
        return "Generic";
    }

    @Override
    public List<String> header() {
        return HEADER;
    }

    @Override
    public Transaction toTransaction(List<String> row) {
        // ISO_LOCAL_DATE already resolves STRICTly
        LocalDate date = Dates.parse(row.get(0), DateTimeFormatter.ISO_LOCAL_DATE);
        Money signed = Money.parse(row.get(2));
        if (signed.equals(Money.ZERO)) {
            throw new IllegalArgumentException("amount is zero");
        }
        TransactionType type = signed.isNegative() ? TransactionType.EXPENSE : TransactionType.INCOME;
        Money amount = signed.isNegative() ? Money.ZERO.minus(signed) : signed;
        return Transaction.create(date, row.get(1), amount, type);
    }
}
