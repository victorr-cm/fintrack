package fintrack.storage;

import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.Transaction;
import fintrack.domain.TransactionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryTransactionRepositoryTest {

    private final TransactionRepository repo = new InMemoryTransactionRepository();

    private static Transaction tx(String id, String date, String description, String amount, TransactionType type) {
        return Transaction.restore(id, LocalDate.parse(date), description, Money.parse(amount), type,
                Category.UNCATEGORISED, false);
    }

    private static Transaction expense(String id, String date, String description, String amount) {
        return tx(id, date, description, amount, TransactionType.EXPENSE);
    }

    @ParameterizedTest(name = "{0} {1} {2} {3} -> duplicate={4}")
    @CsvSource({
            "2026-11-02, EXPENSE, 23.45, tesco stores 2231, true",
            "2026-11-02, EXPENSE, 23.46, TESCO STORES 2231, false",
            "2026-11-02, INCOME,  23.45, TESCO STORES 2231, false",
            "2026-11-03, EXPENSE, 23.45, TESCO STORES 2231, false",
            "2026-11-02, EXPENSE, 23.45, TESCO STORES 2232, false"})
    @DisplayName("TC-STO-05 duplicate = same date, type, amount and description ignoring case (BR-7)")
    void duplicateDetection(String date, TransactionType type, String amount, String description, boolean duplicate) {
        repo.add(expense("a1", "2026-11-02", "TESCO STORES 2231", "23.45"));

        assertEquals(duplicate, repo.containsDuplicateOf(tx("new", date, description, amount, type)));
    }

    @Test
    @DisplayName("TC-STO-06 findByIdPrefix: one match, case-insensitive, full id")
    void findByIdPrefixOneMatch() {
        repo.add(expense("3f2a9c", "2026-11-01", "A", "1.00"));
        repo.add(expense("7b11e0", "2026-11-01", "B", "1.00"));

        assertEquals("A", repo.findByIdPrefix("3f").description());
        assertEquals("A", repo.findByIdPrefix("3F2A").description());
        assertEquals("B", repo.findByIdPrefix("7b11e0").description());
    }

    @Test
    @DisplayName("TC-STO-06 findByIdPrefix: no match, ambiguous match and empty prefix give clear errors")
    void findByIdPrefixErrors() {
        repo.add(expense("3f2a9c", "2026-11-01", "A", "1.00"));
        repo.add(expense("3f7701", "2026-11-01", "B", "1.00"));

        IllegalArgumentException none = assertThrows(IllegalArgumentException.class, () -> repo.findByIdPrefix("9z"));
        assertEquals("No transaction 9z", none.getMessage());
        IllegalArgumentException ambiguous = assertThrows(IllegalArgumentException.class, () -> repo.findByIdPrefix("3f"));
        assertEquals("Ambiguous id 3f: 2 matches", ambiguous.getMessage());
        IllegalArgumentException empty = assertThrows(IllegalArgumentException.class, () -> repo.findByIdPrefix(" "));
        assertEquals("Id prefix is empty", empty.getMessage());
        IllegalArgumentException missing = assertThrows(IllegalArgumentException.class, () -> repo.findByIdPrefix(null));
        assertEquals("Id prefix is empty", missing.getMessage());
    }

    @Test
    @DisplayName("TC-STO-07 findAll is sorted by date; same-date transactions keep insertion order")
    void findAllSortedByDateThenInsertion() {
        repo.add(expense("c", "2026-11-05", "C", "1.00"));
        repo.add(expense("a", "2026-11-01", "A", "1.00"));
        repo.add(expense("d", "2026-11-05", "D", "1.00"));
        repo.add(expense("b", "2026-11-03", "B", "1.00"));

        assertEquals(List.of("A", "B", "C", "D"), repo.findAll().stream().map(Transaction::description).toList());
    }

    @Test
    @DisplayName("TC-STO-07 replace keeps the transaction's position among same-date ties")
    void replaceKeepsPosition() {
        repo.add(expense("c", "2026-11-05", "C", "1.00"));
        repo.add(expense("d", "2026-11-05", "D", "1.00"));

        repo.replace(repo.findById("c").orElseThrow().withManualCategory(Category.of("Food")));

        List<Transaction> all = repo.findAll();
        assertEquals(List.of("C", "D"), all.stream().map(Transaction::description).toList());
        assertEquals(Category.of("Food"), all.get(0).category());
    }

    @Test
    @DisplayName("TC-STO-08 add rejects an existing id; replace rejects an unknown id")
    void addAndReplaceValidateIds() {
        repo.add(expense("a", "2026-11-01", "A", "1.00"));

        assertThrows(IllegalArgumentException.class, () -> repo.add(expense("a", "2026-11-02", "Other", "2.00")));
        assertThrows(IllegalArgumentException.class, () -> repo.replace(expense("zz", "2026-11-01", "A", "1.00")));
        assertEquals("A", repo.findById("a").orElseThrow().description());
    }

    @Test
    @DisplayName("TC-STO-08 remove returns the removed transaction, then it is gone")
    void removeReturnsRemoved() {
        repo.add(expense("a", "2026-11-01", "A", "1.00"));

        assertEquals("A", repo.remove("a").orElseThrow().description());
        assertTrue(repo.remove("a").isEmpty());
        assertTrue(repo.findById("a").isEmpty());
        assertTrue(repo.findAll().isEmpty());
    }
}
