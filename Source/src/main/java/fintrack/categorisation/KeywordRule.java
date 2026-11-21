package fintrack.categorisation;

import fintrack.domain.Category;
import fintrack.domain.Transaction;

import java.util.Locale;

/** Matches when the description contains the keyword, ignoring case. */
public final class KeywordRule extends CategorisationRule {

    private final String keyword;

    public KeywordRule(String keyword, Category category) {
        super(category);
        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException("Keyword is empty");
        }
        this.keyword = keyword.trim().toLowerCase(Locale.ROOT);
    }

    @Override
    protected boolean matches(Transaction transaction) {
        return transaction.description().toLowerCase(Locale.ROOT).contains(keyword);
    }

    @Override
    public String type() {
        return "keyword";
    }

    @Override
    public String[] arguments() {
        return new String[] {keyword};
    }

    @Override
    public String describe() {
        return "keyword \"" + keyword + "\" -> " + category();
    }
}
