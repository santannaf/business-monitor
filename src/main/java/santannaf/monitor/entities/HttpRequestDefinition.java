package santannaf.monitor.entities;

public record HttpRequestDefinition(
        String id,
        String method,
        String url,
        int connectTimeoutMillis,
        int readTimeoutMillis
) {
}
