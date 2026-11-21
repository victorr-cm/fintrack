package fintrack.cli;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits a command line on whitespace; double quotes keep spaces inside one token, so
 * {@code rule add keyword "pret a manger" "Eating Out"} gives five tokens. {@code ""} is an empty token.
 */
public final class Tokenizer {

    private Tokenizer() {
    }

    /** @throws IllegalArgumentException if a quote is never closed */
    public static List<String> split(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean inToken = false; // true once a token has started, even if it is an empty ""
        for (char c : line.toCharArray()) {
            if (c == '"') {
                inQuotes = !inQuotes;
                inToken = true;
            } else if (Character.isWhitespace(c) && !inQuotes) {
                if (inToken) {
                    tokens.add(current.toString());
                    current.setLength(0);
                    inToken = false;
                }
            } else {
                current.append(c);
                inToken = true;
            }
        }
        if (inQuotes) {
            throw new IllegalArgumentException("unclosed quote");
        }
        if (inToken) {
            tokens.add(current.toString());
        }
        return tokens;
    }
}
