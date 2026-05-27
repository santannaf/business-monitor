package santannaf.monitor.entrypoint.controller.api.dto;

import santannaf.monitor.entities.MonitorSeverity;
import santannaf.monitor.entities.MonitorStatus;

import java.time.Instant;

public record MonitorDetailResponse(
        String id,
        String team,
        String name,
        String description,
        MonitorSeverity severity,
        boolean enabled,
        String cron,
        String method,
        String url,
        int connectTimeoutMillis,
        int readTimeoutMillis,
        int expectedHttpStatus,
        String jsonPath,
        String operator,
        String expectedValue,
        MonitorStatus status,
        boolean awaitingFirstExecution,
        Instant lastExecutionAt,
        Long durationMillis,
        String message,
        String errorMessage
) {
}
