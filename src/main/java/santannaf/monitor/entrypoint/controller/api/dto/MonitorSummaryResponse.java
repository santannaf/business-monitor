package santannaf.monitor.entrypoint.controller.api.dto;

import santannaf.monitor.entities.MonitorSeverity;
import santannaf.monitor.entities.MonitorStatus;

import java.time.Instant;

public record MonitorSummaryResponse(
        String id,
        String team,
        String name,
        MonitorSeverity severity,
        MonitorStatus status,
        boolean awaitingFirstExecution,
        Instant lastExecutionAt
) {
}
