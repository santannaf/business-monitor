package santannaf.monitor.providers;

import santannaf.monitor.entities.MonitorCurrentState;

import java.util.Optional;

public interface FindMonitorStateProvider {

    Optional<MonitorCurrentState> findById(String monitorId);
}
