package santannaf.monitor.usecases;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import santannaf.monitor.entities.MonitorCurrentState;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.MonitorSeverity;
import santannaf.monitor.entities.MonitorStatus;
import santannaf.monitor.entities.MonitorView;
import santannaf.monitor.exceptions.MonitorNotFoundException;
import santannaf.monitor.providers.FindMonitorDefinitionProvider;
import santannaf.monitor.providers.FindMonitorStateProvider;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExecuteMonitorUseCaseTest {

    private FindMonitorDefinitionProvider definitionProvider;
    private RunMonitorCheckUseCase runCheck;
    private FindMonitorStateProvider stateProvider;
    private ExecuteMonitorUseCase useCase;

    @BeforeEach
    void setUp() {
        definitionProvider = mock(FindMonitorDefinitionProvider.class);
        runCheck = mock(RunMonitorCheckUseCase.class);
        stateProvider = mock(FindMonitorStateProvider.class);
        useCase = new ExecuteMonitorUseCase(definitionProvider, runCheck, stateProvider);
    }

    @Test
    void executeRunsCheckAndReturnsUpdatedView() {
        MonitorDefinition definition = definition("m1");
        Instant executedAt = Instant.parse("2026-05-01T10:00:00Z");
        MonitorCurrentState updatedState = new MonitorCurrentState(
                "m1", MonitorStatus.OK, executedAt, 50L, "ok", null, false);
        when(definitionProvider.findById("m1")).thenReturn(Optional.of(definition));
        when(stateProvider.findById("m1")).thenReturn(Optional.of(updatedState));

        MonitorView result = useCase.execute("m1");

        verify(runCheck).execute(definition);
        assertThat(result.definition()).isEqualTo(definition);
        assertThat(result.state()).isEqualTo(updatedState);
    }

    @Test
    void executeReturnsAwaitingStateWhenStateMissingAfterRun() {
        MonitorDefinition definition = definition("m1");
        when(definitionProvider.findById("m1")).thenReturn(Optional.of(definition));
        when(stateProvider.findById("m1")).thenReturn(Optional.empty());

        MonitorView result = useCase.execute("m1");

        verify(runCheck).execute(definition);
        assertThat(result.state().awaitingFirstExecution()).isTrue();
    }

    @Test
    void executeThrowsWhenDefinitionMissing() {
        when(definitionProvider.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute("missing"))
                .isInstanceOf(MonitorNotFoundException.class);
    }

    private MonitorDefinition definition(String id) {
        return new MonitorDefinition(
                id,
                "Team",
                "Name",
                "Desc",
                true,
                MonitorSeverity.URGENT,
                null,
                java.util.List.of(),
                null
        );
    }
}
