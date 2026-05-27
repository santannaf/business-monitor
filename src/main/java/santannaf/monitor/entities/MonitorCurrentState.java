package santannaf.monitor.entities;

import java.time.Instant;

public record MonitorCurrentState(
        String monitorId,
        MonitorStatus status,
        Instant lastExecutionAt,
        Long durationMillis,
        String message,
        String errorMessage,
        boolean awaitingFirstExecution
) {

    public static MonitorCurrentState awaiting(String monitorId) {
        return new MonitorCurrentState(monitorId, null, null, null, null, null, true);
    }

    public static MonitorCurrentState fromResult(MonitorExecutionResult result) {
        return new MonitorCurrentState(
                result.monitorId(),
                result.status(),
                result.executedAt(),
                result.durationMillis(),
                result.message(),
                result.errorMessage(),
                false
        );
    }
}
