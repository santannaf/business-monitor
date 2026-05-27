package santannaf.monitor.usecases;

import jakarta.inject.Named;
import santannaf.monitor.config.BusinessMonitorProperties;
import santannaf.monitor.entities.DashboardConfig;

@Named
public class GetDashboardConfigUseCase {

    private final BusinessMonitorProperties properties;

    public GetDashboardConfigUseCase(BusinessMonitorProperties properties) {
        this.properties = properties;
    }

    public DashboardConfig execute() {
        BusinessMonitorProperties.DashboardProperties dashboard = properties.dashboard();
        return new DashboardConfig(dashboard.applicationName(), dashboard.refreshIntervalSeconds());
    }
}
