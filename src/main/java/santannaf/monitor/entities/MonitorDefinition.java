package santannaf.monitor.entities;

import java.util.List;

public record MonitorDefinition(
        String id,
        String team,
        String name,
        String description,
        boolean enabled,
        MonitorSeverity severity,
        MonitorSchedule schedule,
        List<HttpRequestDefinition> requests,
        ValidationPlan validation
) {
    public MonitorDefinition {
        requests = requests == null ? List.of() : List.copyOf(requests);
    }
}
