package fintrack.categorisation;

import fintrack.budget.BudgetTracker;
import fintrack.command.CommandHistory;
import fintrack.domain.Category;
import fintrack.domain.Transaction;
import fintrack.importer.CsvImporter;
import fintrack.importer.DebitCreditCsvFormat;
import fintrack.importer.GenericCsvFormat;
import fintrack.service.FinanceService;
import fintrack.storage.FileStore;
import fintrack.storage.InMemoryTransactionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Goal G1 evidence (issue #49): a raw statement is at least 80% categorised once 10 rules exist.
 *
 * <p>The rules are defined here rather than read from {@code App.STARTER_RULES}, following the
 * existing test convention, so this package test does not reach up into {@code App} (no upward
 * dependency). The sample imports 15 rows (1 bad row, 1 duplicate skipped), so the count is over
 * the 15 stored transactions.
 */
class G1CategorisationTest {

    private static final Path GENERIC_SAMPLE = Path.of("samples/nov_generic.csv");

    /** The 7 starter rules from App (seeded into the categoriser exactly as a first run would). */
    private static final List<List<String>> STARTER_RULES = List.of(
            List.of("keyword", "tesco", "Groceries"),
            List.of("keyword", "sainsbury", "Groceries"),
            List.of("keyword", "uber", "Transport"),
            List.of("keyword", "train", "Transport"),
            List.of("keyword", "netflix", "Subscriptions"),
            List.of("keyword", "spotify", "Subscriptions"),
            List.of("amount", "INCOME", "1000", "5000", "Salary"));

    /** The 3 extra rules a user adds to reach the 10-rule target of G1. */
    private static final List<List<String>> EXTRA_RULES = List.of(
            List.of("keyword", "rent", "Housing"),
            List.of("keyword", "pret", "Eating Out"),
            List.of("keyword", "amazon", "Shopping"));

    @TempDir
    Path dir;

    @Test
    @DisplayName("TC-G1-01 with the 7 starter rules, 11 of 15 sample rows are categorised (73%)")
    void starterRulesCategoriseMostRows() throws IOException {
        FinanceService service = serviceWith(STARTER_RULES);

        service.importStatement(GENERIC_SAMPLE);
        List<Transaction> all = service.transactions();
        long categorised = categorisedCount(all);

        assertEquals(15, all.size());
        assertEquals(11, categorised);
    }

    @Test
    @DisplayName("TC-G1-02 with 10 rules, at least 80% of the sample month is categorised (G1)")
    void tenRulesReachGoalG1() throws IOException {
        FinanceService service = serviceWith(STARTER_RULES);
        service.importStatement(GENERIC_SAMPLE);

        for (List<String> spec : EXTRA_RULES) {
            service.addRule(
                    RuleFactory.create(spec.get(0), spec.subList(1, spec.size()).toArray(String[]::new)), null);
        }
        service.recategoriseAll();

        List<Transaction> all = service.transactions();
        long categorised = categorisedCount(all);

        assertEquals(15, all.size());
        assertEquals(14, categorised);
        assertTrue(categorised * 100 >= all.size() * 80,
                "G1: " + categorised + " of " + all.size() + " categorised is below 80%");
    }

    /** Builds a service whose categoriser already holds the given rules (no import yet). */
    private FinanceService serviceWith(List<List<String>> rules) {
        Categoriser categoriser = new Categoriser();
        rules.forEach(spec -> categoriser.addRule(
                RuleFactory.create(spec.get(0), spec.subList(1, spec.size()).toArray(String[]::new))));
        CsvImporter importer = new CsvImporter(List.of(new GenericCsvFormat(), new DebitCreditCsvFormat()));
        return new FinanceService(new InMemoryTransactionRepository(), categoriser, new BudgetTracker(),
                importer, new FileStore(dir), new CommandHistory());
    }

    private static long categorisedCount(List<Transaction> transactions) {
        return transactions.stream().filter(t -> !t.category().equals(Category.UNCATEGORISED)).count();
    }
}
