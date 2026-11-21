package fintrack.budget;

import fintrack.domain.Money;

import java.io.PrintStream;
import java.util.Objects;

/** Prints budget alerts to the console, e.g. {@code [WARNING] Groceries: 85% of 200.00 used (30.00 left)}. */
public final class PrintingBudgetListener implements BudgetListener {

    private final PrintStream out;

    public PrintingBudgetListener(PrintStream out) {
        this.out = Objects.requireNonNull(out, "out");
    }

    @Override
    public void onBudgetEvent(BudgetEvent event) {
        BudgetSnapshot s = event.snapshot();
        String detail = s.status() == BudgetStatus.EXCEEDED
                ? "over by " + Money.ZERO.minus(s.remaining())
                : s.remaining() + " left";
        out.printf("[%s] %s (%s): %d%% of %s used (%s)%n",
                s.status(), s.category(), s.month(), s.percentUsed(), s.limit(), detail);
    }
}
