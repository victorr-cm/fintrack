package fintrack;

import fintrack.budget.BudgetTracker;
import fintrack.categorisation.Categoriser;
import fintrack.cli.CliCommand;
import fintrack.cli.Commands;
import fintrack.command.CommandHistory;
import fintrack.importer.CsvImporter;
import fintrack.importer.GenericCsvFormat;
import fintrack.service.FinanceService;
import fintrack.storage.FileStore;
import fintrack.storage.InMemoryTransactionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * System tests (W08): the whole application runs through {@link App#run} with a scripted input and a fixed
 * date, and the printed output is checked.
 */
class AppTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 21);

    @TempDir
    Path dir;

    private int exitCode;

    /** Runs one session with the given input lines; returns everything printed, with \n line endings. */
    private String session(String... lines) {
        return sessionWithArgs(new String[] {"--data", dir.toString()}, lines);
    }

    private String sessionWithArgs(String[] args, String... lines) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        byte[] input = String.join("\n", lines).getBytes(StandardCharsets.UTF_8);
        exitCode = App.run(args, new ByteArrayInputStream(input), StandardCharsets.UTF_8, out, () -> TODAY);
        return bytes.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    @Test
    @DisplayName("TC-CLI-02 an unknown command prints a hint and the loop continues")
    void unknownCommand() {
        String output = session("foo bar", "rule list");

        assertTrue(output.contains("Unknown command 'foo'. Type 'help' to see all commands."), output);
        assertTrue(output.contains("0. keyword \"tesco\" -> Groceries"), output);
    }

    @Test
    @DisplayName("TC-CLI-03 scripted session: budget, import, alert, budget list and list (UC-01, UC-04, UC-06)")
    void scriptedSession() {
        String output = session(
                "budget set Groceries 180",
                "import samples/nov_generic.csv",
                "budget list",
                "list",
                "exit");

        assertTrue(output.contains("Budget for Groceries set to 180.00 per month"), output);
        // Groceries = 4 TESCO rows (117.60) + Sainsbury's (31.80) = 149.40 of 180.00 -> 83%
        String alert = "[WARNING] Groceries (2026-11): 83% of 180.00 used (30.60 left)";
        String summary = "Imported 15 transactions (Generic format), skipped 1 duplicate, 1 bad row:";
        assertTrue(output.contains(alert), output);
        assertTrue(output.contains(summary), output);
        assertTrue(output.indexOf(alert) < output.indexOf(summary), "the alert is printed during the import");
        assertTrue(output.contains("  line 16: bad date 'not-a-date'"), output);
        assertTrue(output.contains("Groceries      limit 180.00  spent 149.40  left 30.60  83%  WARNING"), output);
        int listStart = output.indexOf("left 30.60  83%  WARNING"); // the list is printed after the budget row
        int newest = output.indexOf("2026-11-20", listStart);
        int oldest = output.indexOf("2026-11-01", listStart);
        assertTrue(newest > listStart && newest < oldest, "list shows newest first:\n" + output);
        assertEquals(0, exitCode);
    }

    @Test
    @DisplayName("TC-CLI-04 exit ends the loop: later lines are not run")
    void exitEndsLoop() {
        String output = session("exit", "budget set Groceries 100");

        assertTrue(output.contains("Bye."), output);
        assertFalse(output.contains("Budget for Groceries"), output);
    }

    @Test
    @DisplayName("TC-CLI-04 the end of the input also ends the loop cleanly")
    void endOfInputEndsLoop() {
        String output = session("rule list");

        assertTrue(output.contains("6. amount INCOME 1000.00..5000.00 -> Salary"), output);
        assertEquals(0, exitCode);
    }

    @ParameterizedTest(name = "[{0}] -> {1}")
    // ';' as delimiter: '|' would also split "<income|expense>" and silently shorten the expected text
    @CsvSource(delimiter = ';', value = {
            "add 2026-13-01 expense 5 Shop                ; Error: bad date '2026-13-01' (use yyyy-mm-dd)",
            "add 2026-11-01 expense                       ; Error: Usage: add <yyyy-mm-dd> <income|expense> <amount> <description...>",
            "add 2026-11-01 spend 5 Shop                  ; Error: Type must be income or expense: spend",
            "add 2026-11-01 expense 0 Shop                ; Error: Amount must be positive: 0.00",
            "delete zzzz                                  ; Error: No transaction zzzz",
            "edit zzzz amount 5                           ; Error: No transaction zzzz",
            "categorise zzzz \"\"                          ; Error: Category name is empty",
            "rule remove 99                               ; Error: No rule at priority 99 (rules are 0..6)",
            "rule remove x                                ; Error: not a number: x",
            "undo extra                                   ; Error: Usage: undo",
            "rule add regex x Y                           ; Error: Unknown rule type: regex",
            "rule add keyword a b --priority 1 --priority 2 ; Error: --priority given twice",
            "rule frobnicate                              ; Error: Usage: rule add keyword <text> <category> [--priority <n>]",
            "budget set Groceries abc                     ; Error: Not a valid amount: abc",
            "budget list 2026-13                          ; Error: bad month '2026-13' (use yyyy-mm)",
            "import missing.csv                           ; Error: File not found: missing.csv",
            "import samples                               ; Error: samples is a folder; give the path of a CSV file",
            "rule add keyword \"pret a manger             ; Error: unclosed quote"})
    @DisplayName("TC-CLI-05 bad input prints one clear error and the app keeps running (NFR-05)")
    void badInputNeverCrashes(String input, String expected) {
        String output = session(input, "budget set Groceries 100");

        assertTrue(output.contains(expected), output);
        assertTrue(output.contains("Budget for Groceries set to 100.00 per month"), "still running:\n" + output);
    }

    @Test
    @DisplayName("TC-CLI-11 other commands: amount rule, budget remove/list by month, empty lists, long descriptions")
    void otherCommands() {
        String output = session(
                "list",
                "budget list",
                "rule add amount expense 500 2000 Rent",
                "rule list",
                "budget set Groceries 100",
                "budget list 2026-10",
                "budget remove groceries",
                "budget remove Groceries",
                "add 2026-11-21 expense 5 A very long description that goes on and on",
                "list");

        assertTrue(output.contains("No transactions yet. Import a statement with: import <file.csv>"), output);
        assertTrue(output.contains("No budgets. Set one with: budget set Groceries 200"), output);
        assertTrue(output.contains("Rule 7 added: amount EXPENSE 500.00..2000.00 -> Rent"), output);
        assertTrue(output.contains("7. amount EXPENSE 500.00..2000.00 -> Rent"), output);
        assertTrue(output.contains("Budgets for 2026-10:\nGroceries      limit 100.00  spent 0.00  left 100.00  0%  OK"), output);
        assertTrue(output.contains("Budget for Groceries removed"), output); // BR-8: first spelling (bug #21)
        assertTrue(output.contains("No budget for Groceries"), output);
        assertTrue(output.contains("A very long description t...  Uncategorised"), output);
    }

    @Test
    @DisplayName("TC-CLI-05 a usage error shows only the sub-command that was typed")
    void usageErrorShowsTypedSubCommand() {
        String output = session("rule remove 0 1", "budget set Groceries");

        assertTrue(output.contains("Error: Usage: rule remove <n>\n"), output);
        assertTrue(output.contains("Error: Usage: budget set <category> <amount>\n"), output);
        assertFalse(output.contains("rule add keyword <text>"), output);
        assertFalse(output.contains("budget list"), output);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "--data                ; Error: --data needs a folder, e.g. --data fintrack-data",
            "--dta x               ; Error: Unknown option --dta (the only option is --data <folder>)"})
    @DisplayName("TC-CLI-12 a wrong command-line option stops with a clear message and exit code 2")
    void wrongOption(String args, String expected) {
        String output = sessionWithArgs(args.split(" "), "rule list");

        assertTrue(output.contains(expected), output);
        assertEquals(2, exitCode);
    }

    @Test
    @DisplayName("TC-CLI-08 if the starter rules cannot be saved, start-up stops with exit code 1")
    void starterRulesCannotBeSaved() throws IOException {
        Files.createDirectory(dir.resolve("rules.csv.tmp")); // writing the rules file will now fail

        String output = session("rule list");

        assertTrue(output.contains("Error: could not save the starter rules"), output);
        assertEquals(1, exitCode);
    }

    @Test
    @DisplayName("TC-BUG-30 --data pointing to a file says it must be a folder and exits with code 2 (#68)")
    void dataOptionPointsToAFile() throws IOException {
        Path file = dir.resolve("notes.txt");
        Files.writeString(file, "a file, not a folder");

        String output = sessionWithArgs(new String[] {"--data", file.toString()}, "rule list");

        assertTrue(output.contains("Error: " + file + " is a file; --data needs a folder, e.g. --data fintrack-data"),
                output);
        assertFalse(output.contains("starter rules"), output);
        assertEquals(2, exitCode);
        assertEquals("a file, not a folder", Files.readString(file));
    }

    @Test
    @DisplayName("TC-CLI-06 help lists every command, each with an example (FR-14)")
    void helpListsEveryCommand() throws IOException {
        FinanceService service = new FinanceService(new InMemoryTransactionRepository(), new Categoriser(),
                new BudgetTracker(), new CsvImporter(List.of(new GenericCsvFormat())), new FileStore(dir),
                new CommandHistory());
        Map<String, CliCommand> commands = Commands.all(service, System.out, () -> TODAY, question -> false);
        String help = session("help");

        assertEquals(List.of("import", "add", "edit", "delete", "categorise", "list", "rule", "recategorise",
                "budget", "report", "export", "undo", "help", "exit"), List.copyOf(commands.keySet()));
        for (CliCommand command : commands.values()) {
            command.usage().lines().forEach(line -> {
                assertTrue(line.contains("   e.g. "), "no example: " + line);
                assertTrue(help.contains("  " + line + "\n"), "missing from help: " + line);
            });
        }
        // every syntax line of the CLI contract (05_Requirements §5.4) is offered by help
        for (String contract : List.of("import <file.csv>", "add <yyyy-mm-dd> <income|expense> <amount> <description...>",
                "delete <id>", "categorise <id> <category>", "list [month <yyyy-mm>] [category <name>] [search <text>]",
                "rule add keyword <text> <category> [--priority <n>]",
                "rule add amount <income|expense> <min> <max> <category> [--priority <n>]",
                "rule list", "rule remove <n>", "recategorise", "budget set <category> <amount>",
                "budget remove <category>", "budget list [<yyyy-mm>]", "report [<yyyy-mm>]",
                "export <yyyy-mm> <file> [text|csv]", "undo", "help [<command>]", "exit")) {
            assertTrue(help.contains("  " + contract + "   e.g. "), "contract line missing: " + contract);
        }
    }

    @Test
    @DisplayName("TC-CLI-07 rule add --priority inserts at that position; a missing number is an error")
    void rulePriorityOption() {
        String output = session(
                "rule add keyword pret \"Eating Out\" --priority 0",
                "rule list",
                "rule add keyword costa Coffee --priority");

        assertTrue(output.contains("Rule 0 added: keyword \"pret\" -> Eating Out"), output);
        assertTrue(output.contains("0. keyword \"pret\" -> Eating Out\n1. keyword \"tesco\" -> Groceries"), output);
        assertTrue(output.contains("Error: --priority needs a number"), output);
    }

    @Test
    @DisplayName("TC-CLI-08 the first run adds the 7 starter rules once; --data chooses the folder")
    void starterRulesOnFirstRunOnly() {
        String first = session("rule list");
        String second = session("rule list");

        assertTrue(first.contains("First run: added 7 starter rules (see 'rule list')."), first);
        assertTrue(Files.exists(dir.resolve("rules.csv")));
        assertFalse(second.contains("First run"), second);
        assertTrue(second.contains("6. amount INCOME 1000.00..5000.00 -> Salary"), second);
        // only at the start of a line: the random temp folder name can contain "7. " (this was flaky)
        assertFalse(second.contains("\n7. ") || second.contains("> 7. "), "starter rules added twice:\n" + second);
    }

    @Test
    @DisplayName("TC-BUG-26 deleting every rule stays empty after restart")
    void emptyRulesStayEmptyAfterRestart() {
        String removed = session(
                "rule remove 0", "rule remove 0", "rule remove 0", "rule remove 0",
                "rule remove 0", "rule remove 0", "rule remove 0", "rule list");
        String restarted = session("rule list");

        assertTrue(removed.contains("No rules."), removed);
        assertFalse(restarted.contains("First run"), restarted);
        assertTrue(restarted.contains("No rules."), restarted);
    }

    @Test
    @DisplayName("TC-CLI-08 a corrupt data file stops the start-up with a clear message and exit code 1")
    void corruptDataStopsStartup() throws IOException {
        Files.writeString(dir.resolve("budgets.csv"), "category,limit\nGroceries,abc\n");

        String output = session("rule list");

        assertTrue(output.contains("Error: Corrupt data in budgets.csv line 2: Not a valid amount: abc"), output);
        assertEquals(1, exitCode);
    }

    @Test
    @DisplayName("TC-CLI-09 add, then in a later session categorise, edit and delete by id prefix (UC-02, FR-11)")
    void manageTransactionAcrossSessions() {
        String added = session("add 2026-11-21 expense 45.00 Gift for Sam");
        Matcher m = Pattern.compile("Added ([0-9a-f]{8}) 2026-11-21 EXPENSE 45.00 Gift for Sam \\[Uncategorised]")
                .matcher(added);
        assertTrue(m.find(), added);
        String id = m.group(1);

        String later = session(
                "categorise " + id + " Gifts",
                "edit " + id + " amount 50",
                "recategorise",
                "delete " + id);

        assertTrue(later.contains("Categorised " + id + " 2026-11-21 EXPENSE 45.00 Gift for Sam [Gifts] (manual)"), later);
        assertTrue(later.contains("Updated " + id + " 2026-11-21 EXPENSE 50.00 Gift for Sam [Gifts] (manual)"), later);
        assertTrue(later.contains("0 transactions recategorised"), later);
        assertTrue(later.contains("Deleted " + id), later);
    }

    @Test
    @DisplayName("TC-CLI-13 report shows the month (today's by default) and export asks before overwriting (UC-05, UC-07)")
    void reportAndExport() throws IOException {
        Path csv = dir.resolve("nov.csv");
        String declined = session(
                "budget set Groceries 180",
                "import samples/nov_generic.csv",
                "export 2026-11 " + csv + " csv",
                "export 2026-11 " + csv + " text",
                "n");
        assertTrue(declined.contains("Export cancelled: " + csv + " was not changed"), declined);
        assertTrue(Files.readString(csv).contains("month,section,item"), "still the CSV after answering n");

        String output = session(
                "report",
                "export 2026-11 " + csv + " text",
                "n",
                "export 2026-11 " + csv + " text",
                "y",
                "export 2026-11 " + csv + " pdf",
                "report 2026-13");

        assertTrue(output.contains("Report 2026-11\n"), output);
        assertTrue(output.matches("(?s).*\nNet +925\\.48\n.*"), output);
        assertTrue(declined.contains("Report for 2026-11 exported to " + csv), declined);
        assertTrue(output.contains("File " + csv + " already exists. Overwrite? (y/N) "), output);
        assertTrue(output.contains("Export cancelled: " + csv + " was not changed"), output);
        assertTrue(output.contains("Error: Format must be text or csv: pdf"), output);
        assertTrue(output.contains("Error: bad month '2026-13' (use yyyy-mm)"), output);
        assertTrue(Files.readString(csv).startsWith("Report 2026-11"), "overwritten with the text format after 'y'");
    }

    @Test
    @DisplayName("TC-CLI-14 undo reverses the last change; nothing left gives a message; a new session starts empty")
    void undoInTheCli() {
        String output = session(
                "undo",
                "add 2026-11-21 expense 45.00 Gift for Sam",
                "undo",
                "list",
                "help");
        String restarted = session("budget set Groceries 100", "exit");
        String after = session("undo");

        assertTrue(output.contains("Nothing to undo"), output);
        assertTrue(output.contains("Undone: add 2026-11-21 EXPENSE 45.00 Gift for Sam [Uncategorised]"), output);
        assertTrue(output.contains("No transactions yet"), output);
        assertTrue(output.contains("  undo   e.g. undo   (history is lost on exit)"), output);
        assertTrue(restarted.contains("Budget for Groceries set to 100.00 per month"), restarted);
        assertTrue(after.contains("Nothing to undo"), "history is not kept across sessions:\n" + after);
    }

    @Test
    @DisplayName("TC-BUG-27 undoing a budget removal preserves the budget display order")
    void undoBudgetRemovalPreservesOrder() {
        String output = session(
                "budget set Groceries 100",
                "budget set Transport 200",
                "budget remove Groceries",
                "undo",
                "budget list 2026-11");

        int groceries = output.lastIndexOf("Groceries      limit 100.00");
        int transport = output.lastIndexOf("Transport      limit 200.00");
        assertTrue(groceries >= 0 && transport >= 0, output);
        assertTrue(groceries < transport, "undo changed the original budget order:\n" + output);
    }

    @Test
    @DisplayName("TC-BUG-28 restart does not repeat an alert for the same budget status")
    void restartDoesNotRepeatBudgetAlert() {
        String first = session(
                "budget set Groceries 100",
                "add 2026-11-01 expense 90 TESCO");
        String restarted = session("add 2026-11-02 expense 1 TESCO");

        assertTrue(first.contains("[WARNING] Groceries (2026-11): 90%"), first);
        assertFalse(restarted.contains("[WARNING]"), "restart repeated the same status alert:\n" + restarted);
    }

    @Test
    @DisplayName("TC-BUG-28 restart preserves the first alert for a month not evaluated before exit")
    void restartDoesNotSuppressFirstHistoricalAlert() {
        session(
                "add 2026-10-01 expense 90 TESCO",
                "budget set Groceries 100");

        String restarted = session("add 2026-10-02 expense 1 TESCO");

        assertTrue(restarted.contains("[WARNING] Groceries (2026-10): 91%"), restarted);
    }

    @ParameterizedTest(name = "[{0}] -> {1}")
    @CsvSource(delimiter = ';', value = {
            "recategorise extra;Error: Usage: recategorise",
            "rule list extra;Error: Usage: rule list",
            "help extra;Unknown command 'extra'. Type 'help' to see all commands.",
            "exit extra;Error: Usage: exit"})
    @DisplayName("TC-BUG-29 a command without arguments rejects extra words and the session continues (#67)")
    void extraWordsAreRejected(String input, String expected) {
        String output = session("add 2026-11-01 expense 5 rent", "rule add keyword rent Housing", input,
                "list");

        assertTrue(output.contains(expected), output);
        assertFalse(output.contains("Bye."), "the session must continue after a usage error:\n" + output);
        assertTrue(output.lines().filter(line -> line.contains("EXPENSE") && line.contains(" rent "))
                        .noneMatch(line -> line.contains("Housing")),
                "recategorise must not run with extra words:\n" + output);
    }

    @Test
    @DisplayName("TC-BUG-31 undo messages use the 8-character id and a correct plural (#69)")
    void undoMessagesUseShortIds() {
        String added = session("add 2026-11-01 expense 5 rent");
        Matcher m = Pattern.compile("Added ([0-9a-f]{8})").matcher(added);
        assertTrue(m.find(), added);
        String id = m.group(1);

        String output = session(
                "categorise " + id + " Housing", "undo",
                "edit " + id + " amount 6", "undo",
                "rule add keyword rent Housing", "recategorise", "undo");

        assertTrue(output.contains("Undone: categorise " + id + " Housing\n"), output);
        assertTrue(output.contains("Undone: edit " + id + " amount\n"), output);
        assertTrue(output.contains("Undone: recategorise 1 transaction\n"), output);
    }

    @Test
    @DisplayName("TC-BUG-32 a report for a month without data points to the latest month with data (#75, NFR-07)")
    void emptyReportPointsToLatestMonth() {
        String output = session("import samples/nov_generic.csv", "report 2026-12", "report 2026-11", "report 2026-10");

        assertTrue(output.contains("No transactions in 2026-12. Your latest month with transactions is 2026-11: "
                + "try report 2026-11"), output);
        assertTrue(output.contains("No transactions in 2026-10. Your latest month with transactions is 2026-11: "
                + "try report 2026-11"), output);
        assertEquals(2, output.split("No transactions in ", -1).length - 1,
                "a month with data must not show the hint:\n" + output);
    }

    @Test
    @DisplayName("TC-BUG-32 with no data at all, an empty report shows no hint (#75)")
    void emptyReportWithoutDataHasNoHint() {
        String output = session("report 2026-11");

        assertTrue(output.contains("Report 2026-11"), output);
        assertFalse(output.contains("No transactions in"), output);
    }

    @Test
    @DisplayName("TC-BUG-33 help <command> shows that command's usage; too many words give the usage of help (#78)")
    void helpForOneCommand() {
        String output = session("help import", "help RULE", "help import add");

        assertTrue(output.contains("fintrack> import <file.csv>   e.g. import samples/nov_generic.csv\n"), output);
        assertTrue(output.contains("rule add keyword <text> <category> [--priority <n>]"), output);
        assertTrue(output.contains("rule remove <n>   e.g. rule remove 0"), output);
        assertTrue(output.contains("Error: Usage: help [<command>]"), output);
        assertFalse(output.contains("Commands (<id>"), "only the asked command, not the full list:\n" + output);
    }

    @Test
    @DisplayName("TC-BUG-21 regression: the steps from issue #21 show only the first spelling 'Food' (BR-8)")
    void firstSpellingInTheCli() {
        String output = session(
                "rule add keyword aaa Food",
                "rule add keyword bbb food",
                "add 2026-11-01 expense 5 aaa shop",
                "add 2026-11-02 expense 6 bbb shop",
                "list",
                "budget set FOOD 100",
                "budget list");

        assertTrue(output.contains("Rule 8 added: keyword \"bbb\" -> Food"), output);
        assertTrue(output.contains("Added "), output);
        assertFalse(output.contains("[food]") || output.contains(" food\n") || output.contains("FOOD "), output);
        assertTrue(output.contains("Budget for Food set to 100.00 per month"), output);
        assertTrue(output.contains("\nFood           limit 100.00  spent 11.00"), output);
    }

    @Test
    @DisplayName("TC-BUG-20 regression: a huge amount is rejected, so later changes and the report keep working")
    void hugeAmountRejected() {
        String output = session(
                "add 2026-11-01 expense 92233720368547758.07 Big",
                "add 2026-11-02 expense 1.00 Small",
                "report 2026-11");

        assertTrue(output.contains("Error: Amount is too large: 92233720368547758.07 (maximum 1000000000.00)"), output);
        assertTrue(output.contains("Added "), output);
        assertTrue(output.matches("(?s).*\nExpenses +1\\.00\n.*"), output);
        assertFalse(output.contains("unexpected problem"), output);
    }

    @Test
    @DisplayName("TC-BUG-19 regression: exporting over a data file is refused before asking, and the app still starts")
    void exportOverDataFileIsRefused() {
        String output = session(
                "add 2026-11-01 expense 5 Shop",
                "export 2026-11 " + dir.resolve("transactions.csv") + " csv",
                "y");
        String restarted = session("list");

        assertTrue(output.contains("Error: Cannot export over FinTrack's data file transactions.csv"), output);
        assertFalse(output.contains("Overwrite?"), "no question is asked for a refused target:\n" + output);
        assertTrue(restarted.contains("Shop"), restarted);
        assertFalse(restarted.contains("Corrupt data"), restarted);
    }

    @Test
    @DisplayName("TC-FLT-07 list with filters in any order, newest first; no match says so (UC-09, FR-12)")
    void listWithFilters() {
        String output = session(
                "import samples/nov_generic.csv",
                "list search tesco category Groceries month 2026-11",
                "list search \"pret a\"",
                "list search aldi");

        int start = output.indexOf("fintrack> ", output.indexOf("Imported"));
        String tescoList = output.substring(start, output.indexOf("fintrack> ", start + 1));
        assertEquals(4, tescoList.split("TESCO", -1).length - 1, tescoList);
        assertFalse(tescoList.contains("Sainsbury"), tescoList);
        assertTrue(tescoList.indexOf("2026-11-18") < tescoList.indexOf("2026-11-02"), "newest first:\n" + tescoList);
        assertTrue(output.contains("Pret A Manger, Station Rd"), output);
        assertTrue(output.contains("No transactions found"), output);
    }

    @Test
    @DisplayName("TC-BUG-25 a category named like a filter keyword can still be filtered (FR-12, BR-8)")
    void filterValueEqualToKeyword() {
        String added = session("add 2026-11-01 expense 1.00 grocery");
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("Added ([0-9a-f]{8})").matcher(added);
        assertTrue(m.find(), added);
        String id = m.group(1);

        String output = session(
                "categorise " + id + " month",
                "list category \"month\"",
                "list search \"month\"");

        assertTrue(output.contains("[month]"), output);
        assertFalse(output.contains("needs a value"), "a quoted keyword value must be accepted:\n" + output);
    }

    @ParameterizedTest(name = "[{0}] -> {1}")
    @CsvSource(delimiter = ';', value = {
            "list colour red                        ; Error: Usage: list [month <yyyy-mm>] [category <name>] [search <text>]",
            "list month                             ; Error: month needs a value",
            "list search month 2026-11              ; Error: search needs a value",
            "list MONTH 2026-11                     ; No transactions found",
            "list month 2026-11 month 2026-10       ; Error: month given twice",
            "list month 2026-13                     ; Error: bad month '2026-13' (use yyyy-mm)",
            "list search \"\"                         ; Error: Search text is empty"})
    @DisplayName("TC-FLT-07 bad filters give one clear error (decision L1)")
    void badFilters(String input, String expected) {
        String output = session(input);

        assertTrue(output.contains(expected), output);
    }
}
