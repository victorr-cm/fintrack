package fintrack.importer;

import fintrack.domain.Transaction;

import java.util.List;

/**
 * Adapter for one bank's CSV layout (ADR-006). A new bank is one new implementation
 * plus one line in {@code App}.
 */
public interface BankCsvFormat {

    /** Short name shown in the import summary. */
    String name();

    /**
     * The header columns this format expects, in order. Authoritative: the importer uses its
     * size to check every row's column count and lists it in the "unknown format" error.
     */
    List<String> header();

    /** True if the file header matches {@link #header()} (trimmed, ignoring case). */
    default boolean supports(List<String> fileHeader) {
        List<String> expected = header();
        if (fileHeader.size() != expected.size()) {
            return false;
        }
        for (int i = 0; i < expected.size(); i++) {
            if (!expected.get(i).equalsIgnoreCase(fileHeader.get(i).trim())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Converts one data row. The importer has already checked the column count.
     *
     * @throws IllegalArgumentException with a short reason if the row is bad
     */
    Transaction toTransaction(List<String> row);
}
