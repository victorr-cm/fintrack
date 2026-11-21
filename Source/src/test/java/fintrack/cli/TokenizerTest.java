package fintrack.cli;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class TokenizerTest {

    static Stream<Arguments> lines() {
        return Stream.of(
                Arguments.of("rule add keyword \"pret a manger\" \"Eating Out\"",
                        List.of("rule", "add", "keyword", "pret a manger", "Eating Out")),
                Arguments.of("  add   2026-11-21  expense 45.00  ", List.of("add", "2026-11-21", "expense", "45.00")),
                Arguments.of("categorise 3f2a \"\"", List.of("categorise", "3f2a", "")),
                Arguments.of("", List.of()),
                Arguments.of("   ", List.of()),
                Arguments.of("\tlist\t", List.of("list")));
    }

    @ParameterizedTest(name = "[{0}] -> {1}")
    @MethodSource("lines")
    @DisplayName("TC-CLI-01 split on whitespace; double quotes keep spaces inside one token")
    void split(String line, List<String> expected) {
        assertEquals(expected, Tokenizer.split(line));
    }

    @Test
    @DisplayName("TC-CLI-01 an unclosed quote is an error")
    void unclosedQuote() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> Tokenizer.split("rule add keyword \"pret a manger"));
        assertEquals("unclosed quote", e.getMessage());
    }
}
