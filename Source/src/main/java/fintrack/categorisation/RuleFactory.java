package fintrack.categorisation;

import fintrack.domain.Category;
import fintrack.domain.Money;
import fintrack.domain.TransactionType;

import java.util.Locale;

/**
 * Builds rules from plain text (Factory, ADR-004). The CLI command
 * {@code rule add keyword tesco Groceries} and the rules file both go through
 * here, so there is a single place that knows each rule type's arguments.
 *
 * <pre>
 *   keyword &lt;text&gt;                          &lt;category&gt;
 *   amount  &lt;INCOME|EXPENSE&gt; &lt;min&gt; &lt;max&gt;   &lt;category&gt;
 * </pre>
 */
public final class RuleFactory {

    private RuleFactory() {
    }

    /**
     * @param type      rule type keyword, case-insensitive
     * @param arguments the type's arguments, followed by the category name last
     * @throws IllegalArgumentException for an unknown type or wrong arguments
     */
    public static CategorisationRule create(String type, String... arguments) {
        if (type == null) {
            throw new IllegalArgumentException("Rule type is missing");
        }
        switch (type.trim().toLowerCase(Locale.ROOT)) {
            case "keyword":
                requireCount(type, arguments, 2);
                return new KeywordRule(arguments[0], Category.of(arguments[1]));
            case "amount":
                requireCount(type, arguments, 4);
                return new AmountRangeRule(parseType(arguments[0]), Money.parse(arguments[1]),
                        Money.parse(arguments[2]), Category.of(arguments[3]));
            default:
                throw new IllegalArgumentException("Unknown rule type: " + type);
        }
    }

    /** Inverse of {@link #create}: the type followed by its arguments and the category. */
    public static String[] toSpec(CategorisationRule rule) {
        String[] args = rule.arguments();
        String[] spec = new String[args.length + 2];
        spec[0] = rule.type();
        System.arraycopy(args, 0, spec, 1, args.length);
        spec[spec.length - 1] = rule.category().name();
        return spec;
    }

    private static void requireCount(String type, String[] arguments, int expected) {
        if (arguments == null || arguments.length != expected) {
            throw new IllegalArgumentException("Rule '" + type + "' needs " + expected + " arguments");
        }
    }

    private static TransactionType parseType(String text) {
        try {
            return TransactionType.valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Type must be INCOME or EXPENSE: " + text, e);
        }
    }
}
