package fintrack.command;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Stack of executed commands. STUB written by P2 so the service can push commands;
 * P4 completes it in issue #7 (pop, limit of 50, undo).
 */
public final class CommandHistory {

    private final Deque<UndoableCommand> done = new ArrayDeque<>();

    public void push(UndoableCommand command) {
        done.push(command);
    }

    public int size() {
        return done.size();
    }
}
