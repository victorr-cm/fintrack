package fintrack.report;

import fintrack.budget.BudgetSnapshot;
import fintrack.budget.BudgetStatus;
import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.importer.CsvParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class ReportFormatterTest {

    private static final YearMonth NOV = YearMonth.of(2026, 11);

    private static CategoryTotal total(String category, String amount) {
        return new CategoryTotal(Category.of(category), Money.parse(amount));
    }

    /** The sample month after importing nov_generic.csv with the starter rules and a Groceries budget of 180. */
    private static MonthlyReport sampleMonth() {
        return new MonthlyReport(NOV, Money.parse("1820.00"), Money.parse("894.52"), Money.parse("925.48"),
                List.of(total("Uncategorised", "676.24"), total("Groceries", "149.40"),
                        total("Transport", "45.90"), total("Subscriptions", "22.98")),
                List.of(total("Salary", "1500.00"), total("Uncategorised", "320.00")),
                List.of(new BudgetSnapshot(Category.of("Groceries"), NOV, Money.parse("180.00"),
                        Money.parse("149.40"), BudgetStatus.WARNING)));
    }

    private static void assertLine(String text, String regex) {
        assertTrue(Pattern.compile("^" + regex + "$", Pattern.MULTILINE).matcher(text).find(),
                "no line matching " + regex + " in:\n" + text);
    }

    @Test
    @DisplayName("TC-REP-05 the text report shows totals, both category lists and the budgets (UC-05)")
    void textReport() {
        String text = new TextReportFormatter().format(sampleMonth());

        assertTrue(text.startsWith("Report 2026-11\n"), text);
        assertLine(text, "Income +1820\\.00");
        assertLine(text, "Expenses +894\\.52");
        assertLine(text, "Net +925\\.48");
        assertLine(text, "  Uncategorised +676\\.24");
        assertLine(text, "  Salary +1500\\.00");
        assertLine(text, "  Groceries +149\\.40 of 180\\.00 +83% +WARNING");
        int expenses = text.indexOf("Expenses by category");
        int income = text.indexOf("Income by category");
        int budgets = text.indexOf("Budgets");
        assertTrue(0 < expenses && expenses < income && income < budgets, "section order:\n" + text);
    }

    @Test
    @DisplayName("TC-REP-05 empty sections say (none) instead of disappearing")
    void textReportEmptyMonth() {
        MonthlyReport empty = new MonthlyReport(NOV, Money.ZERO, Money.ZERO, Money.ZERO, List.of(), List.of(), List.of());

        String text = new TextReportFormatter().format(empty);

        assertLine(text, "Net +0\\.00");
        assertEquals(3, text.split("\\(none\\)", -1).length - 1, text);
    }

    @Test
    @DisplayName("TC-REP-06 the CSV report has one header and one row per figure, so it opens in Excel (FR-10)")
    void csvReport() {
        String csv = new CsvReportFormatter().format(sampleMonth());

        assertEquals(CsvReportFormatter.BOM + String.join("\n",
                "month,section,item,amount,limit,percent,status",
                "2026-11,summary,income,1820.00,,,",
                "2026-11,summary,expenses,894.52,,,",
                "2026-11,summary,net,925.48,,,",
                "2026-11,expense,Uncategorised,676.24,,,",
                "2026-11,expense,Groceries,149.40,,,",
                "2026-11,expense,Transport,45.90,,,",
                "2026-11,expense,Subscriptions,22.98,,,",
                "2026-11,income,Salary,1500.00,,,",
                "2026-11,income,Uncategorised,320.00,,,",
                "2026-11,budget,Groceries,149.40,180.00,83,WARNING",
                ""), csv);
    }

    @Test
    @DisplayName("TC-REP-06 a category name with a comma is quoted, and every row parses back to 7 fields")
    void csvQuotesCommas() {
        MonthlyReport r = new MonthlyReport(NOV, Money.ZERO, Money.parse("5.00"), Money.parse("-5.00"),
                List.of(total("Food, drink", "5.00")), List.of(), List.of());

        String csv = new CsvReportFormatter().format(r);

        assertTrue(csv.contains("2026-11,expense,\"Food, drink\",5.00,,,\n"), csv);
        csv.lines().forEach(line -> assertEquals(7, CsvParser.parseLine(line).size(), line));
    }

    @Test
    @DisplayName("TC-REP-06 a category that Excel would run as a formula is neutralised (CSV injection)")
    void csvInjectionGuard() {
        MonthlyReport r = new MonthlyReport(NOV, Money.ZERO, Money.parse("5.00"), Money.parse("-5.00"),
                List.of(total("=HYPERLINK(\"http://x\")", "3.00"), total("@cmd", "2.00")), List.of(), List.of());

        String csv = new CsvReportFormatter().format(r);

        assertTrue(csv.contains(",expense,\"'=HYPERLINK(\"\"http://x\"\")\",3.00,"), csv);
        assertTrue(csv.contains(",expense,'@cmd,2.00,"), csv);
        assertTrue(csv.contains(",summary,net,-5.00,"), "numbers are not changed: " + csv);
    }
}
