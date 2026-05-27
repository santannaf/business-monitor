package santannaf.monitor.entrypoint.controller.api.dto;

public record MonitorRequestResponse(
        String id,
        String method,
        String url,
        int connectTimeoutMillis,
        int readTimeoutMillis
) {
}
