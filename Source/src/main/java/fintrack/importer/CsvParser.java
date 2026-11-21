package fintrack.importer;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Minimal RFC 4180 line parser and formatter. Splitting on "," is not enough:
 * {@code "Pret A Manger, Station Rd"} is one field (TC-IMP-03).
 *
 * <p>Works on one line at a time, so a quoted field spanning several lines of a
 * file is not supported (known limitation; bank exports do not produce them).
 */
public final class CsvParser {

    private CsvParser() {
    }

    /**
     * Splits one line into fields. Quotes are removed, {@code ""} inside quotes
     * becomes {@code "}, and fields are not trimmed.
     *
     * @throws IllegalArgumentException if a quote is never closed
     */
    public static List<String> parseLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c != '"') {
                    field.append(c);
                } else if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else {
                    inQuotes = false;
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        if (inQuotes) {
            throw new IllegalArgumentException("unclosed quote");
        }
        fields.add(field.toString());
        return fields;
    }

    /**
     * Joins fields with commas, quoting only fields that contain a comma, quote or line break.
     * Files are read line by line, so callers that write files must not pass fields containing
     * line breaks (in FinTrack none can occur: the CLI and the importer are line-based).
     */
    public static String formatLine(List<String> fields) {
        return fields.stream().map(CsvParser::quoteIfNeeded).collect(Collectors.joining(","));
    }

    private static String quoteIfNeeded(String field) {
        if (field.contains(",") || field.contains("\"") || field.contains("\n") || field.contains("\r")) {
            return "\"" + field.replace("\"", "\"\"") + "\"";
        }
        return field;
    }
}
