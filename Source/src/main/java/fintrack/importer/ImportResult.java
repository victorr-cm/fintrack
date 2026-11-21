package fintrack.importer;

import fintrack.domain.Transaction;

import java.util.List;

/** What one file produced: the detected format, the rows that parsed and the rows that did not. */
public record ImportResult(String formatName, List<Transaction> transactions, List<RowError> errors) {

    public ImportResult {
        transactions = List.copyOf(transactions);
        errors = List.copyOf(errors);
    }
}
