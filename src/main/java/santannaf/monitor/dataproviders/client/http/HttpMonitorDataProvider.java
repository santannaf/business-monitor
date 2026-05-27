package santannaf.monitor.dataproviders.client.http;

import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import santannaf.monitor.entities.HttpRequestDefinition;
import santannaf.monitor.entities.HttpResponseSnapshot;
import santannaf.monitor.exceptions.MonitorHttpConnectionException;
import santannaf.monitor.exceptions.MonitorHttpException;
import santannaf.monitor.exceptions.MonitorHttpTimeoutException;
import santannaf.monitor.providers.ExecuteHttpMonitorProvider;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;

@Service
public class HttpMonitorDataProvider implements ExecuteHttpMonitorProvider {

    private final MonitorRestClientFactory restClientFactory;

    public HttpMonitorDataProvider(MonitorRestClientFactory restClientFactory) {
        this.restClientFactory = restClientFactory;
    }

    @Override
    public HttpResponseSnapshot execute(HttpRequestDefinition definition) {
        RestClient client = restClientFactory.forTimeouts(
                definition.connectTimeoutMillis(),
                definition.readTimeoutMillis()
        );
        try {
            return client.get()
                    .uri(URI.create(definition.url()))
                    .exchange((_, response) -> new HttpResponseSnapshot(
                            response.getStatusCode().value(),
                            readBody(response)
                    ));
        } catch (ResourceAccessException e) {
            throw mapResourceAccessException(e);
        } catch (RestClientException e) {
            throw new MonitorHttpException("http request failed");
        }
    }

    private static String readBody(ClientHttpResponse response) throws IOException {
        return StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8);
    }

    private static RuntimeException mapResourceAccessException(ResourceAccessException exception) {
        Throwable cause = exception.getCause();
        if (cause instanceof HttpTimeoutException || cause instanceof SocketTimeoutException) {
            return new MonitorHttpTimeoutException("request timed out");
        }
        if (cause instanceof ConnectException) {
            return new MonitorHttpConnectionException("connection refused");
        }
        return new MonitorHttpException("http request failed");
    }
}
