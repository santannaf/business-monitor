package santannaf.monitor.providers;

import santannaf.monitor.entities.MonitorDefinition;

import java.util.List;

public interface ListMonitorDefinitionsProvider {

    List<MonitorDefinition> findAll();

    List<MonitorDefinition> findEnabled();
}
