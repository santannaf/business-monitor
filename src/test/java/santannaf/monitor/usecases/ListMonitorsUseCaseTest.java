package santannaf.monitor.usecases;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import santannaf.monitor.entities.MonitorCurrentState;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.MonitorSeverity;
import santannaf.monitor.entities.MonitorStatus;
import santannaf.monitor.entities.MonitorView;
import santannaf.monitor.providers.FindMonitorStateProvider;
import santannaf.monitor.providers.ListMonitorDefinitionsProvider;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ListMonitorsUseCaseTest {

    private ListMonitorDefinitionsProvider definitionsProvider;
    private FindMonitorStateProvider stateProvider;
    private ListMonitorsUseCase useCase;

    @BeforeEach
    void setUp() {
        definitionsProvider = mock(ListMonitorDefinitionsProvider.class);
        stateProvider = mock(FindMonitorStateProvider.class);
        useCase = new ListMonitorsUseCase(definitionsProvider, stateProvider);
    }

    @Test
    void executeReturnsAllMonitorsWhenTeamFilterIsNull() {
        MonitorDefinition definitionA = definition("m1", "TeamA");
        MonitorDefinition definitionB = definition("m2", "TeamB");
        when(definitionsProvider.findAll()).thenReturn(List.of(definitionA, definitionB));
        when(stateProvider.findById("m1")).thenReturn(Optional.empty());
        when(stateProvider.findById("m2")).thenReturn(Optional.empty());

        List<MonitorView> result = useCase.execute(null);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).definition().id()).isEqualTo("m1");
        assertThat(result.get(1).definition().id()).isEqualTo("m2");
    }

    @Test
    void executeReturnsAllMonitorsWhenTeamFilterIsBlank() {
        MonitorDefinition definitionA = definition("m1", "TeamA");
        when(definitionsProvider.findAll()).thenReturn(List.of(definitionA));
        when(stateProvider.findById("m1")).thenReturn(Optional.empty());

        List<MonitorView> result = useCase.execute("   ");

        assertThat(result).hasSize(1);
    }

    @Test
    void executeFiltersByTeamWhenProvided() {
        MonitorDefinition definitionA = definition("m1", "TeamA");
        MonitorDefinition definitionB = definition("m2", "TeamB");
        when(definitionsProvider.findAll()).thenReturn(List.of(definitionA, definitionB));
        when(stateProvider.findById("m1")).thenReturn(Optional.empty());

        List<MonitorView> result = useCase.execute("TeamA");

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().definition().team()).isEqualTo("TeamA");
    }

    @Test
    void executeUsesAwaitingStateWhenNoneExists() {
        MonitorDefinition definitionA = definition("m1", "TeamA");
        when(definitionsProvider.findAll()).thenReturn(List.of(definitionA));
        when(stateProvider.findById("m1")).thenReturn(Optional.empty());

        List<MonitorView> result = useCase.execute(null);

        MonitorView view = result.getFirst();
        assertThat(view.state().awaitingFirstExecution()).isTrue();
        assertThat(view.state().status()).isNull();
    }

    @Test
    void executeUsesPersistedStateWhenFound() {
        MonitorDefinition definitionA = definition("m1", "TeamA");
        Instant executedAt = Instant.parse("2026-05-01T10:00:00Z");
        MonitorCurrentState persisted = new MonitorCurrentState(
                "m1", MonitorStatus.OK, executedAt, 50L, "ok", null, false);
        when(definitionsProvider.findAll()).thenReturn(List.of(definitionA));
        when(stateProvider.findById("m1")).thenReturn(Optional.of(persisted));

        List<MonitorView> result = useCase.execute(null);

        MonitorView view = result.getFirst();
        assertThat(view.state().status()).isEqualTo(MonitorStatus.OK);
        assertThat(view.state().awaitingFirstExecution()).isFalse();
        assertThat(view.state().durationMillis()).isEqualTo(50L);
    }

    private MonitorDefinition definition(String id, String team) {
        return new MonitorDefinition(
                id,
                team,
                "Name",
                "Desc",
                true,
                MonitorSeverity.URGENT,
                null,
                List.of(),
                null
        );
    }
}
