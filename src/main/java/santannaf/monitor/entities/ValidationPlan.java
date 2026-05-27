package santannaf.monitor.entities;

import java.util.List;

public record ValidationPlan(
        int expectedHttpStatus,
        List<ValidationRule> rules
) {
    public ValidationPlan {
        rules = rules == null ? List.of() : List.copyOf(rules);
    }
}
