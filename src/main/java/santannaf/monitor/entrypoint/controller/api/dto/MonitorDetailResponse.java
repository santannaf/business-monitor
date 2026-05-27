package santannaf.monitor.entrypoint.controller.api.dto;

import santannaf.monitor.entities.MonitorSeverity;
import santannaf.monitor.entities.MonitorStatus;

import java.time.Instant;
import java.util.List;

public record MonitorDetailResponse(
        String id,
        String team,
        String name,
        String description,
        MonitorSeverity severity,
        boolean enabled,
        String cron,
        int expectedHttpStatus,
        List<MonitorRequestResponse> requests,
        List<MonitorRuleResponse> rules,
        MonitorStatus status,
        boolean awaitingFirstExecution,
        Instant lastExecutionAt,
        Long durationMillis,
        String message,
        String errorMessage
) {
}
