package fintrack.command;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CommandHistoryTest {

    private static UndoableCommand named(String description) {
        return new UndoableCommand() {
            @Override public void execute() { }
            @Override public void undo() { }
            @Override public String description() { return description; }
        };
    }

    @Test
    @DisplayName("TC-UND-01 pop returns the most recent command first (LIFO), then nothing")
    void lastInFirstOut() {
        CommandHistory history = new CommandHistory();
        history.push(named("a"));
        history.push(named("b"));

        assertEquals("b", history.pop().orElseThrow().description());
        assertEquals("a", history.pop().orElseThrow().description());
        assertTrue(history.pop().isEmpty());
        assertEquals(0, history.size());
    }

    @Test
    @DisplayName("TC-UND-02 the history keeps at most 50 commands; the oldest is dropped (ADR-008)")
    void limitOfFifty() {
        CommandHistory history = new CommandHistory();
        for (int i = 1; i <= 51; i++) {
            history.push(named("c" + i));
        }

        assertEquals(50, history.size());
        assertEquals("c51", history.pop().orElseThrow().description());
        String last = null;
        while (history.size() > 0) {
            last = history.pop().orElseThrow().description();
        }
        assertEquals("c2", last, "c1 was dropped");
    }

    @Test
    @DisplayName("TC-UND-02 exactly 50 commands are all kept (boundary)")
    void exactlyFifty() {
        CommandHistory history = new CommandHistory();
        for (int i = 1; i <= 50; i++) {
            history.push(named("c" + i));
        }

        assertEquals(50, history.size());
    }
}
