package santannaf.monitor.entities;

public record ValidationRule(
        String source,
        String jsonPath,
        ValidationOperator operator,
        String expectedValue,
        ArrayMode arrayMode,
        CompareReference compare
) {
}
