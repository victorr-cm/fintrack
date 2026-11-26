package fintrack;

import fintrack.budget.BudgetTracker;
import fintrack.budget.PrintingBudgetListener;
import fintrack.categorisation.Categoriser;
import fintrack.categorisation.RuleFactory;
import fintrack.cli.CommandLoop;
import fintrack.cli.Commands;
import fintrack.cli.Confirm;
import fintrack.command.CommandHistory;
import fintrack.importer.CsvImporter;
import fintrack.importer.DebitCreditCsvFormat;
import fintrack.importer.GenericCsvFormat;
import fintrack.service.FinanceService;
import fintrack.storage.AppData;
import fintrack.storage.FileStore;
import fintrack.storage.InMemoryTransactionRepository;
import fintrack.storage.TransactionRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/** Composition root: builds every object once and wires them together (no Singletons, ADR-002). */
public final class App {

    static final String VERSION = "1.0.0";
    private static final String DEFAULT_DATA_DIR = "fintrack-data";

    /** Starter rules so a first import is already mostly categorised (goal G1). Spec: type, arguments..., category. */
    private static final List<List<String>> STARTER_RULES = List.of(
            List.of("keyword", "tesco", "Groceries"),
            List.of("keyword", "sainsbury", "Groceries"),
            List.of("keyword", "uber", "Transport"),
            List.of("keyword", "train", "Transport"),
            List.of("keyword", "netflix", "Subscriptions"),
            List.of("keyword", "spotify", "Subscriptions"),
            List.of("amount", "INCOME", "1000", "5000", "Salary"));

    private App() {
    }

    public static void main(String[] args) {
        // A Windows console sends its own code page, not UTF-8; piped input uses the platform default
        Charset inputCharset = System.console() != null ? System.console().charset() : Charset.defaultCharset();
        int code = run(args, System.in, inputCharset, System.out, LocalDate::now);
        if (code != 0) {
            System.exit(code);
        }
    }

    /** Runs the whole application; returns the process exit code. Separate from main so tests can drive it. */
    static int run(String[] args, InputStream in, Charset inputCharset, PrintStream out, Supplier<LocalDate> today) {
        Path dataDir;
        try {
            dataDir = Path.of(dataDir(args));
        } catch (IllegalArgumentException e) {
            out.println("Error: " + e.getMessage());
            return 2;
        }
        out.println("FinTrack " + VERSION + " - data in " + dataDir + ". Type 'help' for commands.");

        FileStore store = new FileStore(dataDir);
        AppData data;
        try {
            data = store.load();
        } catch (IOException e) {
            out.println("Error: " + e.getMessage());
            out.println("Fix or remove that file, then start FinTrack again.");
            return 1;
        }

        Categoriser categoriser = new Categoriser();
        data.rules().forEach(categoriser::addRule);
        if (isFirstRun(data)) {
            // Seeded before the service exists, so they are not in the undo history (#7) and are saved once
            STARTER_RULES.forEach(spec -> categoriser.addRule(
                    RuleFactory.create(spec.get(0), spec.subList(1, spec.size()).toArray(String[]::new))));
            try {
                store.save(new AppData(List.of(), categoriser.rules(), Map.of()));
            } catch (IOException e) {
                out.println("Error: could not save the starter rules: " + e.getMessage());
                return 1;
            }
            out.println("First run: added " + STARTER_RULES.size() + " starter rules (see 'rule list').");
        }
        BudgetTracker budgets = new BudgetTracker();
        data.budgets().forEach(budgets::setBudget);
        // Restore BR-6's last-known status silently before the console listener is attached.
        data.transactions().stream().map(t -> t.month()).distinct()
                .forEach(month -> budgets.evaluate(month, data.transactions()));
        budgets.addListener(new PrintingBudgetListener(out));
        TransactionRepository repo = new InMemoryTransactionRepository();
        data.transactions().forEach(repo::add);
        CsvImporter importer = new CsvImporter(List.of(new GenericCsvFormat(), new DebitCreditCsvFormat()));
        FinanceService service = new FinanceService(repo, categoriser, budgets, importer, store, new CommandHistory());

        BufferedReader reader = new BufferedReader(new InputStreamReader(in, inputCharset));
        Confirm confirm = question -> {
            out.print(question);
            out.flush();
            String answer = reader.readLine(); // the same reader as the loop, so scripted input works too
            return answer != null && List.of("y", "yes").contains(answer.trim().toLowerCase(Locale.ROOT));
        };
        new CommandLoop(reader, out, Commands.all(service, out, today, confirm)).run();
        return 0;
    }

    /** Decision C1: nothing saved at all means a first run (the cli layer does not check files itself). */
    private static boolean isFirstRun(AppData data) {
        return data.transactions().isEmpty() && data.rules().isEmpty() && data.budgets().isEmpty();
    }

    /** The only option is {@code --data <folder>}; anything else is refused so data never goes to the wrong place. */
    private static String dataDir(String[] args) {
        String dir = DEFAULT_DATA_DIR;
        for (int i = 0; i < args.length; i++) {
            if (!args[i].equals("--data")) {
                throw new IllegalArgumentException("Unknown option " + args[i] + " (the only option is --data <folder>)");
            }
            if (i + 1 >= args.length) {
                throw new IllegalArgumentException("--data needs a folder, e.g. --data fintrack-data");
            }
            dir = args[++i];
        }
        return dir;
    }
}
