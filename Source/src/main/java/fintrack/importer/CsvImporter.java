package fintrack.importer;

import fintrack.domain.Transaction;

import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Reads a bank CSV, detects its format from the header and converts every row (UC-01).
 * Bad rows are skipped and reported with their line number (BR-9). Duplicate detection
 * is not done here: it needs the stored transactions, so it belongs to the service (BR-7).
 */
public final class CsvImporter {

    private static final char BOM = '\uFEFF';

    private final List<BankCsvFormat> formats;

    public CsvImporter(List<BankCsvFormat> formats) {
        this.formats = List.copyOf(formats);
    }

    /**
     * @throws IllegalArgumentException if the file is empty or its header matches no known format
     * @throws IOException              if the file cannot be read
     */
    public ImportResult read(Path file) throws IOException {
        if (Files.isDirectory(file)) {
            // Bug #23: reading a folder fails with an IOException whose message is only the path
            throw new IllegalArgumentException(file + " is a folder; give the path of a CSV file");
        }
        List<String> lines = readUtf8(file);
        int headerIndex = firstNonBlank(lines);
        if (headerIndex < 0) {
            throw new IllegalArgumentException("File is empty: " + file.getFileName());
        }
        BankCsvFormat format = detect(parseHeader(line(lines, headerIndex)));

        List<Transaction> transactions = new ArrayList<>();
        List<RowError> errors = new ArrayList<>();
        for (int i = headerIndex + 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            int lineNumber = i + 1;
            try {
                transactions.add(toTransaction(format, CsvParser.parseLine(line)));
            } catch (IllegalArgumentException | ArithmeticException e) {
                // ArithmeticException: negating Long.MIN_VALUE cents in a format
                errors.add(new RowError(lineNumber, e.getMessage()));
            }
        }
        return new ImportResult(format.name(), transactions, errors);
    }

    private static List<String> readUtf8(Path file) throws IOException {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (MalformedInputException e) {
            throw new IllegalArgumentException("File is not UTF-8 text: " + file.getFileName()
                    + ". Save it as 'CSV UTF-8' and import it again.", e);
        }
    }

    private static List<String> parseHeader(String line) {
        try {
            return CsvParser.parseLine(line);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Bad header line: " + e.getMessage(), e);
        }
    }

    private Transaction toTransaction(BankCsvFormat format, List<String> row) {
        int expected = format.header().size();
        if (row.size() != expected) {
            throw new IllegalArgumentException("expected " + expected + " columns, found " + row.size());
        }
        return format.toTransaction(row);
    }

    private BankCsvFormat detect(List<String> header) {
        return formats.stream()
                .filter(f -> f.supports(header))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown CSV format. Supported headers: " + formats.stream()
                                .map(f -> String.join(",", f.header()))
                                .collect(Collectors.joining(" | "))));
    }

    /** The line at {@code index}, without the byte-order mark Excel puts at the start of a file. */
    private static String line(List<String> lines, int index) {
        String line = lines.get(index);
        return index == 0 && !line.isEmpty() && line.charAt(0) == BOM ? line.substring(1) : line;
    }

    private static int firstNonBlank(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            if (!line(lines, i).isBlank()) {
                return i;
            }
        }
        return -1;
    }
}
