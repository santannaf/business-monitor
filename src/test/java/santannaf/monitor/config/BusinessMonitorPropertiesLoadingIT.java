package santannaf.monitor.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import santannaf.monitor.entities.MonitorCurrentState;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.providers.FindMonitorStateProvider;
import santannaf.monitor.providers.ListMonitorDefinitionsProvider;
import santannaf.monitor.providers.ListMonitorStatesProvider;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(
        locations = "classpath:application-monitor-it.properties",
        properties = "wiremock.base-url=http://localhost:1"
)
class BusinessMonitorPropertiesLoadingIT {

    @Autowired
    private BusinessMonitorProperties properties;

    @Autowired
    private ListMonitorDefinitionsProvider definitionsProvider;

    @Autowired
    private ListMonitorStatesProvider listStatesProvider;

    @Autowired
    private FindMonitorStateProvider findStateProvider;

    @Test
    void propertiesExposeDashboardAndSchedulerSettings() {
        assertThat(properties.dashboard().applicationName()).isEqualTo("Business Monitor Test");
        assertThat(properties.dashboard().refreshIntervalSeconds()).isEqualTo(30);
        assertThat(properties.scheduler().timeZone()).isEqualTo(ZoneId.of("UTC"));
    }

    @Test
    void propertiesContainAllFourMonitorEntries() {
        assertThat(properties.monitors()).hasSize(4);
        assertThat(properties.monitors()).extracting(BusinessMonitorProperties.MonitorProperties::id)
                .containsExactlyInAnyOrder("saldo", "ordens", "dividendos", "oms");
    }

    @Test
    void catalogReflectsAllEnabledMonitors() {
        List<MonitorDefinition> all = definitionsProvider.findAll();
        assertThat(all).hasSize(4);
        assertThat(all).extracting(MonitorDefinition::id)
                .containsExactlyInAnyOrder("saldo", "ordens", "dividendos", "oms");
        assertThat(definitionsProvider.findEnabled()).hasSize(4);
        assertThat(all).extracting(MonitorDefinition::team)
                .containsExactlyInAnyOrder("Saldo", "Ordens", "Dividendos", "OMS");
    }

    @Test
    void stateRepositoryHasAwaitingEntriesForAllMonitors() {
        List<MonitorCurrentState> states = listStatesProvider.findAll();
        assertThat(states).hasSize(4);
        assertThat(states).allMatch(MonitorCurrentState::awaitingFirstExecution);
        assertThat(states).extracting(MonitorCurrentState::monitorId)
                .containsExactlyInAnyOrder("saldo", "ordens", "dividendos", "oms");

        Optional<MonitorCurrentState> saldo = findStateProvider.findById("saldo");
        assertThat(saldo).isPresent();
        assertThat(saldo.get().awaitingFirstExecution()).isTrue();
        assertThat(saldo.get().status()).isNull();
    }
}
