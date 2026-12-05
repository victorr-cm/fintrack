package fintrack.cli;

import fintrack.budget.BudgetSnapshot;
import fintrack.categorisation.CategorisationRule;
import fintrack.categorisation.RuleFactory;
import fintrack.command.TransactionFilter;
import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;
import fintrack.importer.RowError;
import fintrack.report.CsvReportFormatter;
import fintrack.report.ReportFormatter;
import fintrack.report.TextReportFormatter;
import fintrack.service.FinanceService;
import fintrack.service.ImportSummary;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Every command of the CLI contract (05_Requirements §5.4), built on top of the service facade.
 * Commands owned by other issues answer "Not available yet" until they land (decision C2).
 */
public final class Commands {

    private Commands() {
    }

    /** A command whose behaviour is a lambda. */
    @FunctionalInterface
    private interface Action {
        void run(List<String> args) throws Exception;
    }

    private record Command(String name, String usage, Action action) implements CliCommand {
        @Override
        public void run(List<String> args) throws Exception {
            action.run(args);
        }
    }

    /** @param today the clock, read only here in the cli layer (tests pass a fixed date) */
    public static Map<String, CliCommand> all(FinanceService service, PrintStream out, Supplier<LocalDate> today,
                                              Confirm confirm) {
        Map<String, CliCommand> commands = new LinkedHashMap<>();
        add(commands, "import", "import <file.csv>   e.g. import samples/nov_generic.csv", args -> {
            requireCount(args, 1, commands.get("import"));
            printImport(out, service.importStatement(Path.of(args.get(0))));
        });
        add(commands, "add",
                "add <yyyy-mm-dd> <income|expense> <amount> <description...>   e.g. add 2026-11-21 expense 45.00 Tesco Express",
                args -> {
                    requireAtLeast(args, 4, commands.get("add"));
                    Transaction t = service.addTransaction(date(args.get(0)), type(args.get(1)),
                            Money.parse(args.get(2)), join(args, 3));
                    out.println("Added " + row(t));
                });
        add(commands, "edit", "edit <id> <date|amount|description|type> <value>   e.g. edit 3f2a9c1e amount 12.50",
                args -> {
                    requireAtLeast(args, 3, commands.get("edit"));
                    out.println("Updated " + row(service.editTransaction(args.get(0), args.get(1), join(args, 2))));
                });
        add(commands, "delete", "delete <id>   e.g. delete 3f2a9c1e", args -> {
            requireCount(args, 1, commands.get("delete"));
            out.println("Deleted " + row(service.deleteTransaction(args.get(0))));
        });
        add(commands, "categorise", "categorise <id> <category>   e.g. categorise 3f2a9c1e Gifts", args -> {
            requireAtLeast(args, 2, commands.get("categorise"));
            out.println("Categorised " + row(service.setCategory(args.get(0), Category.of(join(args, 1)))));
        });
        add(commands, "list",
                "list [month <yyyy-mm>] [category <name>] [search <text>]   e.g. list month 2026-11 category Groceries search tesco",
                args -> {
                    List<Transaction> found = service.find(filter(args, commands.get("list")));
                    if (found.isEmpty() && !args.isEmpty()) {
                        out.println("No transactions found");
                        return;
                    }
                    printList(out, found);
                });
        add(commands, "rule", String.join("\n",
                "rule add keyword <text> <category> [--priority <n>]   e.g. rule add keyword \"pret a manger\" \"Eating Out\"",
                "rule add amount <income|expense> <min> <max> <category> [--priority <n>]   e.g. rule add amount income 1000 5000 Salary",
                "rule list   e.g. rule list",
                "rule remove <n>   e.g. rule remove 0"),
                args -> rule(service, out, args, commands.get("rule")));
        add(commands, "recategorise", "recategorise   e.g. recategorise", args -> {
            requireCount(args, 0, commands.get("recategorise"));
            int changed = service.recategoriseAll();
            out.println(plural(changed, "transaction") + " recategorised");
        });
        add(commands, "budget", String.join("\n",
                "budget set <category> <amount>   e.g. budget set Groceries 200",
                "budget remove <category>   e.g. budget remove Groceries",
                "budget list [<yyyy-mm>]   e.g. budget list 2026-11"),
                args -> budget(service, out, args, YearMonth.from(today.get()), commands.get("budget")));
        add(commands, "report", "report [<yyyy-mm>]   e.g. report 2026-11", args -> {
            if (args.size() > 1) {
                throw usageError(commands.get("report"));
            }
            YearMonth month = args.isEmpty() ? YearMonth.from(today.get()) : month(args.get(0));
            out.print(new TextReportFormatter().format(service.report(month)));
            // #75: a new user who imported last month's statement must not think the import failed
            List<Transaction> all = service.transactions();
            if (!all.isEmpty() && all.stream().noneMatch(t -> t.month().equals(month))) {
                YearMonth latest = all.stream().map(Transaction::month).max(YearMonth::compareTo).orElseThrow();
                out.println("No transactions in " + month + ". Your latest month with transactions is " + latest
                        + ": try report " + latest);
            }
        });
        add(commands, "export", "export <yyyy-mm> <file> [text|csv]   e.g. export 2026-11 report.csv csv", args -> {
            if (args.size() < 2 || args.size() > 3) {
                throw usageError(commands.get("export"));
            }
            YearMonth month = month(args.get(0));
            Path file = Path.of(args.get(1));
            ReportFormatter formatter = formatter(args.size() == 3 ? args.get(2) : "text");
            // Validate everything before asking, so the question never swallows the next command
            boolean overwrite = service.exportFileExists(file);
            if (overwrite && !confirm.ask("File " + file + " already exists. Overwrite? (y/N) ")) {
                out.println("Export cancelled: " + file + " was not changed");
                return;
            }
            service.exportReport(month, file, formatter, overwrite);
            out.println("Report for " + month + " exported to " + file);
        });
        add(commands, "undo", "undo   e.g. undo   (history is lost on exit)", args -> {
            if (!args.isEmpty()) {
                throw usageError(commands.get("undo"));
            }
            out.println(service.canUndo() ? "Undone: " + service.undo() : "Nothing to undo");
        });
        add(commands, "help", "help [<command>]   e.g. help import", args -> {
            if (args.size() > 1) {
                throw usageError(commands.get("help"));
            }
            if (args.isEmpty()) {
                printHelp(out, commands);
                return;
            }
            CliCommand asked = commands.get(args.get(0).toLowerCase(Locale.ROOT)); // #78: help for one command
            if (asked == null) {
                throw new IllegalArgumentException(
                        "Unknown command '" + args.get(0) + "'. Type 'help' to see all commands.");
            }
            asked.usage().lines().forEach(out::println);
        });
        add(commands, "exit", "exit   e.g. exit", args -> {
            requireCount(args, 0, commands.get("exit")); // a usage error keeps the session running (#67)
            out.println("Bye.");
        });
        return commands;
    }

