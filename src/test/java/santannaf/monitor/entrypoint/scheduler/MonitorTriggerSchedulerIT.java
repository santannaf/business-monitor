package santannaf.monitor.entrypoint.scheduler;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import santannaf.monitor.entities.MonitorCurrentState;
import santannaf.monitor.entities.MonitorStatus;
import santannaf.monitor.providers.FindMonitorStateProvider;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(locations = "classpath:application-scheduling-it.properties")
class MonitorTriggerSchedulerIT {

    private static final WireMockServer WIREMOCK = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        WIREMOCK.start();
        WIREMOCK.stubFor(WireMock.get("/saldo")
                .willReturn(WireMock.aResponse().withStatus(200).withBody("{\"status\":\"OK\"}")));
        WIREMOCK.stubFor(WireMock.get("/dividendos")
                .willReturn(WireMock.aResponse().withStatus(200).withBody("{\"status\":\"FAIL\"}")));
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("wiremock.base-url", () -> "http://localhost:" + WIREMOCK.port());
    }

    @AfterAll
    static void stopWireMock() {
        WIREMOCK.stop();
    }

    @Autowired
    private FindMonitorStateProvider stateProvider;

    @Test
    void enabledMonitorEventuallyReportsOk() throws TimeoutException, InterruptedException {
        MonitorCurrentState state = waitForState(
                "saldo-fast",
                current -> !current.awaitingFirstExecution() && current.status() == MonitorStatus.OK,
                Duration.ofSeconds(5)
        );

        assertThat(state.awaitingFirstExecution()).isFalse();
        assertThat(state.status()).isEqualTo(MonitorStatus.OK);
        assertThat(state.lastExecutionAt()).isNotNull();
    }

    @Test
    void enabledMonitorWithFailingPayloadReportsNotOk() throws TimeoutException, InterruptedException {
        MonitorCurrentState state = waitForState(
                "dividendos-fast",
                current -> !current.awaitingFirstExecution() && current.status() == MonitorStatus.NOT_OK,
                Duration.ofSeconds(5)
        );

        assertThat(state.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(state.message()).contains("expected");
    }

    @Test
    void disabledMonitorRemainsAwaiting() throws InterruptedException {
        Thread.sleep(2500L);

        Optional<MonitorCurrentState> state = stateProvider.findById("manual-only");
        assertThat(state).isPresent();
        assertThat(state.get().awaitingFirstExecution()).isTrue();
        assertThat(state.get().status()).isNull();
    }

    private MonitorCurrentState waitForState(String monitorId,
                                             Predicate<MonitorCurrentState> condition,
                                             Duration timeout) throws TimeoutException, InterruptedException {
        Instant deadline = Instant.now().plus(timeout);
        while (Instant.now().isBefore(deadline)) {
            Optional<MonitorCurrentState> state = stateProvider.findById(monitorId);
            if (state.isPresent() && condition.test(state.get())) {
                return state.get();
            }
            Thread.sleep(100L);
        }
        throw new TimeoutException("Monitor " + monitorId + " did not reach expected state within " + timeout);
    }
}
