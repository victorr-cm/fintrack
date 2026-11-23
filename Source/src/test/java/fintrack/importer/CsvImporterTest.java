package fintrack.importer;

import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvImporterTest {

    private static final String GENERIC = "Date,Description,Amount";
    private static final String DEBIT_CREDIT = "Date,Details,Debit,Credit";

    @TempDir
    Path dir;

    private final CsvImporter importer =
            new CsvImporter(List.of(new GenericCsvFormat(), new DebitCreditCsvFormat()));

    private Path csv(String... lines) throws IOException {
        Path file = dir.resolve("in.csv");
        Files.writeString(file, String.join("\n", lines), StandardCharsets.UTF_8);
        return file;
    }

    private ImportResult readOne(String header, String row) throws IOException {
        return importer.read(csv(header, row));
    }

    @Test
    @DisplayName("TC-IMP-01 generic sample: 17 rows -> 16 transactions + 1 bad row")
    void genericSample() throws IOException {
        ImportResult result = importer.read(Path.of("samples/nov_generic.csv"));

        assertEquals("Generic", result.formatName());
        assertEquals(16, result.transactions().size());
        assertEquals(1, result.errors().size());
        assertEquals(14, result.transactions().stream().filter(Transaction::isExpense).count());
        Transaction first = result.transactions().get(0);
        assertEquals(LocalDate.of(2026, 11, 1), first.date());
        assertEquals("Student Loan Payment", first.description());
        assertEquals(TransactionType.INCOME, first.type());
        assertEquals(Money.parse("1500.00"), first.amount());
    }

    @Test
    @DisplayName("TC-IMP-02 debit/credit sample: Debit -> EXPENSE, Credit -> INCOME, dd/MM/yyyy dates")
    void debitCreditSample() throws IOException {
        ImportResult result = importer.read(Path.of("samples/nov_debit_credit.csv"));

        assertEquals("Debit/Credit", result.formatName());
        assertEquals(4, result.transactions().size());
        assertTrue(result.errors().isEmpty());
        Transaction tesco = result.transactions().get(0);
        assertEquals(LocalDate.of(2026, 11, 21), tesco.date());
        assertEquals(TransactionType.EXPENSE, tesco.type());
        assertEquals(Money.parse("27.60"), tesco.amount());
        Transaction refund = result.transactions().get(2);
        assertEquals("Refund - Amazon", refund.description());
        assertEquals(TransactionType.INCOME, refund.type());
        assertEquals(Money.parse("19.99"), refund.amount());
    }

    @Test
    @DisplayName("TC-IMP-03 a quoted description keeps its comma")
    void quotedComma() throws IOException {
        ImportResult result = readOne(GENERIC, "2026-11-05,\"Pret A Manger, Station Rd\",-6.25");

        Transaction t = result.transactions().get(0);
        assertEquals("Pret A Manger, Station Rd", t.description());
        assertEquals(Money.parse("6.25"), t.amount());
        assertEquals(TransactionType.EXPENSE, t.type());
    }

    @Test
    @DisplayName("TC-IMP-04 bad date -> RowError with the physical line number; later rows still import")
    void badDateReportsLineAndContinues() throws IOException {
        ImportResult result = importer.read(Path.of("samples/nov_generic.csv"));

        RowError error = result.errors().get(0);
        assertEquals(16, error.lineNumber());
        assertTrue(error.reason().contains("bad date 'not-a-date'"), error.reason());
        assertTrue(result.transactions().stream().anyMatch(t ->
                t.date().equals(LocalDate.of(2026, 11, 20)) && t.amount().equals(Money.parse("12.40"))));
    }

    @ParameterizedTest(name = "{0} -> {1} cents")
    @CsvSource({"-5.1, 510", "-5.12, 512"})
    @DisplayName("TC-IMP-05 amounts with 1 or 2 decimals are exact")
    void decimalsUpToTwo(String amount, long cents) throws IOException {
        ImportResult result = readOne(GENERIC, "2026-11-01,Shop," + amount);

        assertEquals(cents, result.transactions().get(0).amount().cents());
    }

    @Test
    @DisplayName("TC-IMP-05 an amount with 3 decimals is a bad row, never rounded (BR-2)")
    void threeDecimalsIsBadRow() throws IOException {
        ImportResult result = readOne(GENERIC, "2026-11-01,Shop,-5.123");

        assertTrue(result.transactions().isEmpty());
        assertEquals(2, result.errors().get(0).lineNumber());
        assertTrue(result.errors().get(0).reason().contains("2 decimal"), result.errors().get(0).reason());
    }

    @ParameterizedTest(name = "[{0}] -> {1}")
    @CsvSource(delimiter = '|', value = {
            "21/11/2026,Shop,1.00,2.00 | exactly one of Debit or Credit",
            "21/11/2026,Shop,,         | exactly one of Debit or Credit",
            "21/11/2026,Shop,-5.00,    | must be positive"})
    @DisplayName("TC-IMP-06 debit/credit: both filled, neither filled or negative -> bad row")
    void debitCreditNeedsExactlyOnePositive(String row, String reason) throws IOException {
        ImportResult result = readOne(DEBIT_CREDIT, row);

        assertTrue(result.transactions().isEmpty());
        assertEquals(1, result.errors().size());
        assertEquals(2, result.errors().get(0).lineNumber());
        assertTrue(result.errors().get(0).reason().contains(reason), result.errors().get(0).reason());
    }

    @Test
    @DisplayName("TC-IMP-07 unknown header -> exception listing the supported headers")
    void unknownHeader() throws IOException {
        Path file = csv("Datum,Text,Betrag", "2026-11-01,Shop,-1.00");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> importer.read(file));
        assertTrue(e.getMessage().contains(GENERIC), e.getMessage());
        assertTrue(e.getMessage().contains(DEBIT_CREDIT), e.getMessage());
    }

    @Test
    @DisplayName("TC-IMP-07 a header with an unclosed quote -> clear exception")
    void badHeaderLine() throws IOException {
        Path file = csv("\"Date,Description,Amount", "2026-11-01,Shop,-1.00");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> importer.read(file));
        assertTrue(e.getMessage().contains("Bad header line"), e.getMessage());
    }

    @Test
    @DisplayName("TC-IMP-08 an empty file (or only blank lines) is rejected")
    void emptyFile() throws IOException {
        Path empty = csv("");
        assertThrows(IllegalArgumentException.class, () -> importer.read(empty));
        Path blanks = csv("", "  ", "");
        assertThrows(IllegalArgumentException.class, () -> importer.read(blanks));
    }

    @Test
    @DisplayName("TC-IMP-08 header only -> zero transactions and zero errors")
    void headerOnly() throws IOException {
        ImportResult result = importer.read(csv(GENERIC));

        assertEquals("Generic", result.formatName());
        assertTrue(result.transactions().isEmpty());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    @DisplayName("TC-IMP-08 blank lines are skipped but still counted in line numbers")
    void blankLinesKeepLineNumbers() throws IOException {
        ImportResult result = importer.read(csv(GENERIC, "", "2026-11-01,Shop,-1.00", "", "bad,Shop,-1.00"));

        assertEquals(1, result.transactions().size());
        assertEquals(5, result.errors().get(0).lineNumber());
    }

    @Test
    @DisplayName("TC-IMP-10 a 1,000-row file imports in under 2 seconds (NFR-04)")
    void thousandRowsUnderTwoSeconds() throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(GENERIC);
        for (int i = 0; i < 1000; i++) {
            lines.add(String.format("2026-11-%02d,Shop %d,-%d.%02d", i % 28 + 1, i, i + 1, i % 100));
        }
        Path file = csv(lines.toArray(String[]::new));

        ImportResult result = assertTimeout(Duration.ofSeconds(2), () -> importer.read(file));
        assertEquals(1000, result.transactions().size());
    }

    @ParameterizedTest(name = "{0} -> {1} {2} cents")
    @CsvSource({"-0.01, EXPENSE, 1", "0.01, INCOME, 1", "+5.00, INCOME, 500"})
    @DisplayName("TC-IMP-11 the sign gives the type; the stored amount is positive (BR-1)")
    void signGivesType(String amount, TransactionType type, long cents) throws IOException {
        Transaction t = readOne(GENERIC, "2026-11-01,Shop," + amount).transactions().get(0);

        assertEquals(type, t.type());
        assertEquals(cents, t.amount().cents());
    }

    @ParameterizedTest(name = "[{0}]")
    @ValueSource(strings = {"0.00", "-0.00", "+0"})
    @DisplayName("TC-IMP-11 a zero amount (any sign) is a bad row")
    void zeroAmountIsBadRow(String amount) throws IOException {
        ImportResult result = readOne(GENERIC, "2026-11-01,Shop," + amount);

        assertTrue(result.transactions().isEmpty());
        assertEquals(1, result.errors().size());
        assertTrue(result.errors().get(0).reason().contains("zero"), result.errors().get(0).reason());
    }

    @ParameterizedTest(name = "[{0}]")
    @ValueSource(strings = {"  date , DESCRIPTION ,Amount ", "\uFEFFDate,Description,Amount"})
    @DisplayName("TC-IMP-12 header detection trims, ignores case and strips an Excel BOM")
    void headerDetectionIsTolerant(String header) throws IOException {
        ImportResult result = readOne(header, "2026-11-01,Shop,-1.00");

        assertEquals("Generic", result.formatName());
        assertEquals(1, result.transactions().size());
    }

    @Test
    @DisplayName("TC-IMP-13 a row with the wrong number of columns is a bad row")
    void wrongColumnCount() throws IOException {
        ImportResult result = readOne(GENERIC, "2026-11-01,Only two");

        assertTrue(result.transactions().isEmpty());
        assertTrue(result.errors().get(0).reason().contains("expected 3 columns, found 2"),
                result.errors().get(0).reason());
    }

    @ParameterizedTest(name = "{0} [{1}] valid={2}")
    @CsvSource({
            "'Date,Description,Amount', '2026-02-30,Shop,-1.00', false",
            "'Date,Details,Debit,Credit', '29/02/2028,Shop,1.00,', true",
            "'Date,Details,Debit,Credit', '29/02/2026,Shop,1.00,', false",
            "'Date,Description,Amount', '2026-2-3,Shop,-1.00', false"})
    @DisplayName("TC-IMP-14 dates are strict: impossible days and wrong patterns are bad rows")
    void strictDates(String header, String row, boolean valid) throws IOException {
        ImportResult result = readOne(header, row);

        assertEquals(valid ? 1 : 0, result.transactions().size());
        assertEquals(valid ? 0 : 1, result.errors().size());
    }

    @ParameterizedTest(name = "[{0}] -> {1}")
    @CsvSource({"1e2, Not a valid amount", "abc, Not a valid amount", "'', Amount is empty", ".5, Not a valid amount"})
    @DisplayName("TC-IMP-15 malformed amounts are bad rows")
    void malformedAmount(String amount, String reason) throws IOException {
        ImportResult result = readOne(GENERIC, "2026-11-01,Shop," + amount);

        assertTrue(result.transactions().isEmpty());
        assertEquals(1, result.errors().size());
        assertTrue(result.errors().get(0).reason().contains(reason), result.errors().get(0).reason());
    }

    @ParameterizedTest(name = "[{0}] -> {1}")
    @CsvSource(delimiter = '|', value = {
            "2026-11-01,\"Shop,-1.00 | unclosed quote",
            "2026-11-01, ,-1.00      | Description is empty"})
    @DisplayName("TC-IMP-16 a malformed row becomes a RowError instead of stopping the import (NFR-05)")
    void malformedRowIsReported(String row, String reason) throws IOException {
        ImportResult result = importer.read(csv(GENERIC, row, "2026-11-02,Next,-2.00"));

        assertEquals(1, result.transactions().size());
        assertEquals(2, result.errors().get(0).lineNumber());
        assertTrue(result.errors().get(0).reason().contains(reason), result.errors().get(0).reason());
    }

    @Test
    @DisplayName("TC-BUG-23 regression: importing a folder says it is a folder instead of only its name")
    void importFolder() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> importer.read(dir));

        assertEquals(dir + " is a folder; give the path of a CSV file", e.getMessage());
    }

    @Test
    @DisplayName("TC-IMP-17 Windows line endings (CRLF) import normally")
    void crlfLineEndings() throws IOException {
        Path file = dir.resolve("crlf.csv");
        Files.writeString(file, GENERIC + "\r\n2026-11-01,Shop,-1.00\r\n", StandardCharsets.UTF_8);

        ImportResult result = importer.read(file);

        assertEquals(1, result.transactions().size());
        assertEquals("Shop", result.transactions().get(0).description());
    }

    @Test
    @DisplayName("TC-IMP-17 a non-UTF-8 file (Windows-1252 pound sign) gives a clear error")
    void nonUtf8File() throws IOException {
        Path file = dir.resolve("latin.csv");
        byte[] row = "2026-11-01,Cafe ?,-1.00".getBytes(StandardCharsets.US_ASCII);
        row[16] = (byte) 0xA3; // the pound sign in Windows-1252, invalid on its own in UTF-8
        Files.write(file, (GENERIC + "\n").getBytes(StandardCharsets.US_ASCII));
        Files.write(file, row, java.nio.file.StandardOpenOption.APPEND);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> importer.read(file));
        assertTrue(e.getMessage().contains("not UTF-8"), e.getMessage());
    }
}
