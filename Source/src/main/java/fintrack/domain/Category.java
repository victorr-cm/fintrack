package fintrack.domain;

/**
 * A spending or income category such as "Groceries".
 *
 * <p>Names are trimmed and compared case-insensitively, so "groceries" and
 * " Groceries " are the same category. The display name keeps the first spelling.
 */
public final class Category {

    public static final Category UNCATEGORISED = new Category("Uncategorised");

    private final String name;

    private Category(String name) {
        this.name = name;
    }

    public static Category of(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Category name is empty");
        }
        String trimmed = name.trim();
        if (trimmed.equalsIgnoreCase(UNCATEGORISED.name)) {
            return UNCATEGORISED;
        }
        return new Category(trimmed);
    }

    public String name() {
        return name;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Category c && c.name.equalsIgnoreCase(name);
    }

    @Override
    public int hashCode() {
        return name.toLowerCase().hashCode();
    }

    @Override
    public String toString() {
        return name;
    }
}
