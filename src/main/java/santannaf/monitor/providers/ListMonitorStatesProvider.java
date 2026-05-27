package santannaf.monitor.providers;

import santannaf.monitor.entities.MonitorCurrentState;

import java.util.List;

public interface ListMonitorStatesProvider {

    List<MonitorCurrentState> findAll();
}