    private static void add(Map<String, CliCommand> commands, String name, String usage, Action action) {
        commands.put(name, new Command(name, usage, action));
    }

    // ---- rule and budget sub-commands ---------------------------------------------------------------

    private static void rule(FinanceService service, PrintStream out, List<String> args, CliCommand usage)
            throws Exception {
        String sub = args.isEmpty() ? "" : args.get(0).toLowerCase(Locale.ROOT);
        switch (sub) {
            case "add" -> {
                List<String> rest = new ArrayList<>(args.subList(1, args.size()));
                Integer priority = takePriority(rest);
                if (rest.isEmpty()) {
                    throw usageError(usage, sub);
                }
                CategorisationRule rule = RuleFactory.create(rest.get(0),
                        rest.subList(1, rest.size()).toArray(String[]::new));
                service.addRule(rule, priority);
                int position = priority == null ? service.rules().size() - 1 : priority;
                out.println("Rule " + position + " added: " + service.rules().get(position).describe());
            }
            case "list" -> {
                if (args.size() != 1) {
                    throw usageError(usage, sub);
                }
                List<CategorisationRule> rules = service.rules();
                if (rules.isEmpty()) {
                    out.println("No rules. Add one with: rule add keyword tesco Groceries");
                }
                for (int i = 0; i < rules.size(); i++) {
                    out.println(i + ". " + rules.get(i).describe());
                }
            }
            case "remove" -> {
                if (args.size() != 2) {
                    throw usageError(usage, sub);
                }
                int priority = number(args.get(1));
                out.println("Removed rule " + priority + ": " + service.removeRule(priority).describe());
            }
            default -> throw usageError(usage, sub);
        }
    }

