package santannaf.monitor.entities;

public record ValidationRule(
        int expectedHttpStatus,
        String jsonPath,
        ValidationOperator operator,
        String expectedValue
) {
}
