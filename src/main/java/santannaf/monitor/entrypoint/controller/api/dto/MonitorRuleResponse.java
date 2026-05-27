package santannaf.monitor.entrypoint.controller.api.dto;

public record MonitorRuleResponse(
        String source,
        String jsonPath,
        String operator,
        String expectedValue,
        String arrayMode,
        MonitorCompareResponse compare
) {
}
