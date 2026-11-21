package fintrack.importer;

/** A CSV row that could not be imported: its physical line number in the file and why (BR-9). */
public record RowError(int lineNumber, String reason) {
}
