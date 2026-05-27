package santannaf.monitor.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import santannaf.monitor.entities.ArrayMode;
import santannaf.monitor.entities.MonitorSeverity;
import santannaf.monitor.entities.ValidationOperator;

import java.time.ZoneId;
import java.util.List;

@ConfigurationProperties(prefix = "business-monitor")
public record BusinessMonitorProperties(
        DashboardProperties dashboard,
        SchedulerProperties scheduler,
        List<MonitorProperties> monitors
) {

    public BusinessMonitorProperties {
        if (monitors == null) {
            monitors = List.of();
        }
    }

    public record DashboardProperties(
            String applicationName,
            int refreshIntervalSeconds
    ) {
    }

    public record SchedulerProperties(
            ZoneId timeZone
    ) {
    }

    public record MonitorProperties(
            String id,
            String team,
            String name,
            String description,
            boolean enabled,
            MonitorSeverity severity,
            ScheduleProperties schedule,
            List<RequestProperties> requests,
            ValidationPlanProperties validation
    ) {
    }

    public record ScheduleProperties(String cron) {
    }

    public record RequestProperties(
            String id,
            String method,
            String url,
            int connectTimeoutMillis,
            int readTimeoutMillis
    ) {
    }

    public record ValidationPlanProperties(
            int expectedHttpStatus,
            List<RuleProperties> rules
    ) {
    }

    public record RuleProperties(
            String source,
            String jsonPath,
            ValidationOperator operator,
            String expectedValue,
            ArrayMode arrayMode,
            CompareProperties compare
    ) {
    }

    public record CompareProperties(
            String source,
            String jsonPath
    ) {
    }
}
