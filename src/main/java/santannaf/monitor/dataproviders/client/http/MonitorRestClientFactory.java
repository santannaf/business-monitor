package santannaf.monitor.dataproviders.client.http;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class MonitorRestClientFactory {

    private final ConcurrentMap<TimeoutKey, RestClient> cache = new ConcurrentHashMap<>();

    public RestClient forTimeouts(int connectTimeoutMillis, int readTimeoutMillis) {
        return cache.computeIfAbsent(new TimeoutKey(connectTimeoutMillis, readTimeoutMillis), this::build);
    }

    private RestClient build(TimeoutKey key) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(Math.max(1, key.connectTimeoutMillis())))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(Math.max(1, key.readTimeoutMillis())));
        return RestClient.builder().requestFactory(factory).build();
    }

    public record TimeoutKey(int connectTimeoutMillis, int readTimeoutMillis) {
    }
}
