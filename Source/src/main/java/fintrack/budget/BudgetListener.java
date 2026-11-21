package fintrack.budget;

/** Observer of budget changes (Observer pattern, ADR-005). */
public interface BudgetListener {

    void onBudgetEvent(BudgetEvent event);
}
