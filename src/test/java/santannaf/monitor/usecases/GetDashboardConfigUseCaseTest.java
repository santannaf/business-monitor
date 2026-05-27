package santannaf.monitor.usecases;

import org.junit.jupiter.api.Test;
import santannaf.monitor.config.BusinessMonitorProperties;
import santannaf.monitor.entities.DashboardConfig;

import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GetDashboardConfigUseCaseTest {

    @Test
    void executeReturnsDashboardConfigFromProperties() {
        BusinessMonitorProperties.DashboardProperties dashboard =
                new BusinessMonitorProperties.DashboardProperties("Business Monitor", 30);
        BusinessMonitorProperties.SchedulerProperties scheduler =
                new BusinessMonitorProperties.SchedulerProperties(4, ZoneId.of("UTC"));
        BusinessMonitorProperties properties = new BusinessMonitorProperties(
                dashboard, scheduler, List.of());
        GetDashboardConfigUseCase useCase = new GetDashboardConfigUseCase(properties);

        DashboardConfig result = useCase.execute();

        assertThat(result.applicationName()).isEqualTo("Business Monitor");
        assertThat(result.refreshIntervalSeconds()).isEqualTo(30);
    }
}
