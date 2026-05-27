package santannaf.monitor.entities;

public record MonitorDefinition(
        String id,
        String team,
        String name,
        String description,
        boolean enabled,
        MonitorSeverity severity,
        MonitorSchedule schedule,
        HttpRequestDefinition request,
        ValidationRule validation
) {
}
