package fintrack.domain;

/** Direction of money flow. Amounts on a {@link Transaction} are always positive. */
public enum TransactionType {
    INCOME,
    EXPENSE
}
