package fintrack.budget;

/** Sent to {@link BudgetListener}s when a budget's status gets worse. */
public record BudgetEvent(BudgetStatus previous, BudgetSnapshot snapshot) {

    public BudgetStatus current() {
        return snapshot.status();
    }
}
