package fintrack.service;

import fintrack.budget.BudgetEvent;
import fintrack.budget.BudgetSnapshot;
import fintrack.budget.BudgetStatus;
import fintrack.budget.BudgetTracker;
import fintrack.categorisation.CategorisationRule;
import fintrack.categorisation.Categoriser;
import fintrack.categorisation.RuleFactory;
import fintrack.command.CommandHistory;
import fintrack.command.TransactionFilter;
import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;
import fintrack.importer.CsvImporter;
import fintrack.importer.DebitCreditCsvFormat;
import fintrack.importer.GenericCsvFormat;
import fintrack.report.CategoryTotal;
import fintrack.report.CsvReportFormatter;
import fintrack.report.MonthlyReport;
import fintrack.report.TextReportFormatter;
import fintrack.storage.AppData;
import fintrack.storage.FileStore;
import fintrack.storage.InMemoryTransactionRepository;
import fintrack.storage.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class FinanceServiceTest {

    private static final Path GENERIC_SAMPLE = Path.of("samples/nov_generic.csv");
    private static final YearMonth NOV = YearMonth.of(2026, 11);
    private static final Category GROCERIES = Category.of("Groceries");

    @TempDir
    Path dir;

    private TransactionRepository repo;
    private Categoriser categoriser;
    private BudgetTracker budgets;
    private CommandHistory history;
    private FinanceService service;
    private final List<BudgetEvent> events = new ArrayList<>();

    @BeforeEach
    void setUp() {
        service = newService(new InMemoryTransactionRepository(), new FileStore(dir));
    }

    private FinanceService newService(TransactionRepository repository, FileStore store) {
        repo = repository;
        categoriser = new Categoriser();
        budgets = new BudgetTracker();
        history = new CommandHistory();
        FinanceService s = new FinanceService(repo, categoriser, budgets, importer(), store, history);
        s.addBudgetListener(events::add);
        return s;
    }

    private static CsvImporter importer() {
        return new CsvImporter(List.of(new GenericCsvFormat(), new DebitCreditCsvFormat()));
    }

    /** What App.main does at start-up: load the files and rebuild every module from them. */
    private FinanceService reopen() throws IOException {
        AppData data = new FileStore(dir).load();
        Categoriser c = new Categoriser();
        data.rules().forEach(c::addRule);
        BudgetTracker b = new BudgetTracker();
        data.budgets().forEach(b::setBudget);
        TransactionRepository r = new InMemoryTransactionRepository();
        data.transactions().forEach(r::add);
        return new FinanceService(r, c, b, importer(), new FileStore(dir), new CommandHistory());
    }

    private static CategorisationRule keyword(String text, String category) {
        return RuleFactory.create("keyword", text, category);
    }

    private Transaction add(String date, String amount, String description) throws IOException {
        return service.addTransaction(LocalDate.parse(date), TransactionType.EXPENSE, Money.parse(amount), description);
    }

    private List<Transaction> withDescription(String text) {
        return service.transactions().stream().filter(t -> t.description().contains(text)).toList();
    }

    @Test
    @DisplayName("TC-SVC-01 importing the sample: 15 imported, 1 duplicate, 1 bad row; saved to disk")
    void importSample() throws IOException {
        ImportSummary summary = service.importStatement(GENERIC_SAMPLE);

        assertEquals("Generic", summary.formatName());
        assertEquals(15, summary.imported());
        assertEquals(1, summary.duplicates());
        assertEquals(1, summary.errors().size());
        assertEquals(16, summary.errors().get(0).lineNumber());
        assertEquals(15, service.transactions().size());
        assertEquals(15, new FileStore(dir).load().transactions().size());
    }

    @Test
    @DisplayName("TC-SVC-01 importing the same file again imports nothing new (BR-7)")
    void reimportSkipsEverything() throws IOException {
        service.importStatement(GENERIC_SAMPLE);

        ImportSummary again = service.importStatement(GENERIC_SAMPLE);

        assertEquals(0, again.imported());
        assertEquals(16, again.duplicates());
        assertEquals(15, service.transactions().size());
    }

    @Test
    @DisplayName("TC-SVC-02 imported rows are categorised by the rules (FR-05)")
    void importCategorises() throws IOException {
        service.addRule(keyword("tesco", "Groceries"), null);

        service.importStatement(GENERIC_SAMPLE);

        assertEquals(4, withDescription("TESCO").size());
        assertTrue(withDescription("TESCO").stream().allMatch(t -> t.category().equals(GROCERIES)));
        assertEquals(Category.UNCATEGORISED, withDescription("Netflix").get(0).category());
    }

    @Test
    @DisplayName("TC-SVC-03 an import that crosses 80% of a budget fires exactly one WARNING (BR-5, BR-6)")
    void importFiresOneAlert() throws IOException {
        service.addRule(keyword("tesco", "Groceries"), null);
        service.setBudget(GROCERIES, Money.parse("140"), NOV);
        events.clear();

        service.importStatement(GENERIC_SAMPLE);

        assertEquals(1, events.size());
        BudgetEvent event = events.get(0);
        assertEquals(BudgetStatus.WARNING, event.current());
        assertEquals(NOV, event.snapshot().month());
        assertEquals(Money.parse("117.60"), event.snapshot().spent()); // 23.45 + 14.10 + 41.30 + 38.75
    }

    @Test
    @DisplayName("TC-SVC-04 a manual category survives recategoriseAll (BR-4, FR-06)")
    void manualCategorySurvivesRecategorise() throws IOException {
        service.importStatement(GENERIC_SAMPLE);
        Transaction treat = withDescription("TESCO EXPRESS").get(0);
        service.setCategory(treat.id().substring(0, 8), Category.of("Treats"));
        service.addRule(keyword("tesco", "Groceries"), null);

        int changed = service.recategoriseAll();

        assertEquals(3, changed);
        Transaction after = withDescription("TESCO EXPRESS").get(0);
        assertEquals(Category.of("Treats"), after.category());
        assertTrue(after.isManuallyCategorised());
    }

    @ParameterizedTest(name = "[{0}] [{1}]")
    @CsvSource({"2026-11-01, 0.00", "2026-11-01, -5.00"})
    @DisplayName("TC-SVC-05 an invalid add changes and saves nothing (BR-1, BR-10)")
    void invalidAddChangesNothing(String date, String amount) {
        assertThrows(IllegalArgumentException.class, () -> add(date, amount, "Shop"));

        assertTrue(service.transactions().isEmpty());
        assertFalse(Files.exists(dir.resolve("transactions.csv")));
        assertEquals(0, history.size());
    }

    @Test
    @DisplayName("TC-SVC-06 data reloads identically after a restart (FR-11)")
    void restartReloadsEverything() throws IOException {
        service.addRule(keyword("tesco", "Groceries"), null);
        service.setBudget(GROCERIES, Money.parse("200"), NOV);
        service.importStatement(GENERIC_SAMPLE);
        Transaction gift = add("2026-11-21", "45.00", "Gift for Sam");
        service.setCategory(gift.id(), Category.of("Gifts"));

        FinanceService restarted = reopen();

        assertEquals(service.transactions().stream().map(Transaction::toString).toList(),
                restarted.transactions().stream().map(Transaction::toString).toList());
        assertTrue(restarted.transactions().stream()
                .anyMatch(t -> t.id().equals(gift.id()) && t.isManuallyCategorised()));
        assertEquals(List.of("keyword", "tesco", "Groceries"), Arrays.asList(RuleFactory.toSpec(restarted.rules().get(0))));
        assertEquals(Money.parse("200.00"), restarted.budgetStatus(NOV).get(0).limit());
    }

    @Test
    @DisplayName("TC-SVC-07 an ambiguous id prefix gives a clear error and deletes nothing")
    void ambiguousPrefix() {
        repo.add(Transaction.restore("3f2a0000", LocalDate.of(2026, 11, 1), "A", Money.parse("1"),
                TransactionType.EXPENSE, Category.UNCATEGORISED, false));
        repo.add(Transaction.restore("3f770000", LocalDate.of(2026, 11, 2), "B", Money.parse("2"),
                TransactionType.EXPENSE, Category.UNCATEGORISED, false));

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.deleteTransaction("3f"));

        assertEquals("Ambiguous id 3f: 2 matches", e.getMessage());
        assertEquals(2, service.transactions().size());
    }

    @ParameterizedTest(name = "edit {0} = {1}")
    @CsvSource({
            "amount,      12.30",
            "type,        income",
            "description, Corner shop",
            "date,        2026-12-01"})
    @DisplayName("TC-SVC-08 edit changes one field and keeps the id (FR-03)")
    void editOneField(String field, String value) throws IOException {
        Transaction original = add("2026-11-05", "6.25", "Pret A Manger");

        Transaction edited = service.editTransaction(original.id().substring(0, 6), field, value);

        assertEquals(original.id(), edited.id());
        switch (field) {
            case "amount" -> assertEquals(Money.parse("12.30"), edited.amount());
            case "type" -> assertEquals(TransactionType.INCOME, edited.type());
            case "description" -> assertEquals("Corner shop", edited.description());
            default -> assertEquals(LocalDate.of(2026, 12, 1), edited.date());
        }
        assertEquals(1, service.transactions().size());
        assertEquals(edited.toString(), reopen().transactions().get(0).toString());
    }

    @Test
    @DisplayName("TC-SVC-08 an edited description is re-categorised by the rules")
    void editRecategorises() throws IOException {
        service.addRule(keyword("tesco", "Groceries"), null);
        Transaction t = add("2026-11-05", "6.25", "Corner shop");

        Transaction edited = service.editTransaction(t.id(), "description", "TESCO EXPRESS");

        assertEquals(GROCERIES, edited.category());
    }

    @Test
    @DisplayName("TC-SVC-08 moving an expense into a budgeted month alerts for the new month")
    void editDateEvaluatesNewMonth() throws IOException {
        service.addRule(keyword("tesco", "Groceries"), null);
        service.setBudget(GROCERIES, Money.parse("100"), NOV);
        Transaction october = add("2026-10-30", "90.00", "TESCO STORES");
        events.clear();

        service.editTransaction(october.id(), "date", "2026-11-02");

        assertEquals(1, events.size());
        assertEquals(NOV, events.get(0).snapshot().month());
        assertEquals(BudgetStatus.WARNING, events.get(0).current());
    }

    @ParameterizedTest(name = "edit {0} = {1}")
    @CsvSource({
            "colour, red,        'date, amount, description or type'",
            "date,   2026-13-01, bad date",
            "amount, 0,          must be positive",
            "amount, 1.234,      2 decimal",
            "type,   spend,      income or expense"})
    @DisplayName("TC-SVC-08 an invalid edit gives a clear error and changes nothing")
    void invalidEditChangesNothing(String field, String value, String reason) throws IOException {
        Transaction original = add("2026-11-05", "6.25", "Pret A Manger");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.editTransaction(original.id(), field, value));

        assertTrue(e.getMessage().contains(reason), e.getMessage());
        assertEquals(original.toString(), service.transactions().get(0).toString());
    }

    @Test
    @DisplayName("TC-SVC-09 rules are inserted at a priority (0 = first) and listed in order (FR-04)")
    void rulePriorities() throws IOException {
        service.addRule(keyword("uber", "Transport"), null);
        service.addRule(keyword("tesco", "Groceries"), 0);
        service.addRule(keyword("netflix", "Subscriptions"), 2);

        assertEquals(List.of("tesco", "uber", "netflix"),
                service.rules().stream().map(r -> r.arguments()[0]).toList());
        CategorisationRule removed = service.removeRule(0);
        assertEquals("tesco", removed.arguments()[0]);
        assertEquals(2, reopen().rules().size());
    }

    @ParameterizedTest(name = "addRule at {0}")
    @CsvSource({"-1", "3"})
    @DisplayName("TC-SVC-09 a priority outside 0..size is a clear IllegalArgumentException")
    void addRuleOutOfRange(int priority) throws IOException {
        service.addRule(keyword("uber", "Transport"), null);
        service.addRule(keyword("tesco", "Groceries"), null);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.addRule(keyword("netflix", "Subscriptions"), priority));

        assertEquals("Priority must be 0..2: " + priority, e.getMessage());
        assertEquals(2, service.rules().size());
    }

    @ParameterizedTest(name = "removeRule {0}")
    @CsvSource({"-1", "2"})
    @DisplayName("TC-SVC-09 removing a rule that does not exist is a clear IllegalArgumentException")
    void removeRuleOutOfRange(int priority) throws IOException {
        service.addRule(keyword("uber", "Transport"), null);
        service.addRule(keyword("tesco", "Groceries"), null);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.removeRule(priority));

        assertEquals("No rule at priority " + priority + " (rules are 0..1)", e.getMessage());
        assertEquals(2, service.rules().size());
    }

    @Test
    @DisplayName("TC-SVC-10 setting a budget evaluates the given month and can alert (UC-04)")
    void setBudgetAlerts() throws IOException {
        service.addRule(keyword("tesco", "Groceries"), null);
        add("2026-11-02", "85.00", "TESCO STORES");

        service.setBudget(GROCERIES, Money.parse("100"), NOV);

        assertEquals(1, events.size());
        assertEquals(BudgetStatus.WARNING, events.get(0).current());
        List<BudgetSnapshot> status = service.budgetStatus(NOV);
        assertEquals(Money.parse("85.00"), status.get(0).spent());
        assertEquals(85, status.get(0).percentUsed());
    }

    @Test
    @DisplayName("TC-SVC-10 an invalid limit is rejected; removing reports whether a budget existed")
    void budgetValidationAndRemoval() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> service.setBudget(GROCERIES, Money.ZERO, NOV));
        assertTrue(service.budgetStatus(NOV).isEmpty());

        service.setBudget(GROCERIES, Money.parse("100"), NOV);
        assertTrue(service.removeBudget(Category.of("groceries")));
        assertFalse(service.removeBudget(GROCERIES));
        assertTrue(reopen().budgetStatus(NOV).isEmpty());
    }

    /** Everything a change could touch, as text: transactions (with manual flag), rules and budgets. */
    private String state() {
        return service.transactions().stream().map(t -> t + " manual=" + t.isManuallyCategorised()).toList()
                + " " + service.rules().stream().map(r -> Arrays.asList(RuleFactory.toSpec(r))).toList()
                + " " + budgets.budgets();
    }

    /** Replaces the data directory with a plain file, so every later save fails with an IOException. */
    private static void blockSaving(Path data) throws IOException {
        try (Stream<Path> files = Files.list(data)) {
            for (Path file : files.toList()) {
                Files.delete(file);
            }
        }
        Files.delete(data);
        Files.writeString(data, "a file where the data directory should be");
    }

    @Test
    @DisplayName("TC-SVC-11 when saving fails, every kind of change is undone and no alert fires (BR-10, decision F1)")
    void failedSaveRollsBackEveryChange() throws IOException {
        Path data = dir.resolve("data");
        service = newService(new InMemoryTransactionRepository(), new FileStore(data));
        service.addRule(keyword("tesco", "Groceries"), null);
        service.setBudget(GROCERIES, Money.parse("100"), NOV);
        Transaction tesco = add("2026-11-02", "70.00", "TESCO STORES");   // 70%: OK
        Transaction netflix = add("2026-11-03", "10.99", "NETFLIX.COM");  // Uncategorised
        service.addRule(keyword("netflix", "Subscriptions"), null);       // recategorise would now change it
        events.clear();
        int pushed = history.size();
        String before = state();
        blockSaving(data);

        List<Executable> changes = List.of(
                () -> add("2026-11-04", "20.00", "TESCO EXPRESS"),              // would reach 90%: WARNING
                () -> service.editTransaction(tesco.id(), "amount", "95.00"),     // would reach 95%: WARNING
                () -> service.editTransaction(tesco.id(), "date", "2026-12-02"),
                () -> service.deleteTransaction(netflix.id()),
                () -> service.setCategory(tesco.id(), Category.of("Treats")),
                () -> service.recategoriseAll(),
                () -> service.addRule(keyword("uber", "Transport"), 0),
                () -> service.removeRule(0),
                () -> service.setBudget(GROCERIES, Money.parse("50"), NOV),       // would be EXCEEDED
                () -> service.removeBudget(GROCERIES),
                () -> service.importStatement(GENERIC_SAMPLE));
        for (Executable change : changes) {
            assertThrows(IOException.class, change);
            assertEquals(before, state());
        }
        assertTrue(events.isEmpty());
        assertEquals(pushed, history.size());
    }

    @Test
    @DisplayName("TC-SVC-13 the report of the imported sample matches the hand-computed totals (FR-09)")
    void reportOfSample() throws IOException {
        service.addRule(keyword("tesco", "Groceries"), null);
        service.addRule(keyword("sainsbury", "Groceries"), null);
        service.setBudget(GROCERIES, Money.parse("180"), NOV);
        service.importStatement(GENERIC_SAMPLE);

        MonthlyReport report = service.report(NOV);

        assertEquals(Money.parse("1820.00"), report.income());    // 1500.00 + 320.00
        assertEquals(Money.parse("894.52"), report.expenses());   // 13 expense rows, bad row and duplicate excluded
        assertEquals(Money.parse("925.48"), report.net());
        assertEquals(new CategoryTotal(GROCERIES, Money.parse("149.40")), report.expensesByCategory().get(1));
        assertEquals(Money.parse("149.40"), report.budgets().get(0).spent());
    }

    @Test
    @DisplayName("TC-SVC-13 export writes the chosen format, refuses to overwrite unless allowed, and changes no data")
    void exportReport() throws IOException {
        add("2026-11-02", "23.45", "TESCO STORES");
        Path file = dir.resolve("report.csv");
        int pushed = history.size();

        service.exportReport(NOV, file, new CsvReportFormatter(), false);

        assertTrue(service.exportFileExists(file));
        assertTrue(Files.readString(file).contains("2026-11,summary,expenses,23.45,,,"));
        assertThrows(IllegalArgumentException.class,
                () -> service.exportReport(NOV, file, new TextReportFormatter(), false));
        service.exportReport(NOV, file, new TextReportFormatter(), true);
        assertTrue(Files.readString(file).startsWith("Report 2026-11"));
        assertEquals(pushed, history.size());
    }

    @Test
    @DisplayName("TC-FLT-06 find on the imported sample: November, Groceries, 'tesco' gives the 4 TESCO rows (UC-09)")
    void findOnSample() throws IOException {
        service.addRule(keyword("tesco", "Groceries"), null);
        service.addRule(keyword("sainsbury", "Groceries"), null);
        service.importStatement(GENERIC_SAMPLE);

        List<Transaction> found = service.find(
                TransactionFilter.all().month(NOV).category(GROCERIES).search("tesco"));

        assertEquals(List.of("23.45", "14.10", "41.30", "38.75"),
                found.stream().map(t -> t.amount().toString()).toList());
        assertEquals(15, service.find(TransactionFilter.all()).size());
    }

    @Test
    @DisplayName("TC-BUG-19 regression: export refuses the data files, so a report can never replace the user's data")
    void exportRefusesDataFolder() throws IOException {
        add("2026-11-01", "5.00", "Shop");
        Path dataFile = dir.resolve("transactions.csv");

        IllegalArgumentException checked = assertThrows(IllegalArgumentException.class,
                () -> service.exportFileExists(dataFile));
        IllegalArgumentException written = assertThrows(IllegalArgumentException.class,
                () -> service.exportReport(NOV, dataFile, new CsvReportFormatter(), true));

        assertTrue(checked.getMessage().startsWith("Cannot export over FinTrack's data file transactions.csv"), checked.getMessage());
        assertEquals(checked.getMessage(), written.getMessage());
        assertEquals(1, reopen().transactions().size(), "the data file is intact");
        assertFalse(service.exportFileExists(dir.resolve("..").resolve("outside.csv")));
    }

    @Test
    @DisplayName("TC-BUG-24 regression: 'Uncategorised' is reserved, so categorise cannot lock it as manual")
    void uncategorisedIsReserved() throws IOException {
        service.addRule(keyword("tesco", "Groceries"), null);
        Transaction tesco = add("2026-11-01", "3.00", "tesco run");
        assertEquals(GROCERIES, tesco.category());

        assertThrows(IllegalArgumentException.class,
                () -> service.setCategory(tesco.id(), Category.of("Uncategorised")));

        Transaction after = repo.findById(tesco.id()).orElseThrow();
        assertFalse(after.isManuallyCategorised(), "a reserved category must not lock the transaction");
        assertEquals(GROCERIES, after.category(), "the automatic category is kept");
        assertEquals(0, service.recategoriseAll(), "the rule can still apply: nothing to change");
    }

    @Test
    @DisplayName("TC-BUG-21 regression: rules, manual categories and budgets reuse the first spelling (BR-8)")
    void firstSpellingIsKept() throws IOException {
        service.addRule(keyword("aaa", "Food"), null);
        service.addRule(keyword("bbb", "food"), null);
        Transaction b = add("2026-11-02", "6.00", "bbb shop");
        Transaction c = add("2026-11-03", "7.00", "ccc shop");

        Transaction manual = service.setCategory(c.id(), Category.of("FOOD"));
        service.setBudget(Category.of("fOoD"), Money.parse("100"), NOV);

        assertEquals("Food", service.rules().get(1).category().name());
        assertEquals("Food", repo.findById(b.id()).orElseThrow().category().name());
        assertEquals("Food", manual.category().name());
        assertEquals("Food", service.budgetStatus(NOV).get(0).category().name());
        assertEquals("Food", service.knownSpelling(Category.of("FOOD")).name());
        assertEquals("Travel", service.knownSpelling(Category.of("Travel")).name(), "new names keep their spelling");
    }

    @Test
    @DisplayName("TC-UND-03 undo of an add removes it, saves, and returns what was undone (UC-08)")
    void undoAdd() throws IOException {
        add("2026-11-21", "45.00", "Gift for Sam");

        String undone = service.undo();

        assertTrue(undone.startsWith("add 2026-11-21 EXPENSE 45.00 Gift for Sam"), undone);
        assertTrue(service.transactions().isEmpty());
        assertTrue(reopen().transactions().isEmpty(), "the undo was saved");
    }

    @Test
    @DisplayName("TC-UND-04 repeated undo walks back through every kind of change to the exact earlier state (FR-13)")
    void repeatedUndoWalksBack() throws IOException {
        List<String> states = new ArrayList<>();
        states.add(state());
        Transaction tesco = add("2026-11-02", "70.00", "TESCO STORES");
        states.add(state());
        Transaction netflix = add("2026-11-03", "10.99", "NETFLIX.COM");
        states.add(state());
        service.addRule(keyword("tesco", "Groceries"), null);
        states.add(state());
        service.recategoriseAll();
        states.add(state());
        service.setBudget(GROCERIES, Money.parse("100"), NOV);
        states.add(state());
        service.editTransaction(tesco.id(), "amount", "95.00");
        states.add(state());
        service.setCategory(netflix.id(), Category.of("Subscriptions"));
        states.add(state());
        service.removeRule(0);
        states.add(state());
        service.removeBudget(GROCERIES);
        states.add(state());
        service.deleteTransaction(netflix.id());

        for (int i = states.size() - 1; i >= 0; i--) {
            service.undo();
            assertEquals(states.get(i), state(), "after undoing back to step " + i);
        }
        assertFalse(service.canUndo());
    }

    @Test
    @DisplayName("TC-UND-05 undo of an import removes all imported rows, so the file can be imported again")
    void undoImport() throws IOException {
        service.importStatement(GENERIC_SAMPLE);

        service.undo();

        assertTrue(service.transactions().isEmpty());
        assertEquals(15, service.importStatement(GENERIC_SAMPLE).imported());
    }

    @Test
    @DisplayName("TC-UND-06 with nothing to undo, canUndo is false and undo explains why")
    void nothingToUndo() {
        assertFalse(service.canUndo());

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.undo());

        assertEquals("Nothing to undo", e.getMessage());
    }

    @Test
    @DisplayName("TC-UND-07 if saving fails during undo, the change is kept and can still be undone (BR-10)")
    void failedSaveDuringUndoKeepsChange() throws IOException {
        Path data = dir.resolve("data");
        service = newService(new InMemoryTransactionRepository(), new FileStore(data));
        add("2026-11-21", "45.00", "Gift for Sam");
        String before = state();
        blockSaving(data);

        assertThrows(IOException.class, () -> service.undo());

        assertEquals(before, state());
        assertTrue(service.canUndo());

        Files.delete(data);              // saving works again
        Files.createDirectory(data);
        service.undo();
        assertTrue(service.transactions().isEmpty(), "the retried undo succeeds");
    }

    @Test
    @DisplayName("TC-UND-08 undo re-evaluates budgets like any change, so add-undo-add alerts again (BR-6)")
    void undoReevaluatesBudgets() throws IOException {
        service.addRule(keyword("tesco", "Groceries"), null);
        service.setBudget(GROCERIES, Money.parse("100"), NOV);

        add("2026-11-02", "120.00", "TESCO STORES");
        assertEquals(1, events.size());                 // OK -> EXCEEDED
        service.undo();
        assertEquals(1, events.size());                 // back to OK: better, so no alert
        add("2026-11-02", "120.00", "TESCO STORES");
        assertEquals(2, events.size(), "a real OK -> EXCEEDED escalation must alert again");
        assertEquals(BudgetStatus.EXCEEDED, events.get(1).current());
    }

    @Test
    @DisplayName("TC-UND-08 undoing a delete that brings spending back over 80% alerts")
    void undoOfDeleteCanAlert() throws IOException {
        service.addRule(keyword("tesco", "Groceries"), null);
        service.setBudget(GROCERIES, Money.parse("100"), NOV);
        Transaction t = add("2026-11-02", "90.00", "TESCO STORES");
        service.deleteTransaction(t.id());
        events.clear();

        service.undo();

        assertEquals(1, events.size());
        assertEquals(BudgetStatus.WARNING, events.get(0).current());
        assertFalse(reopen().canUndo(), "the history is not saved across restarts (ADR-008)");
    }

    @Test
    @DisplayName("TC-SVC-12 delete and setCategory are saved, and every change is pushed to the history")
    void deleteAndSetCategory() throws IOException {
        Transaction a = add("2026-11-01", "5.00", "Shop A");
        Transaction b = add("2026-11-02", "6.00", "Shop B");

        Transaction categorised = service.setCategory(a.id(), Category.of("Treats"));
        Transaction deleted = service.deleteTransaction(b.id());

        assertTrue(categorised.isManuallyCategorised());
        assertEquals(b.id(), deleted.id());
        List<Transaction> reloaded = reopen().transactions();
        assertEquals(1, reloaded.size());
        assertEquals(Category.of("Treats"), reloaded.get(0).category());
        assertEquals(4, history.size());
    }
}
