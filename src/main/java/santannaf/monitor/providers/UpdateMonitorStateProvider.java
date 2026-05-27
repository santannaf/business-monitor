package santannaf.monitor.providers;

import santannaf.monitor.entities.MonitorExecutionResult;

public interface UpdateMonitorStateProvider {

    void update(MonitorExecutionResult result);
}
