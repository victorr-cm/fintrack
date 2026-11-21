package fintrack.storage;

import fintrack.domain.Transaction;

import java.util.List;
import java.util.Optional;

/** Stores transactions by id (Repository pattern). The service depends on this, not on files. */
public interface TransactionRepository {

    /** @throws IllegalArgumentException if a transaction with the same id already exists */
    void add(Transaction t);

    /** Replaces the stored transaction with the same id. @throws IllegalArgumentException if the id is unknown */
    void replace(Transaction t);

    Optional<Transaction> remove(String id);

    Optional<Transaction> findById(String id);

    /**
     * The only transaction whose id starts with {@code prefix} (ignoring case).
     *
     * @throws IllegalArgumentException if the prefix is empty, matches nothing ("No transaction 3f2a")
     *                                  or matches several ("Ambiguous id 3f: 2 matches")
     */
    Transaction findByIdPrefix(String prefix);

    /** All transactions sorted by date; same-date transactions keep the order they were added in. */
    List<Transaction> findAll();

    /** BR-7: a stored transaction has the same date, type, amount and description (ignoring case). */
    boolean containsDuplicateOf(Transaction t);
}
