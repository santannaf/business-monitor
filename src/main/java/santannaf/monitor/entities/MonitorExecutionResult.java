package santannaf.monitor.entities;

import java.time.Instant;

public record MonitorExecutionResult(
        String monitorId,
        MonitorStatus status,
        Instant executedAt,
        long durationMillis,
        String message,
        String errorMessage
) {

    public static MonitorExecutionResult ok(String monitorId, Instant executedAt, long durationMillis, String message) {
        return new MonitorExecutionResult(monitorId, MonitorStatus.OK, executedAt, durationMillis, message, null);
    }

    public static MonitorExecutionResult notOk(String monitorId, Instant executedAt, long durationMillis, String message, String errorMessage) {
        return new MonitorExecutionResult(monitorId, MonitorStatus.NOT_OK, executedAt, durationMillis, message, errorMessage);
    }
}
