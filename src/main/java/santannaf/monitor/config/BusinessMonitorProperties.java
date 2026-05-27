package santannaf.monitor.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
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
            RequestProperties request,
            ValidationProperties validation
    ) {
    }

    public record ScheduleProperties(String cron) {
    }

    public record RequestProperties(
            String method,
            String url,
            int connectTimeoutMillis,
            int readTimeoutMillis
    ) {
    }

    public record ValidationProperties(
            int expectedHttpStatus,
            String jsonPath,
            ValidationOperator operator,
            String expectedValue
    ) {
    }
}
