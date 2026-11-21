package fintrack.storage;

import fintrack.domain.Transaction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Keeps transactions in insertion order in memory. Used by the app and by the service tests. */
public final class InMemoryTransactionRepository implements TransactionRepository {

    // LinkedHashMap: replacing an existing key keeps its original position (same-date tie order)
    private final Map<String, Transaction> byId = new LinkedHashMap<>();

    @Override
    public void add(Transaction t) {
        if (byId.containsKey(t.id())) {
            throw new IllegalArgumentException("Transaction id already exists: " + t.id());
        }
        byId.put(t.id(), t);
    }

    @Override
    public void replace(Transaction t) {
        if (!byId.containsKey(t.id())) {
            throw new IllegalArgumentException("No transaction " + t.id());
        }
        byId.put(t.id(), t);
    }

    @Override
    public Optional<Transaction> remove(String id) {
        return Optional.ofNullable(byId.remove(id));
    }

    @Override
    public Optional<Transaction> findById(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public Transaction findByIdPrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            throw new IllegalArgumentException("Id prefix is empty");
        }
        String wanted = prefix.trim();
        String lower = wanted.toLowerCase(Locale.ROOT);
        List<Transaction> matches = byId.values().stream()
                .filter(t -> t.id().toLowerCase(Locale.ROOT).startsWith(lower))
                .toList();
        if (matches.isEmpty()) {
            throw new IllegalArgumentException("No transaction " + wanted);
        }
        if (matches.size() > 1) {
            throw new IllegalArgumentException("Ambiguous id " + wanted + ": " + matches.size() + " matches");
        }
        return matches.get(0);
    }

    @Override
    public List<Transaction> findAll() {
        List<Transaction> all = new ArrayList<>(byId.values());
        all.sort(Comparator.comparing(Transaction::date)); // stable: ties keep insertion order
        return List.copyOf(all);
    }

    @Override
    public boolean containsDuplicateOf(Transaction t) {
        return byId.values().stream().anyMatch(s ->
                s.date().equals(t.date())
                        && s.type() == t.type()
                        && s.amount().equals(t.amount())
                        && s.description().equalsIgnoreCase(t.description()));
    }
}
