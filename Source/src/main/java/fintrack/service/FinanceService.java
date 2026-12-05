package fintrack.service;

import fintrack.budget.BudgetEvent;
import fintrack.budget.BudgetListener;
import fintrack.budget.BudgetSnapshot;
import fintrack.budget.BudgetStatus;
import fintrack.budget.BudgetTracker;
import fintrack.categorisation.CategorisationRule;
import fintrack.categorisation.Categoriser;
import fintrack.categorisation.RuleFactory;
import fintrack.command.CommandHistory;
import fintrack.command.TransactionFilter;
import fintrack.command.UndoableCommand;
import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;
import fintrack.importer.CsvImporter;
import fintrack.importer.ImportResult;
import fintrack.report.MonthlyReport;
import fintrack.report.ReportFormatter;
import fintrack.report.ReportGenerator;
import fintrack.storage.AppData;
import fintrack.storage.FileStore;
import fintrack.storage.InMemoryTransactionRepository;
import fintrack.storage.ReportFile;
import fintrack.storage.TransactionRepository;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Facade: the only class the CLI talks to (ADR-002). Every change follows one pipeline, in {@link #run}:
 * execute the change as an {@link UndoableCommand} → evaluate budgets → save → push to history → publish alerts.
 * If saving fails the command is undone, so a failed command changes nothing in memory or on disk (BR-10),
 * and no alert is shown for a change that was not kept.
 */
public final class FinanceService {

    private final TransactionRepository repo;
    private final Categoriser categoriser;
    private final BudgetTracker budgets;
    private final CsvImporter importer;
    private final FileStore store;
    private final CommandHistory history;
    private final ReportGenerator reports = new ReportGenerator(); // stateless, so not injected

    public FinanceService(TransactionRepository repo, Categoriser categoriser, BudgetTracker budgets,
                          CsvImporter importer, FileStore store, CommandHistory history) {
        this.repo = Objects.requireNonNull(repo, "repo");
        this.categoriser = Objects.requireNonNull(categoriser, "categoriser");
        this.budgets = Objects.requireNonNull(budgets, "budgets");
        this.importer = Objects.requireNonNull(importer, "importer");
        this.store = Objects.requireNonNull(store, "store");
        this.history = Objects.requireNonNull(history, "history");
    }

    // ---- transactions ------------------------------------------------------------------------------

    /**
     * UC-01: reads the file, skips duplicates of stored rows and of earlier rows in the same file (BR-7),
     * categorises the rest and adds them as one undoable change.
     *
     * @throws IllegalArgumentException if the file is empty or its format is unknown (nothing is imported)
     */
    public ImportSummary importStatement(Path file) throws IOException {
        ImportResult result = importer.read(file);
        // A scratch repository reuses the single BR-7 implementation for duplicates inside the file
        TransactionRepository batch = new InMemoryTransactionRepository();
        int duplicates = 0;
        for (Transaction t : result.transactions()) {
            if (repo.containsDuplicateOf(t) || batch.containsDuplicateOf(t)) {
                duplicates++;
            } else {
                batch.add(categoriser.categorise(t));
            }
        }
        List<Transaction> added = batch.findAll();
        if (!added.isEmpty()) {
            run(command("import " + added.size() + " rows from " + file.getFileName(),
                    () -> added.forEach(repo::add),
                    () -> added.forEach(t -> repo.remove(t.id()))),
                    monthsOf(added));
        }
        return new ImportSummary(result.formatName(), added.size(), duplicates, result.errors());
    }

    /** FR-03. Invalid input (amount ≤ 0, more than 2 decimals, empty description) throws before anything changes. */
    public Transaction addTransaction(LocalDate date, TransactionType type, Money amount, String description)
            throws IOException {
        Transaction t = categoriser.categorise(Transaction.create(date, description, amount, type));
        run(command("add " + t, () -> repo.add(t), () -> repo.remove(t.id())), Set.of(t.month()));
        return t;
    }

    /**
     * FR-03. {@code field} is date, amount, description or type. The id, the category and the manual flag are
     * kept; an automatic category is recomputed because the rules may now match differently.
     */
    public Transaction editTransaction(String idPrefix, String field, String value) throws IOException {
        Transaction old = repo.findByIdPrefix(idPrefix);
        Transaction edited = categoriser.categorise(withField(old, field, value));
        run(command("edit " + shortId(old.id()) + " " + field, () -> repo.replace(edited), () -> repo.replace(old)),
                monthsOf(List.of(old, edited)));
        return edited;
    }

    public Transaction deleteTransaction(String idPrefix) throws IOException {
        Transaction t = repo.findByIdPrefix(idPrefix);
        run(command("delete " + t, () -> repo.remove(t.id()), () -> repo.add(t)), Set.of(t.month()));
        return t;
    }

    /** FR-06: the category is locked against later rules (BR-4). */
    public Transaction setCategory(String idPrefix, Category category) throws IOException {
        if (Category.UNCATEGORISED.equals(Objects.requireNonNull(category, "category"))) {
            throw new IllegalArgumentException(
                    "Uncategorised is reserved; choose a real category, e.g. categorise <id> Groceries");
        }
        Transaction old = repo.findByIdPrefix(idPrefix);
        Transaction updated = old.withManualCategory(knownSpelling(category));
        run(command("categorise " + shortId(old.id()) + " " + category, () -> repo.replace(updated), () -> repo.replace(old)),
                Set.of(old.month()));
        return updated;
    }

    public List<Transaction> transactions() {
        return repo.findAll();
    }

    /** BR-8: the spelling already in use for this category (budgets, then rules, then transactions), else its own. */
    public Category knownSpelling(Category category) {
        return Stream.of(
                        budgets.budgets().keySet().stream(),
                        categoriser.rules().stream().map(CategorisationRule::category),
                        repo.findAll().stream().map(Transaction::category))
                .flatMap(known -> known)
                .filter(category::equals) // Category.equals ignores case
                .findFirst()
                .orElse(category);
    }

    /** FR-12 / UC-09: the transactions matching the filter, oldest first like {@link #transactions()}. */
    public List<Transaction> find(TransactionFilter filter) {
        return repo.findAll().stream().filter(filter::matches).toList();
    }

    // ---- rules -------------------------------------------------------------------------------------

    /** FR-04. {@code priorityOrNull} is 0-based (0 = tried first); null adds the rule last. */
    public void addRule(CategorisationRule newRule, Integer priorityOrNull) throws IOException {
        CategorisationRule rule = withKnownSpelling(Objects.requireNonNull(newRule, "rule"));
        int size = categoriser.rules().size();
        int priority = priorityOrNull == null ? size : priorityOrNull;
        if (priority < 0 || priority > size) {
            // Categoriser would throw IndexOutOfBoundsException, which the CLI must never see
            throw new IllegalArgumentException("Priority must be 0.." + size + ": " + priority);
        }
        run(command("add rule " + rule.describe(),
                () -> categoriser.addRule(priority, rule),
                () -> categoriser.removeRule(priority)), Set.of());
    }

    public CategorisationRule removeRule(int priority) throws IOException {
        int size = categoriser.rules().size();
        if (size == 0) {
            throw new IllegalArgumentException("There are no rules");
        }
        if (priority < 0 || priority >= size) {
            throw new IllegalArgumentException(
                    "No rule at priority " + priority + " (rules are 0.." + (size - 1) + ")");
        }
        CategorisationRule removed = categoriser.rules().get(priority);
        run(command("remove rule " + removed.describe(),
                () -> categoriser.removeRule(priority),
                () -> categoriser.addRule(priority, removed)), Set.of());
        return removed;
    }

    public List<CategorisationRule> rules() {
        return categoriser.rules();
    }

    /** FR-05: re-applies the rules to every transaction not categorised by hand. Returns how many changed. */
    public int recategoriseAll() throws IOException {
        List<Transaction> before = new ArrayList<>();
        List<Transaction> after = new ArrayList<>();
        for (Transaction t : repo.findAll()) {
            Transaction c = categoriser.categorise(t);
            if (c != t) { // categorise returns the same instance when nothing changes
                before.add(t);
                after.add(c);
            }
        }
        if (!after.isEmpty()) {
            run(command("recategorise " + after.size() + (after.size() == 1 ? " transaction" : " transactions"),
                    () -> after.forEach(repo::replace),
                    () -> before.forEach(repo::replace)), monthsOf(after));
        }
        return after.size();
    }

    // ---- budgets -----------------------------------------------------------------------------------

    /**
     * FR-07. {@code currentMonth} comes from the CLI (the only layer allowed to read the clock) and is the
     * month evaluated for an alert (UC-04).
     */
    public void setBudget(Category newCategory, Money limit, YearMonth currentMonth) throws IOException {
        Category category = knownSpelling(newCategory);
        Money old = budgets.budgets().get(category);
        run(command("budget " + category + " " + limit,
                () -> budgets.setBudget(category, limit),
                () -> restoreBudget(category, old)), Set.of(currentMonth));
    }

    /** @return false if the category had no budget (nothing changes) */
    public boolean removeBudget(Category category) throws IOException {
        Money old = budgets.budgets().get(category);
        if (old == null) {
            return false;
        }
        int position = new ArrayList<>(budgets.budgets().keySet()).indexOf(category);
        run(command("remove budget " + category,
                () -> budgets.removeBudget(category),
                () -> budgets.restoreBudget(category, old, position)), Set.of());
        return true;
    }

    public List<BudgetSnapshot> budgetStatus(YearMonth month) {
        return budgets.snapshot(month, repo.findAll());
    }

    public void addBudgetListener(BudgetListener listener) {
        budgets.addListener(listener);
    }

    // ---- reports -----------------------------------------------------------------------------------

    /** FR-09 / UC-05. */
    public MonthlyReport report(YearMonth month) {
        List<Transaction> all = repo.findAll();
        return reports.generate(month, all, budgets.snapshot(month, all));
    }

    /**
     * Called by the CLI before asking to overwrite, so a refused target is reported without a question.
     *
     * @throws IllegalArgumentException if the file is one of the data files (bug #19)
     */
    public boolean exportFileExists(Path file) throws IOException {
        requireExportTarget(file);
        return ReportFile.exists(file);
    }

    /** FR-10 / UC-07. Not a data change, so it is not undoable and saves nothing. */
    public void exportReport(YearMonth month, Path file, ReportFormatter formatter, boolean overwrite)
            throws IOException {
        requireExportTarget(file);
        ReportFile.write(file, formatter.format(report(month)), overwrite);
    }

    private void requireExportTarget(Path file) throws IOException {
        if (store.isDataFile(file)) {
            throw new IllegalArgumentException("Cannot export over FinTrack's data file " + file.getFileName()
                    + "; choose another file, e.g. report.csv");
        }
    }

    public boolean canUndo() {
        return history.size() > 0;
    }

    /**
     * FR-13 / UC-08: reverses the last change and saves; returns what was undone. Same guarantee as {@link #run}:
     * if saving fails, the change is re-applied and stays undoable (BR-10). Like any change, it then evaluates the
     * budgets of the months it touched, so BR-6 behaves the same after an undo as after a delete.
     *
     * @throws IllegalArgumentException if there is nothing to undo
     */
    public String undo() throws IOException {
        UndoableCommand last = history.pop().orElseThrow(() -> new IllegalArgumentException("Nothing to undo"));
        Map<YearMonth, Map<Category, BudgetStatus>> previousStatuses = budgets.statusHistory();
        try {
            last.undo();
        } catch (RuntimeException e) {
            history.push(last); // nothing was reversed, so it can still be undone
            throw e;
        }
        List<BudgetEvent> events = last instanceof Recorded recorded ? prepareEvents(recorded.months()) : List.of();
        try {
            save();
        } catch (IOException | RuntimeException e) {
            try {
                last.execute();
                budgets.restoreStatusHistory(previousStatuses);
                history.push(last);
            } catch (RuntimeException redoFailure) {
                e.addSuppressed(redoFailure); // state unknown: do not offer to undo it again
            }
            throw e;
        }
        budgets.publish(events);
        return last.description();
    }

    // ---- the pipeline ------------------------------------------------------------------------------

    private void run(UndoableCommand command, Set<YearMonth> affectedMonths) throws IOException {
        // Inputs are validated before the command is built, so execute() does not fail halfway: single changes
        // throw before mutating, and batches (import, recategorise) only add fresh ids or replace existing ones.
        // Undoing after a failed execute() would be unsafe (e.g. it would remove a rule that was never added).
        Map<YearMonth, Map<Category, BudgetStatus>> previousStatuses = budgets.statusHistory();
        command.execute();
        List<BudgetEvent> events = prepareEvents(affectedMonths);
        try {
            save();
        } catch (IOException | RuntimeException e) {
            try {
                command.undo();
                budgets.restoreStatusHistory(previousStatuses);
            } catch (RuntimeException undoFailure) {
                e.addSuppressed(undoFailure); // keep the original save error visible
            }
            throw e;
        }
        history.push(new Recorded(command, Set.copyOf(affectedMonths)));
        budgets.publish(events);
    }

    private List<BudgetEvent> prepareEvents(Set<YearMonth> months) {
        List<BudgetEvent> events = new ArrayList<>();
        for (YearMonth month : months) {
            events.addAll(budgets.prepareEvents(month, repo.findAll()));
        }
        return events;
    }

    /** A command as kept in the history, with the months it touched, so an undo can evaluate the same months. */
    private record Recorded(UndoableCommand command, Set<YearMonth> months) implements UndoableCommand {
        @Override
        public void execute() {
            command.execute();
        }

        @Override
        public void undo() {
            command.undo();
        }

        @Override
        public String description() {
            return command.description();
        }
    }

    private void save() throws IOException {
        store.save(new AppData(repo.findAll(), categoriser.rules(), budgets.budgets(), budgets.statusHistory()));
    }

    /** The same rule with the category spelled as already in use (BR-8), rebuilt through the factory. */
    private CategorisationRule withKnownSpelling(CategorisationRule rule) {
        Category spelled = knownSpelling(rule.category());
        if (spelled.name().equals(rule.category().name())) {
            return rule;
        }
        String[] spec = RuleFactory.toSpec(rule);
        spec[spec.length - 1] = spelled.name();
        return RuleFactory.create(spec[0], Arrays.copyOfRange(spec, 1, spec.length));
    }

    private void restoreBudget(Category category, Money old) {
        if (old == null) {
            budgets.removeBudget(category);
        } else {
            budgets.setBudget(category, old);
        }
    }

    /** The id as the user sees it in 'list': its first 8 characters (#69). */
    private static String shortId(String id) {
        return id.length() <= 8 ? id : id.substring(0, 8);
    }

    private static UndoableCommand command(String description, Runnable execute, Runnable undo) {
        return new UndoableCommand() {
            @Override
            public void execute() {
                execute.run();
            }

            @Override
            public void undo() {
                undo.run();
            }

            @Override
            public String description() {
                return description;
            }
        };
    }

    private static Set<YearMonth> monthsOf(List<Transaction> transactions) {
        Set<YearMonth> months = new LinkedHashSet<>();
        transactions.forEach(t -> months.add(t.month()));
        return months;
    }

    // ---- edit parsing ------------------------------------------------------------------------------

    private static Transaction withField(Transaction t, String field, String value) {
        LocalDate date = t.date();
        Money amount = t.amount();
        String description = t.description();
        TransactionType type = t.type();
        switch (field.trim().toLowerCase(Locale.ROOT)) {
            case "date" -> date = parseDate(value);
            case "amount" -> amount = Money.parse(value);
            case "description" -> description = value;
            case "type" -> type = parseType(value);
            default -> throw new IllegalArgumentException(
                    "Unknown field '" + field + "'. Use date, amount, description or type");
        }
        return Transaction.restore(t.id(), date, description, amount, type, t.category(), t.isManuallyCategorised());
    }

    private static LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("bad date '" + text.trim() + "' (use yyyy-mm-dd)", e);
        }
    }

    private static TransactionType parseType(String text) {
        return switch (text.trim().toLowerCase(Locale.ROOT)) {
            case "income" -> TransactionType.INCOME;
            case "expense" -> TransactionType.EXPENSE;
            default -> throw new IllegalArgumentException("Type must be income or expense: " + text);
        };
    }
}
