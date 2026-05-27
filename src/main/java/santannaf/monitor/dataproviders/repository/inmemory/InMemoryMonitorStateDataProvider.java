package santannaf.monitor.dataproviders.repository.inmemory;

import org.springframework.stereotype.Repository;
import santannaf.monitor.entities.MonitorCurrentState;
import santannaf.monitor.entities.MonitorExecutionResult;
import santannaf.monitor.providers.FindMonitorStateProvider;
import santannaf.monitor.providers.InitializeAwaitingMonitorStateProvider;
import santannaf.monitor.providers.ListMonitorStatesProvider;
import santannaf.monitor.providers.UpdateMonitorStateProvider;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Repository
public class InMemoryMonitorStateDataProvider implements
        FindMonitorStateProvider,
        ListMonitorStatesProvider,
        UpdateMonitorStateProvider,
        InitializeAwaitingMonitorStateProvider {

    private final ConcurrentMap<String, MonitorCurrentState> states = new ConcurrentHashMap<>();

    @Override
    public Optional<MonitorCurrentState> findById(String monitorId) {
        return Optional.ofNullable(states.get(monitorId));
    }

    @Override
    public List<MonitorCurrentState> findAll() {
        return List.copyOf(states.values());
    }

    @Override
    public void update(MonitorExecutionResult result) {
        states.put(result.monitorId(), MonitorCurrentState.fromResult(result));
    }

    @Override
    public void initializeAwaiting(String monitorId) {
        states.putIfAbsent(monitorId, MonitorCurrentState.awaiting(monitorId));
    }
}
