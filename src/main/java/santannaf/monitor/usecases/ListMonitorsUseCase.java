package santannaf.monitor.usecases;

import jakarta.inject.Named;
import santannaf.monitor.entities.MonitorCurrentState;
import santannaf.monitor.entities.MonitorView;
import santannaf.monitor.providers.FindMonitorStateProvider;
import santannaf.monitor.providers.ListMonitorDefinitionsProvider;

import java.util.List;

@Named
public class ListMonitorsUseCase {

    private final ListMonitorDefinitionsProvider definitionsProvider;
    private final FindMonitorStateProvider stateProvider;

    public ListMonitorsUseCase(ListMonitorDefinitionsProvider definitionsProvider,
                               FindMonitorStateProvider stateProvider) {
        this.definitionsProvider = definitionsProvider;
        this.stateProvider = stateProvider;
    }

    public List<MonitorView> execute(String teamFilter) {
        return definitionsProvider.findAll().stream()
                .filter(definition -> teamFilter == null || teamFilter.isBlank() || teamFilter.equals(definition.team()))
                .map(definition -> new MonitorView(
                        definition,
                        stateProvider.findById(definition.id())
                                .orElseGet(() -> MonitorCurrentState.awaiting(definition.id()))))
                .toList();
    }
}