    /** {@code month <yyyy-mm>}, {@code category <name>}, {@code search <text>}: any order, each at most once (L1). */
    private static TransactionFilter filter(List<String> args, CliCommand usage) {
        TransactionFilter filter = TransactionFilter.all();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < args.size(); i += 2) {
            String key = args.get(i).toLowerCase(Locale.ROOT);
            if (!List.of("month", "category", "search").contains(key)) {
                throw usageError(usage);
            }
            // A word after a key is normally its value. It may be a keyword only to signal that the
            // value is missing (e.g. "list search month 2026-11"); but when the word is the LAST token
            // it must be the value, so a category/search text equal to a keyword is still allowed
            // (e.g. list category "month", BR-8). A keyword followed by another token is treated as
            // a missing value.
            if (i + 1 >= args.size()
                    || (i + 2 < args.size() && List.of("month", "category", "search")
                        .contains(args.get(i + 1).toLowerCase(Locale.ROOT)))) {
                throw new IllegalArgumentException(key + " needs a value");
            }
            if (!seen.add(key)) {
                throw new IllegalArgumentException(key + " given twice");
            }
            String value = args.get(i + 1);
            filter = switch (key) {
                case "month" -> filter.month(month(value));
                case "category" -> filter.category(Category.of(value));
                default -> filter.search(value);
            };
        }
        return filter;
    }

    /** Removes {@code --priority n} from the arguments and returns n, or null if absent. */
    private static Integer takePriority(List<String> args) {
        int at = args.indexOf("--priority");
        if (at < 0) {
            return null;
        }
        if (at + 1 >= args.size()) {
            throw new IllegalArgumentException("--priority needs a number");
        }
        int priority = number(args.get(at + 1));
        args.subList(at, at + 2).clear();
        if (args.contains("--priority")) {
            throw new IllegalArgumentException("--priority given twice");
        }
        return priority;
    }

    private static void budget(FinanceService service, PrintStream out, List<String> args, YearMonth currentMonth,
                               CliCommand usage) throws Exception {
        String sub = args.isEmpty() ? "" : args.get(0).toLowerCase(Locale.ROOT);
        switch (sub) {
            case "set" -> {
                if (args.size() != 3) {
                    throw usageError(usage, sub);
                }
                Category category = service.knownSpelling(Category.of(args.get(1)));
                Money limit = Money.parse(args.get(2));
                service.setBudget(category, limit, currentMonth);
                out.println("Budget for " + category + " set to " + limit + " per month");
            }
            case "remove" -> {
                if (args.size() != 2) {
                    throw usageError(usage, sub);
                }
                Category category = service.knownSpelling(Category.of(args.get(1)));
                out.println(service.removeBudget(category)
                        ? "Budget for " + category + " removed"
                        : "No budget for " + category);
            }
            case "list" -> {
                if (args.size() > 2) {
                    throw usageError(usage, sub);
                }
                YearMonth month = args.size() == 2 ? month(args.get(1)) : currentMonth;
                printBudgets(out, month, service.budgetStatus(month));
            }
            default -> throw usageError(usage, sub);
        }
    }

    // ---- output ------------------------------------------------------------------------------------

    private static void printImport(PrintStream out, ImportSummary s) {
        out.println("Imported " + plural(s.imported(), "transaction") + " (" + s.formatName() + " format), skipped "
                + plural(s.duplicates(), "duplicate") + ", " + plural(s.errors().size(), "bad row")
                + (s.errors().isEmpty() ? "." : ":"));
        for (RowError e : s.errors()) {
            out.println("  line " + e.lineNumber() + ": " + e.reason());
        }
    }

    private static void printList(PrintStream out, List<Transaction> transactions) {
        if (transactions.isEmpty()) {
            out.println("No transactions yet. Import a statement with: import <file.csv>");
            return;
        }
        for (int i = transactions.size() - 1; i >= 0; i--) { // newest first (UC-09)
            Transaction t = transactions.get(i);
            out.printf("%s  %s  %-7s  %10s  %-28s  %s%s%n", shortId(t), t.date(), t.type(), t.amount(),
                    truncate(t.description(), 28), t.category(), t.isManuallyCategorised() ? " (manual)" : "");
        }
    }

    private static void printBudgets(PrintStream out, YearMonth month, List<BudgetSnapshot> snapshots) {
        if (snapshots.isEmpty()) {
            out.println("No budgets. Set one with: budget set Groceries 200");
            return;
        }
        out.println("Budgets for " + month + ":");
        for (BudgetSnapshot s : snapshots) {
            out.printf("%-14s limit %s  spent %s  left %s  %d%%  %s%n",
                    s.category(), s.limit(), s.spent(), s.remaining(), s.percentUsed(), s.status());
        }
    }

    private static void printHelp(PrintStream out, Map<String, CliCommand> commands) {
        out.println("Commands (<id> can be any unique start of the id shown by 'list'):");
        for (CliCommand command : commands.values()) {
            command.usage().lines().forEach(line -> out.println("  " + line));
        }
    }

    /** One-line form used after add, edit, delete and categorise. */
    private static String row(Transaction t) {
        return shortId(t) + " " + t.date() + " " + t.type() + " " + t.amount() + " " + t.description()
                + " [" + t.category() + "]" + (t.isManuallyCategorised() ? " (manual)" : "");
    }

    private static String shortId(Transaction t) {
        return t.id().length() > 8 ? t.id().substring(0, 8) : t.id();
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }

    private static String plural(int n, String noun) {
        return n + " " + noun + (n == 1 ? "" : "s");
    }

    // ---- argument parsing --------------------------------------------------------------------------

    private static void requireCount(List<String> args, int count, CliCommand command) {
        if (args.size() != count) {
            throw usageError(command);
        }
    }

    private static void requireAtLeast(List<String> args, int count, CliCommand command) {
        if (args.size() < count) {
            throw usageError(command);
        }
    }

    private static IllegalArgumentException usageError(CliCommand command) {
        return usageError(command, "");
    }

    /** Shows only the lines of the sub-command that was typed (e.g. "rule remove"), or all of them if unknown. */
    private static IllegalArgumentException usageError(CliCommand command, String sub) {
        String prefix = command.name() + " " + sub + " ";
        List<String> lines = command.usage().lines().map(Commands::syntaxPart).toList();
        List<String> matching = lines.stream()
                .filter(line -> !sub.isEmpty() && (line + " ").startsWith(prefix))
                .toList();
        return new IllegalArgumentException("Usage: " + String.join(System.lineSeparator() + "       ",
                matching.isEmpty() ? lines : matching));
    }

    /** "add <...>   e.g. add ..." → "add <...>" */
    private static String syntaxPart(String usageLine) {
        int example = usageLine.indexOf("   e.g. ");
        return example < 0 ? usageLine : usageLine.substring(0, example);
    }

    private static String join(List<String> args, int from) {
        return String.join(" ", args.subList(from, args.size()));
    }

    private static LocalDate date(String text) {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("bad date '" + text + "' (use yyyy-mm-dd)", e);
        }
    }

    private static YearMonth month(String text) {
        try {
            return YearMonth.parse(text);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("bad month '" + text + "' (use yyyy-mm)", e);
        }
    }

    private static TransactionType type(String text) {
        return switch (text.toLowerCase(Locale.ROOT)) {
            case "income" -> TransactionType.INCOME;
            case "expense" -> TransactionType.EXPENSE;
            default -> throw new IllegalArgumentException("Type must be income or expense: " + text);
        };
    }

    /** Strategy choice for export (decision: text is the default). */
    private static ReportFormatter formatter(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "text" -> new TextReportFormatter();
            case "csv" -> new CsvReportFormatter();
            default -> throw new IllegalArgumentException("Format must be text or csv: " + name);
        };
    }

    private static int number(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("not a number: " + text, e);
        }
    }
}
