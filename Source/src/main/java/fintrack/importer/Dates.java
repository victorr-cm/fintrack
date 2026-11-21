package fintrack.importer;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** Strict date parsing shared by the bank formats. */
final class Dates {

    private Dates() {
    }

    /** Parses with a STRICT formatter, so 2026-02-30 is rejected instead of adjusted. */
    static LocalDate parse(String text, DateTimeFormatter strictFormat) {
        try {
            return LocalDate.parse(text.trim(), strictFormat);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("bad date '" + text.trim() + "'", e);
        }
    }
}
