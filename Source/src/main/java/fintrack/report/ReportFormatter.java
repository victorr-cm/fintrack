package fintrack.report;

/** How a report is written out (Strategy, chosen by the export command). A new format is one class. */
public interface ReportFormatter {

    String format(MonthlyReport report);
}
