package santannaf.monitor.entities;

public record HttpRequestDefinition(
        String method,
        String url,
        int connectTimeoutMillis,
        int readTimeoutMillis
) {
}
