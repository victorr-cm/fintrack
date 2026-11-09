package com.financetracker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Smoke test proving the build, JUnit and JaCoCo are wired. Replace once real tests exist. */
class AppTest {

    @Test
    void applicationNameIsFinanceTracker() {
        assertEquals("Finance Tracker", App.NAME);
    }
}
