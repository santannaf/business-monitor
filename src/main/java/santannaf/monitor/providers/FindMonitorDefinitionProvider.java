package santannaf.monitor.providers;

import santannaf.monitor.entities.MonitorDefinition;

import java.util.Optional;

public interface FindMonitorDefinitionProvider {

    Optional<MonitorDefinition> findById(String id);
}
