package santannaf.monitor.providers;

import santannaf.monitor.entities.HttpRequestDefinition;
import santannaf.monitor.entities.HttpResponseSnapshot;

public interface ExecuteHttpMonitorProvider {

    HttpResponseSnapshot execute(HttpRequestDefinition request);
}
