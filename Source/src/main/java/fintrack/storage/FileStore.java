package fintrack.storage;

import fintrack.categorisation.CategorisationRule;
import fintrack.categorisation.RuleFactory;
import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;
import fintrack.importer.CsvParser;

import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Saves and loads {@link AppData} as three CSV files in one directory (ADR-007, ARCHITECTURE §4).
 *
 * <p>Save writes all three {@code *.tmp} files first and only then moves each one over its target
 * with an atomic move, so a failure while writing leaves the previous data untouched. Known limitation:
 * a crash between the three moves could leave files from two different saves.
 *
 * <p>Load refuses a corrupt file instead of skipping rows: unlike a bank statement, this file is the
 * user's only copy, and skipping a row would delete it for good at the next auto-save.
 */
public final class FileStore {

    static final String TRANSACTIONS = "transactions.csv";
    static final String RULES = "rules.csv";
    static final String BUDGETS = "budgets.csv";

    private static final List<String> TRANSACTIONS_HEADER =
            List.of("id", "date", "type", "amount", "description", "category", "manual");
    private static final List<String> RULES_HEADER = List.of("type", "arguments", "category");
    private static final List<String> BUDGETS_HEADER = List.of("category", "limit");
    private static final char BOM = 0xFEFF;

    private final Path directory;

    public FileStore(Path directory) {
        this.directory = directory;
    }

    /** True only before FinTrack has ever saved data in this directory. */
    public boolean isFirstRun() {
        return !Files.exists(directory.resolve(TRANSACTIONS))
                && !Files.exists(directory.resolve(RULES))
                && !Files.exists(directory.resolve(BUDGETS));
    }

    /**
     * True if {@code file} is one of the three data files (bug #19: an export over it replaced the user's data).
     * Compares real folders when both exist, so ".." and letter case on Windows do not matter.
     */
    public boolean isDataFile(Path file) throws IOException {
        Path name = file.getFileName();
        Path folder = file.toAbsolutePath().normalize().getParent();
        Path data = directory.toAbsolutePath().normalize();
        if (name == null || folder == null
                || List.of(TRANSACTIONS, RULES, BUDGETS).stream().noneMatch(n -> n.equalsIgnoreCase(name.toString()))) {
            return false;
        }
        return Files.exists(folder) && Files.exists(data) ? Files.isSameFile(folder, data) : folder.equals(data);
    }

    /** Missing directory or files mean a first run and load as empty data. */
    public AppData load() throws IOException {
        Set<String> ids = new HashSet<>();
        List<Transaction> transactions = readRows(TRANSACTIONS, TRANSACTIONS_HEADER, row -> {
            Transaction t = toTransaction(row);
            if (!ids.add(t.id())) {
                throw new IllegalArgumentException("duplicate id " + t.id());
            }
            return t;
        });
        List<CategorisationRule> rules = readRows(RULES, RULES_HEADER, FileStore::toRule);
        Map<Category, Money> budgets = new LinkedHashMap<>();
        readRows(BUDGETS, BUDGETS_HEADER, row -> {
            Map.Entry<Category, Money> budget = toBudget(row);
            if (budgets.putIfAbsent(budget.getKey(), budget.getValue()) != null) {
                throw new IllegalArgumentException("duplicate budget for " + budget.getKey());
            }
            return budget;
        });
        return new AppData(transactions, rules, budgets);
    }

    public void save(AppData data) throws IOException {
        Files.createDirectories(directory);
        Map<String, Path> tmpByTarget = new LinkedHashMap<>();
        try {
            tmpByTarget.put(TRANSACTIONS, writeTmp(TRANSACTIONS, TRANSACTIONS_HEADER, data.transactions().stream()
                    .map(FileStore::toRow).toList()));
            tmpByTarget.put(RULES, writeTmp(RULES, RULES_HEADER, data.rules().stream()
                    .map(r -> Arrays.asList(RuleFactory.toSpec(r))).toList()));
            tmpByTarget.put(BUDGETS, writeTmp(BUDGETS, BUDGETS_HEADER, data.budgets().entrySet().stream()
                    .map(b -> List.of(b.getKey().name(), b.getValue().toString())).toList()));
            for (Map.Entry<String, Path> move : tmpByTarget.entrySet()) {
                // On Windows this fails with AccessDeniedException if another program has the file open
                Files.move(move.getValue(), directory.resolve(move.getKey()),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            for (Path tmp : tmpByTarget.values()) {
                Files.deleteIfExists(tmp);
            }
            throw e;
        }
    }

    private Path writeTmp(String fileName, List<String> header, List<List<String>> rows) throws IOException {
        StringBuilder text = new StringBuilder(CsvParser.formatLine(header)).append('\n');
        for (List<String> row : rows) {
            text.append(CsvParser.formatLine(row)).append('\n');
        }
        Path tmp = directory.resolve(fileName + ".tmp");
        Files.writeString(tmp, text, StandardCharsets.UTF_8);
        return tmp;
    }

    /**
     * Checks the header, then parses every data row. Any problem makes the whole load fail with the
     * file name and line, so nothing is silently dropped.
     */
    private <T> List<T> readRows(String fileName, List<String> header, Function<List<String>, T> parser)
            throws IOException {
        Path file = directory.resolve(fileName);
        if (!Files.exists(file)) {
            return List.of();
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (MalformedInputException e) {
            throw new IOException("Corrupt data in " + fileName + ": not UTF-8 text", e);
        }
        if (lines.isEmpty()) {
            return List.of();
        }
        String first = lines.get(0);
        if (!first.isEmpty() && first.charAt(0) == BOM) {
            first = first.substring(1);
        }
        if (!header.equals(CsvParser.parseLine(first))) {
            throw new IOException("Corrupt data in " + fileName + " line 1: expected header "
                    + String.join(",", header));
        }
        List<T> result = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            try {
                result.add(parser.apply(CsvParser.parseLine(lines.get(i))));
            } catch (RuntimeException e) {
                throw new IOException("Corrupt data in " + fileName + " line " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
        return result;
    }

    private static List<String> toRow(Transaction t) {
        return List.of(t.id(), t.date().toString(), t.type().name(), t.amount().toString(),
                t.description(), t.category().name(), Boolean.toString(t.isManuallyCategorised()));
    }

    private static Transaction toTransaction(List<String> row) {
        requireColumns(row, TRANSACTIONS_HEADER.size());
        return Transaction.restore(row.get(0), LocalDate.parse(row.get(1)), row.get(4), Money.parse(row.get(3)),
                TransactionType.valueOf(row.get(2)), Category.of(row.get(5)), parseFlag(row.get(6)));
    }

    private static CategorisationRule toRule(List<String> row) {
        if (row.size() < 2) {
            throw new IllegalArgumentException("a rule needs a type and a category");
        }
        return RuleFactory.create(row.get(0), row.subList(1, row.size()).toArray(String[]::new));
    }

    private static Map.Entry<Category, Money> toBudget(List<String> row) {
        requireColumns(row, BUDGETS_HEADER.size());
        return Map.entry(Category.of(row.get(0)), Money.parse(row.get(1)));
    }

    private static void requireColumns(List<String> row, int expected) {
        if (row.size() != expected) {
            throw new IllegalArgumentException("expected " + expected + " columns, found " + row.size());
        }
    }

    /** Strict: Boolean.parseBoolean would silently read anything else as false. */
    private static boolean parseFlag(String text) {
        return switch (text) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException("manual must be true or false: " + text);
        };
    }
}
