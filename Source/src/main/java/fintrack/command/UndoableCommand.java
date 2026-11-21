package fintrack.command;

/**
 * One reversible change (Command pattern, ADR-008). Transactions are immutable (ADR-010),
 * so a command only needs to keep the old objects to undo itself.
 */
public interface UndoableCommand {

    void execute();

    void undo();

    /** Shown to the user, e.g. "add 2026-11-21 EXPENSE 45.00 Tesco". */
    String description();
}
