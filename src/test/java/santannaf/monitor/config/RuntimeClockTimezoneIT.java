package santannaf.monitor.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.time.Clock;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(
        locations = "classpath:application-monitor-it.properties",
        properties = {
                "business-monitor.scheduler.time-zone=America/Sao_Paulo",
                "wiremock.base-url=http://localhost:1"
        }
)
class RuntimeClockTimezoneIT {

    @Autowired
    private Clock clock;

    @Autowired
    private BusinessMonitorProperties properties;

    @Test
    void clockReportsConfiguredZone() {
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("America/Sao_Paulo"));
    }

    @Test
    void clockZoneMatchesSchedulerProperty() {
        assertThat(clock.getZone()).isEqualTo(properties.scheduler().timeZone());
    }
}
