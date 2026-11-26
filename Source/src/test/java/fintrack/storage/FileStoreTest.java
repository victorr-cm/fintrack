package fintrack.storage;

import fintrack.budget.BudgetStatus;
import fintrack.categorisation.CategorisationRule;
import fintrack.categorisation.RuleFactory;
import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class FileStoreTest {

    @TempDir
    Path dir;

    private static Transaction tx(String id, String date, String description, String amount, TransactionType type,
                                  Category category, boolean manual) {
        return Transaction.restore(id, LocalDate.parse(date), description, Money.parse(amount), type, category, manual);
    }

    /** Transaction.equals compares ids only, so compare every stored field. */
    private static void assertSameTransactions(List<Transaction> expected, List<Transaction> actual) {
        assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) {
            Transaction e = expected.get(i);
            Transaction a = actual.get(i);
            assertEquals(e.id(), a.id());
            assertEquals(e.date(), a.date());
            assertEquals(e.type(), a.type());
            assertEquals(e.amount(), a.amount());
            assertEquals(e.description(), a.description());
            assertEquals(e.category().name(), a.category().name());
            assertEquals(e.isManuallyCategorised(), a.isManuallyCategorised());
        }
    }

    private static List<List<String>> specs(List<CategorisationRule> rules) {
        return rules.stream().map(r -> Arrays.asList(RuleFactory.toSpec(r))).toList();
    }

    private static AppData sample() {
        List<Transaction> transactions = List.of(
                tx("3f2a9c", "2026-11-02", "TESCO STORES 2231", "23.45", TransactionType.EXPENSE,
                        Category.of("Groceries"), false),
                tx("7b11e0", "2026-11-01", "Student Loan Payment", "1500.00", TransactionType.INCOME,
                        Category.of("Salary"), true));
        List<CategorisationRule> rules = List.of(
                RuleFactory.create("keyword", "tesco", "Groceries"),
                RuleFactory.create("amount", "INCOME", "1000", "5000", "Salary"));
        Map<Category, Money> budgets = new LinkedHashMap<>();
        budgets.put(Category.of("Groceries"), Money.parse("200"));
        budgets.put(Category.of("Transport"), Money.parse("50.50"));
        return new AppData(transactions, rules, budgets,
                Map.of(YearMonth.of(2026, 11), Map.of(Category.of("Groceries"), BudgetStatus.WARNING)));
    }

    @Test
    @DisplayName("TC-STO-01 save then load returns the same transactions, rules and budgets")
    void roundTrip() throws IOException {
        AppData saved = sample();
        new FileStore(dir).save(saved);

        AppData loaded = new FileStore(dir).load();

        assertSameTransactions(saved.transactions(), loaded.transactions());
        assertEquals(specs(saved.rules()), specs(loaded.rules()));
        assertEquals(saved.budgets(), loaded.budgets());
        assertEquals(saved.budgetStatuses(), loaded.budgetStatuses());
    }

    @Test
    @DisplayName("TC-STO-02 first run: a missing or empty directory loads as empty data")
    void firstRun() throws IOException {
        AppData missing = new FileStore(dir.resolve("does-not-exist")).load();
        AppData emptyDir = new FileStore(dir).load();

        for (AppData data : List.of(missing, emptyDir)) {
            assertTrue(data.transactions().isEmpty());
            assertTrue(data.rules().isEmpty());
            assertTrue(data.budgets().isEmpty());
        }
    }

    @Test
    @DisplayName("TC-STO-02 save creates the data directory if it does not exist")
    void saveCreatesDirectory() throws IOException {
        Path nested = dir.resolve("fintrack-data");
        new FileStore(nested).save(sample());

        assertEquals(2, new FileStore(nested).load().transactions().size());
    }

    @Test
    @DisplayName("TC-STO-03 commas and quotes in descriptions and category names survive")
    void commasAndQuotesSurvive() throws IOException {
        Transaction tricky = tx("a1", "2026-11-05", "Pret A Manger, \"Station\" Rd", "6.25",
                TransactionType.EXPENSE, Category.of("Food, drink"), false);
        Map<Category, Money> budgets = Map.of(Category.of("Food, drink"), Money.parse("80"));
        new FileStore(dir).save(new AppData(List.of(tricky), List.of(), budgets));

        AppData loaded = new FileStore(dir).load();

        assertSameTransactions(List.of(tricky), loaded.transactions());
        assertEquals(Money.parse("80"), loaded.budgets().get(Category.of("Food, drink")));
    }

    @Test
    @DisplayName("TC-STO-04 rules load in the same priority order (BR-3)")
    void ruleOrderPreserved() throws IOException {
        List<CategorisationRule> rules = List.of(
                RuleFactory.create("keyword", "uber", "Transport"),
                RuleFactory.create("amount", "EXPENSE", "500", "2000", "Rent"),
                RuleFactory.create("keyword", "tesco", "Groceries"));
        new FileStore(dir).save(new AppData(List.of(), rules, Map.of()));

        assertEquals(List.of(
                List.of("keyword", "uber", "Transport"),
                List.of("amount", "EXPENSE", "500.00", "2000.00", "Rent"),
                List.of("keyword", "tesco", "Groceries")), specs(new FileStore(dir).load().rules()));
    }

    @Test
    @DisplayName("TC-STO-12 the files have exactly the agreed format (ARCHITECTURE §4, decision S4)")
    void fileFormat() throws IOException {
        new FileStore(dir).save(sample());

        assertEquals(List.of(
                "id,date,type,amount,description,category,manual",
                "3f2a9c,2026-11-02,EXPENSE,23.45,TESCO STORES 2231,Groceries,false",
                "7b11e0,2026-11-01,INCOME,1500.00,Student Loan Payment,Salary,true"),
                Files.readAllLines(dir.resolve("transactions.csv")));
        assertEquals(List.of(
                "type,arguments,category",
                "keyword,tesco,Groceries",
                "amount,INCOME,1000.00,5000.00,Salary"),
                Files.readAllLines(dir.resolve("rules.csv")));
        assertEquals(List.of("category,limit,statuses", "Groceries,200.00,2026-11:WARNING", "Transport,50.50,"),
                Files.readAllLines(dir.resolve("budgets.csv")));
    }

    @Test
    @DisplayName("TC-STO-14 the old two-column budget file remains readable")
    void oldBudgetFormatRemainsReadable() throws IOException {
        Files.writeString(dir.resolve("budgets.csv"), "category,limit\nGroceries,200.00\n");

        AppData loaded = new FileStore(dir).load();

        assertEquals(Map.of(Category.of("Groceries"), Money.parse("200")), loaded.budgets());
        assertTrue(loaded.budgetStatuses().isEmpty());
    }

    @Test
    @DisplayName("TC-STO-13 a failed save keeps the previous files and leaves no .tmp behind (BR-10)")
    void failedSaveKeepsPreviousData() throws IOException {
        FileStore store = new FileStore(dir);
        store.save(sample());
        Files.createDirectory(dir.resolve("budgets.csv.tmp")); // writing this tmp file will now fail

        assertThrows(IOException.class, () -> store.save(AppData.empty()));

        Files.delete(dir.resolve("budgets.csv.tmp"));
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(Set.of("transactions.csv", "rules.csv", "budgets.csv"),
                    files.map(p -> p.getFileName().toString()).collect(Collectors.toSet()));
        }
        assertEquals(2, store.load().transactions().size());
    }

    @Test
    @DisplayName("TC-STO-12 a byte-order mark before the header is accepted")
    void bomBeforeHeader() throws IOException {
        Files.writeString(dir.resolve("budgets.csv"), (char) 0xFEFF + "category,limit\nGroceries,200.00\n",
                StandardCharsets.UTF_8);

        assertEquals(Money.parse("200"), new FileStore(dir).load().budgets().get(Category.of("Groceries")));
    }

    @Test
    @DisplayName("TC-STO-09 save leaves no .tmp files and a later save replaces the earlier one")
    void atomicSaveReplaces() throws IOException {
        FileStore store = new FileStore(dir);
        store.save(sample());
        store.save(new AppData(sample().transactions().subList(0, 1), List.of(), Map.of()));

        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(Set.of("transactions.csv", "rules.csv", "budgets.csv"),
                    files.map(p -> p.getFileName().toString()).collect(Collectors.toSet()));
        }
        AppData loaded = store.load();
        assertEquals(1, loaded.transactions().size());
        assertTrue(loaded.rules().isEmpty());
        assertTrue(loaded.budgets().isEmpty());
    }

    @Test
    @DisplayName("TC-STO-10 a corrupt transactions file is refused with the file name and line")
    void corruptTransactionsFile() throws IOException {
        Files.writeString(dir.resolve("transactions.csv"), String.join("\n",
                "id,date,type,amount,description,category,manual",
                "a1,2026-11-01,EXPENSE,1.00,Shop,Uncategorised,false",
                "a2,not-a-date,EXPENSE,1.00,Shop,Uncategorised,false"), StandardCharsets.UTF_8);

        IOException e = assertThrows(IOException.class, () -> new FileStore(dir).load());
        assertTrue(e.getMessage().contains("transactions.csv"), e.getMessage());
        assertTrue(e.getMessage().contains("line 3"), e.getMessage());
    }

    @ParameterizedTest(name = "{0} line {2}: {3}")
    @CsvSource(delimiter = '|', value = {
            "rules.csv        | type,arguments,category;regex,^tes,Groceries                        | 2 | Unknown rule type",
            "budgets.csv      | category,limit;Groceries,abc                                        | 2 | Not a valid amount",
            "budgets.csv      | category,limit;Groceries,10;groceries,20                            | 3 | duplicate budget",
            "budgets.csv      | Groceries,200.00                                                    | 1 | expected header",
            "transactions.csv | id,date,type,amount,description,category,manual;a1,2026-11-01,EXPENSE,1.00,Shop,X | 2 | expected 7 columns",
            "transactions.csv | id,date,type,amount,description,category,manual;a1,2026-11-01,EXPENSE,1.00,Shop,X,TRUE | 2 | manual must be true or false",
            "transactions.csv | id,date,type,amount,description,category,manual;a1,2026-11-01,SPEND,1.00,Shop,X,false | 2 | SPEND",
            "transactions.csv | id,date,type,amount,description,category,manual;a1,2026-11-01,EXPENSE,1.00,A,X,false;a1,2026-11-02,EXPENSE,2.00,B,X,false | 3 | duplicate id"})
    @DisplayName("TC-STO-10 corrupt files are refused with the file name, line and reason (decision S1)")
    void corruptFilesAreRefused(String file, String content, int line, String reason) throws IOException {
        Files.writeString(dir.resolve(file), content.replace(';', '\n'), StandardCharsets.UTF_8);

        IOException e = assertThrows(IOException.class, () -> new FileStore(dir).load());
        assertTrue(e.getMessage().contains(file + " line " + line), e.getMessage());
        assertTrue(e.getMessage().contains(reason), e.getMessage());
    }

    @Test
    @DisplayName("TC-STO-11 the manual flag and Uncategorised survive a round trip (BR-4)")
    void manualFlagAndUncategorised() throws IOException {
        List<Transaction> transactions = List.of(
                tx("m1", "2026-11-01", "Gift", "10.00", TransactionType.INCOME, Category.of("Gifts"), true),
                tx("u1", "2026-11-02", "Unknown", "3.00", TransactionType.EXPENSE, Category.UNCATEGORISED, false));
        new FileStore(dir).save(new AppData(transactions, List.of(), Map.of()));

        List<Transaction> loaded = new FileStore(dir).load().transactions();

        assertSameTransactions(transactions, loaded);
        assertSame(Category.UNCATEGORISED, loaded.get(1).category());
    }
}
