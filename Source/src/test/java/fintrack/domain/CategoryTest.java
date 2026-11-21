package fintrack.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CategoryTest {

    @Test
    @DisplayName("TC-CAT-01 names are trimmed and case-insensitive")
    void caseInsensitive() {
        assertEquals(Category.of("Groceries"), Category.of("  groceries "));
        assertEquals(Category.of("Groceries").hashCode(), Category.of("GROCERIES").hashCode());
        assertEquals("Groceries", Category.of(" Groceries ").name());
    }

    @Test
    @DisplayName("TC-CAT-02 'uncategorised' in any case maps to the built-in category")
    void uncategorisedSingleton() {
        assertSame(Category.UNCATEGORISED, Category.of("UNCATEGORISED"));
    }

    @Test
    @DisplayName("TC-CAT-03 blank or null name is rejected")
    void blankRejected() {
        assertThrows(IllegalArgumentException.class, () -> Category.of(" "));
        assertThrows(IllegalArgumentException.class, () -> Category.of(null));
    }
}
