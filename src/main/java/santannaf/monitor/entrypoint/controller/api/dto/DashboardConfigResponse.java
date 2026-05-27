package santannaf.monitor.entrypoint.controller.api.dto;

public record DashboardConfigResponse(String applicationName, int refreshIntervalSeconds) {
}
