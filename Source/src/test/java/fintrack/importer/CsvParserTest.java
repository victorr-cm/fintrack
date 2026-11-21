package fintrack.importer;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class CsvParserTest {

    static Stream<Arguments> lines() {
        return Stream.of(
                Arguments.of("a,b,c", List.of("a", "b", "c")),
                Arguments.of("\"a,b\",c", List.of("a,b", "c")),
                Arguments.of("\"say \"\"hi\"\"\",x", List.of("say \"hi\"", "x")),
                Arguments.of("a,,c", List.of("a", "", "c")),
                Arguments.of("a,", List.of("a", "")),
                Arguments.of("", List.of("")),
                Arguments.of(" a , b ", List.of(" a ", " b ")));
    }

    @ParameterizedTest(name = "[{0}] -> {1}")
    @MethodSource("lines")
    @DisplayName("TC-IMP-09 parseLine handles quotes, escaped quotes and empty fields (RFC 4180)")
    void parseLine(String line, List<String> expected) {
        assertEquals(expected, CsvParser.parseLine(line));
    }

    @Test
    @DisplayName("TC-IMP-09 parseLine rejects an unclosed quote")
    void unclosedQuote() {
        assertThrows(IllegalArgumentException.class, () -> CsvParser.parseLine("\"abc,d"));
    }

    @Test
    @DisplayName("TC-IMP-09 formatLine quotes only when needed and round-trips through parseLine")
    void formatLineRoundTrip() {
        List<String> fields = List.of("plain", "a,b", "say \"hi\"", "");
        String line = CsvParser.formatLine(fields);
        assertEquals("plain,\"a,b\",\"say \"\"hi\"\"\",", line);
        assertEquals(fields, CsvParser.parseLine(line));
    }
}
