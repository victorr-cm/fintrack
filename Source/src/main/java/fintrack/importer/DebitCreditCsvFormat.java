package fintrack.importer;

import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.List;

/**
 * Header {@code Date,Details,Debit,Credit}; dates {@code dd/MM/yyyy}.
 * Exactly one of Debit (expense) or Credit (income) must be filled.
 */
public final class DebitCreditCsvFormat implements BankCsvFormat {

    private static final List<String> HEADER = List.of("Date", "Details", "Debit", "Credit");
    // "uuuu", not "yyyy": with STRICT resolving, "yyyy" (year-of-era) would reject every date
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    @Override
    public String name() {
        return "Debit/Credit";
    }

    @Override
    public List<String> header() {
        return HEADER;
    }

    @Override
    public Transaction toTransaction(List<String> row) {
        LocalDate date = Dates.parse(row.get(0), DATE);
        String debit = row.get(2).trim();
        String credit = row.get(3).trim();
        if (debit.isEmpty() == credit.isEmpty()) {
            throw new IllegalArgumentException("exactly one of Debit or Credit must be filled");
        }
        boolean isDebit = !debit.isEmpty();
        Money amount = Money.parse(isDebit ? debit : credit);
        TransactionType type = isDebit ? TransactionType.EXPENSE : TransactionType.INCOME;
        return Transaction.create(date, row.get(1), amount, type);
    }
}
