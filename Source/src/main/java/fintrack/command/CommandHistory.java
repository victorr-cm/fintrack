package fintrack.command;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/** Stack of executed commands for undo (ADR-008). Holds at most {@link #LIMIT}; the oldest is dropped. */
public final class CommandHistory {

    public static final int LIMIT = 50;

    private final Deque<UndoableCommand> done = new ArrayDeque<>();

    public void push(UndoableCommand command) {
        done.push(command);
        if (done.size() > LIMIT) {
            done.removeLast(); // the oldest
        }
    }

    /** The most recent command, removed from the history; empty if there is nothing to undo. */
    public Optional<UndoableCommand> pop() {
        return Optional.ofNullable(done.pollFirst());
    }

    public int size() {
        return done.size();
    }
}
