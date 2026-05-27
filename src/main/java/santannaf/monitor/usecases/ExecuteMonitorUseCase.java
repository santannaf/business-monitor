package santannaf.monitor.usecases;

import jakarta.inject.Named;
import santannaf.monitor.entities.MonitorCurrentState;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.MonitorView;
import santannaf.monitor.exceptions.MonitorNotFoundException;
import santannaf.monitor.providers.FindMonitorDefinitionProvider;
import santannaf.monitor.providers.FindMonitorStateProvider;

@Named
public class ExecuteMonitorUseCase {

    private final FindMonitorDefinitionProvider definitionProvider;
    private final RunMonitorCheckUseCase runCheck;
    private final FindMonitorStateProvider stateProvider;

    public ExecuteMonitorUseCase(FindMonitorDefinitionProvider definitionProvider,
                                 RunMonitorCheckUseCase runCheck,
                                 FindMonitorStateProvider stateProvider) {
        this.definitionProvider = definitionProvider;
        this.runCheck = runCheck;
        this.stateProvider = stateProvider;
    }

    public MonitorView execute(String monitorId) {
        MonitorDefinition definition = definitionProvider.findById(monitorId)
                .orElseThrow(() -> new MonitorNotFoundException(monitorId));
        runCheck.execute(definition);
        MonitorCurrentState state = stateProvider.findById(monitorId)
                .orElseGet(() -> MonitorCurrentState.awaiting(monitorId));
        return new MonitorView(definition, state);
    }
}
