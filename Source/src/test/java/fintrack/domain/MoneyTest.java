package fintrack.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class MoneyTest {

    @ParameterizedTest(name = "\"{0}\" -> {1} cents")
    @CsvSource({"12, 1200", "12.5, 1250", "12.34, 1234", "-12.34, -1234", "0, 0", "' 7.05 ', 705"})
    @DisplayName("TC-MON-01 parse accepts 0-2 decimal places, sign and whitespace")
    void parseValid(String text, long cents) {
        assertEquals(cents, Money.parse(text).cents());
    }

    @ParameterizedTest
    @ValueSource(strings = {"12.345", "abc", "12,50", "1e"})
    @DisplayName("TC-MON-02 parse rejects 3+ decimals and non-numbers")
    void parseInvalid(String text) {
        assertThrows(IllegalArgumentException.class, () -> Money.parse(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1e2", "1E2", ".5", "5.", "1 000", "0x10"})
    @DisplayName("TC-MON-09 parse rejects scientific notation and malformed numbers")
    void parseRejectsNonPlainDecimals(String text) {
        assertThrows(IllegalArgumentException.class, () -> Money.parse(text));
    }

    @Test
    @DisplayName("TC-MON-11 parse reports an amount beyond the long range as too large, not as decimals")
    void parseTooLarge() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> Money.parse("99999999999999999999.00"));
        assertTrue(e.getMessage().contains("too large"), e.getMessage());
    }

    @ParameterizedTest(name = "\"{0}\" accepted={1}")
    @CsvSource({"1000000000.00, true", "1000000000.01, false", "-1000000000.00, true", "-1000000000.01, false",
            "92233720368547758.07, false"})
    @DisplayName("TC-BUG-20 regression: amounts above 1,000,000,000.00 are rejected, so totals cannot overflow")
    void maximumAmount(String text, boolean accepted) {
        if (accepted) {
            assertEquals(100_000_000_000L, Math.abs(Money.parse(text).cents())); // exactly the maximum
        } else {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Money.parse(text));
            assertTrue(e.getMessage().contains("too large"), e.getMessage());
        }
    }

    @Test
    @DisplayName("TC-MON-10 parse accepts an explicit plus sign (bank credits)")
    void parseAcceptsPlusSign() {
        assertEquals(500, Money.parse("+5").cents());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("TC-MON-03 parse rejects null and blank")
    void parseBlank(String text) {
        assertThrows(IllegalArgumentException.class, () -> Money.parse(text));
    }

    @Test
    @DisplayName("TC-MON-04 arithmetic is exact (0.10 + 0.20 = 0.30)")
    void exactArithmetic() {
        assertEquals(Money.parse("0.30"), Money.parse("0.10").plus(Money.parse("0.20")));
        assertEquals(Money.parse("-0.10"), Money.parse("0.20").minus(Money.parse("0.30")));
    }

    @Test
    @DisplayName("TC-MON-05 overflow throws instead of wrapping")
    void overflow() {
        assertThrows(ArithmeticException.class, () -> Money.ofCents(Long.MAX_VALUE).plus(Money.ofCents(1)));
    }

    @Test
    @DisplayName("TC-MON-06 toString always shows two decimals")
    void format() {
        assertEquals("12.30", Money.parse("12.3").toString());
        assertEquals("-0.05", Money.ofCents(-5).toString());
        assertEquals("0.00", Money.ZERO.toString());
    }

    @Test
    @DisplayName("TC-MON-07 percentOf rounds down and rejects a zero base")
    void percentOf() {
        assertEquals(79, Money.parse("159.99").percentOf(Money.parse("200")));
        assertEquals(150, Money.parse("300").percentOf(Money.parse("200")));
        assertThrows(IllegalArgumentException.class, () -> Money.parse("1").percentOf(Money.ZERO));
    }

    @Test
    @DisplayName("TC-MON-08 equality, ordering and sign checks")
    void comparisons() {
        assertEquals(Money.parse("5"), Money.ofCents(500));
        assertEquals(Money.parse("5").hashCode(), Money.ofCents(500).hashCode());
        assertTrue(Money.parse("5.01").isGreaterThan(Money.parse("5")));
        assertTrue(Money.parse("1").compareTo(Money.parse("2")) < 0);
        assertTrue(Money.ofCents(1).isPositive());
        assertFalse(Money.ZERO.isPositive());
        assertTrue(Money.ofCents(-1).isNegative());
    }
}
