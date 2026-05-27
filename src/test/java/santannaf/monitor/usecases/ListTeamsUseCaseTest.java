package santannaf.monitor.usecases;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.MonitorSeverity;
import santannaf.monitor.entities.TeamSummary;
import santannaf.monitor.providers.ListMonitorDefinitionsProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ListTeamsUseCaseTest {

    private ListMonitorDefinitionsProvider definitionsProvider;
    private ListTeamsUseCase useCase;

    @BeforeEach
    void setUp() {
        definitionsProvider = mock(ListMonitorDefinitionsProvider.class);
        useCase = new ListTeamsUseCase(definitionsProvider);
    }

    @Test
    void executeGroupsByTeamAndCountsMonitors() {
        when(definitionsProvider.findAll()).thenReturn(List.of(
                definition("m1", "TeamA"),
                definition("m2", "TeamA"),
                definition("m3", "TeamB")
        ));

        List<TeamSummary> result = useCase.execute();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(TeamSummary::name).containsExactly("TeamA", "TeamB");
        assertThat(result).extracting(TeamSummary::monitorCount).containsExactly(2, 1);
    }

    @Test
    void executeSortsTeamsAlphabeticallyCaseInsensitive() {
        when(definitionsProvider.findAll()).thenReturn(List.of(
                definition("m1", "zeta"),
                definition("m2", "Alpha"),
                definition("m3", "beta")
        ));

        List<TeamSummary> result = useCase.execute();

        assertThat(result).extracting(TeamSummary::name).containsExactly("Alpha", "beta", "zeta");
    }

    @Test
    void executeReturnsEmptyListWhenNoMonitors() {
        when(definitionsProvider.findAll()).thenReturn(List.of());

        List<TeamSummary> result = useCase.execute();

        assertThat(result).isEmpty();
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
