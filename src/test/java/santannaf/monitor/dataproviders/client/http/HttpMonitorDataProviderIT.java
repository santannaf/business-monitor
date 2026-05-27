package santannaf.monitor.dataproviders.client.http;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import santannaf.monitor.entities.HttpRequestDefinition;
import santannaf.monitor.entities.HttpResponseSnapshot;
import santannaf.monitor.exceptions.MonitorHttpConnectionException;
import santannaf.monitor.exceptions.MonitorHttpTimeoutException;

import java.net.ServerSocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HttpMonitorDataProviderIT {

    private WireMockServer wireMockServer;
    private HttpMonitorDataProvider provider;

    @BeforeEach
    void setUp() {
        wireMockServer = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMockServer.start();
        provider = new HttpMonitorDataProvider(new MonitorRestClientFactory());
    }

    @AfterEach
    void tearDown() {
        if (wireMockServer != null) {
            wireMockServer.stop();
        }
    }

    @Test
    void returnsSnapshotWithStatusAndBodyOnSuccess() {
        wireMockServer.stubFor(WireMock.get("/health")
                .willReturn(WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":\"OK\"}")));
        HttpRequestDefinition request = new HttpRequestDefinition(
                "primary", "GET", url("/health"), 1000, 2000);

        HttpResponseSnapshot snapshot = provider.execute(request);

        assertThat(snapshot.status()).isEqualTo(200);
        assertThat(snapshot.body()).contains("\"status\":\"OK\"");
    }

    @Test
    void returnsSnapshotForNon2xxStatusWithoutThrowing() {
        wireMockServer.stubFor(WireMock.get("/down")
                .willReturn(WireMock.aResponse().withStatus(500).withBody("{\"error\":\"boom\"}")));
        HttpRequestDefinition request = new HttpRequestDefinition(
                "primary", "GET", url("/down"), 1000, 2000);

        HttpResponseSnapshot snapshot = provider.execute(request);

        assertThat(snapshot.status()).isEqualTo(500);
        assertThat(snapshot.body()).contains("boom");
    }

    @Test
    void throwsTimeoutExceptionWhenResponseExceedsReadTimeout() {
        wireMockServer.stubFor(WireMock.get("/slow")
                .willReturn(WireMock.aResponse().withStatus(200).withFixedDelay(1500).withBody("{}")));
        HttpRequestDefinition request = new HttpRequestDefinition(
                "primary", "GET", url("/slow"), 500, 200);

        assertThatThrownBy(() -> provider.execute(request))
                .isInstanceOf(MonitorHttpTimeoutException.class);
    }

    @Test
    void throwsConnectionExceptionWhenPortHasNoListener() throws Exception {
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }
        HttpRequestDefinition request = new HttpRequestDefinition(
                "primary", "GET", "http://127.0.0.1:" + freePort + "/x", 500, 500);

        assertThatThrownBy(() -> provider.execute(request))
                .isInstanceOf(MonitorHttpConnectionException.class);
    }

    @Test
    void cachesRestClientPerTimeoutPair() {
        MonitorRestClientFactory factory = new MonitorRestClientFactory();

        var first = factory.forTimeouts(100, 200);
        var second = factory.forTimeouts(100, 200);
        var different = factory.forTimeouts(300, 400);

        assertThat(first).isSameAs(second);
        assertThat(first).isNotSameAs(different);
    }

    private String url(String path) {
        return "http://localhost:" + wireMockServer.port() + path;
    }
}
