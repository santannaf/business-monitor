package santannaf.monitor.entities;

public enum ValidationOperator {
    EQUALS,
    NOT_EQUALS,
    GREATER_THAN,
    LESS_THAN,
    EXISTS;

    public boolean requiresExpectedValue() {
        return this != EXISTS;
    }

    public boolean requiresNumericComparison() {
        return this == GREATER_THAN || this == LESS_THAN;
    }
}
