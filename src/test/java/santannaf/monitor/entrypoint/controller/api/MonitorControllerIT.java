package santannaf.monitor.entrypoint.controller.api;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import santannaf.monitor.entities.MonitorCurrentState;
import santannaf.monitor.entities.MonitorStatus;
import santannaf.monitor.entrypoint.controller.api.dto.ApiErrorResponse;
import santannaf.monitor.entrypoint.controller.api.dto.DashboardConfigResponse;
import santannaf.monitor.entrypoint.controller.api.dto.MonitorDetailResponse;
import santannaf.monitor.entrypoint.controller.api.dto.MonitorSummaryResponse;
import santannaf.monitor.entrypoint.controller.api.dto.TeamSummaryResponse;
import santannaf.monitor.providers.FindMonitorStateProvider;
import santannaf.monitor.providers.InitializeAwaitingMonitorStateProvider;
import santannaf.monitor.providers.ListMonitorDefinitionsProvider;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(locations = "classpath:application-monitor-it.properties")
class MonitorControllerIT {

    private static final WireMockServer WIREMOCK = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        WIREMOCK.start();
        WIREMOCK.stubFor(WireMock.get("/saldo")
                .willReturn(WireMock.aResponse().withStatus(200).withBody("{\"status\":\"OK\"}")));
        WIREMOCK.stubFor(WireMock.get("/ordens")
                .willReturn(WireMock.aResponse().withStatus(200).withBody("{\"count\":3}")));
        WIREMOCK.stubFor(WireMock.get("/dividendos")
                .willReturn(WireMock.aResponse().withStatus(200).withBody("{\"status\":\"FAIL\"}")));
        WIREMOCK.stubFor(WireMock.get("/oms")
                .willReturn(WireMock.aResponse().withStatus(200).withBody("{\"active\":true}")));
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
    private TestRestTemplate restTemplate;

    @Autowired
    private ListMonitorDefinitionsProvider definitionsProvider;

    @Autowired
    private FindMonitorStateProvider findStateProvider;

    @Autowired
    private InitializeAwaitingMonitorStateProvider awaitingInitializer;

    @BeforeEach
    void resetState() {
        definitionsProvider.findAll().forEach(definition -> awaitingInitializer.initializeAwaiting(definition.id()));
    }

    @Test
    void listMonitorsReturnsAllFourMonitors() {
        ResponseEntity<List<MonitorSummaryResponse>> response = restTemplate.exchange(
                "/api/monitors", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<MonitorSummaryResponse>>() {
                });

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).hasSize(4);
        assertThat(response.getBody()).extracting(MonitorSummaryResponse::id)
                .containsExactlyInAnyOrder("saldo", "ordens", "dividendos", "oms");
    }

    @Test
    void listMonitorsFilteredByTeamReturnsSubset() {
        ResponseEntity<List<MonitorSummaryResponse>> response = restTemplate.exchange(
                "/api/monitors?team=Saldo", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<MonitorSummaryResponse>>() {
                });

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).hasSize(1);
        assertThat(response.getBody().get(0).id()).isEqualTo("saldo");
    }

    @Test
    void getMonitorReturnsDetailWhenKnown() {
        ResponseEntity<MonitorDetailResponse> response = restTemplate.getForEntity(
                "/api/monitors/saldo", MonitorDetailResponse.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().id()).isEqualTo("saldo");
        assertThat(response.getBody().method()).isEqualTo("GET");
    }

    @Test
    void getMonitorReturns404WhenUnknown() {
        ResponseEntity<ApiErrorResponse> response = restTemplate.getForEntity(
                "/api/monitors/does-not-exist", ApiErrorResponse.class);

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody().code()).isEqualTo("MONITOR_NOT_FOUND");
    }

    @Test
    void listTeamsReturnsAllTeamsWithCounts() {
        ResponseEntity<List<TeamSummaryResponse>> response = restTemplate.exchange(
                "/api/teams", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<TeamSummaryResponse>>() {
                });

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).extracting(TeamSummaryResponse::name)
                .containsExactlyInAnyOrder("Saldo", "Ordens", "Dividendos", "OMS");
        assertThat(response.getBody()).allMatch(team -> team.monitorCount() == 1);
    }

    @Test
    void dashboardConfigReturnsApplicationNameAndRefresh() {
        ResponseEntity<DashboardConfigResponse> response = restTemplate.getForEntity(
                "/api/config/dashboard", DashboardConfigResponse.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody().applicationName()).isEqualTo("Business Monitor Test");
        assertThat(response.getBody().refreshIntervalSeconds()).isEqualTo(30);
    }

    @Test
    void executeMonitorUpdatesStateToOk() {
        ResponseEntity<MonitorDetailResponse> response = restTemplate.postForEntity(
                "/api/monitors/saldo/execute", null, MonitorDetailResponse.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody().status()).isEqualTo(MonitorStatus.OK);
        assertThat(response.getBody().awaitingFirstExecution()).isFalse();
        Optional<MonitorCurrentState> state = findStateProvider.findById("saldo");
        assertThat(state).isPresent();
        assertThat(state.get().status()).isEqualTo(MonitorStatus.OK);
    }

    @Test
    void executeMonitorMarksNotOkWhenValidationFails() {
        ResponseEntity<MonitorDetailResponse> response = restTemplate.postForEntity(
                "/api/monitors/dividendos/execute", null, MonitorDetailResponse.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody().status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(response.getBody().message()).contains("expected");
    }

    @Test
    void executeMonitorReturns404WhenUnknown() {
        ResponseEntity<ApiErrorResponse> response = restTemplate.postForEntity(
                "/api/monitors/missing/execute", null, ApiErrorResponse.class);

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody().code()).isEqualTo("MONITOR_NOT_FOUND");
    }
}
